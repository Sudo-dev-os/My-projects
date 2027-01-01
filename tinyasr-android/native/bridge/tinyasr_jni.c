#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <time.h>
#include <android/log.h>

#include "tinyasr.h"
#include "tinylid.h"

#define LOG_TAG "TinyAsrJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static double monotonic_seconds(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

static int pin_to_big_cores(void) {
    int cap[CPU_SETSIZE];
    int n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == NULL) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (max > 0 && cap[i] * 10 >= max * 9) {
            CPU_SET(i, &set);
            big++;
        }
    }
    if (big > 0) {
        if (sched_setaffinity(0, sizeof set, &set) == 0) {
            LOGI("Pinned inference thread to %d big cores (of %d total)", big, n);
        } else {
            LOGE("sched_setaffinity failed");
        }
    }
    return big;
}

static uint8_t *read_entire_file(const char *path, size_t *out_len) {
    FILE *f = fopen(path, "rb");
    if (!f) return NULL;
    fseek(f, 0, SEEK_END);
    long sz = ftell(f);
    if (sz <= 0) {
        fclose(f);
        return NULL;
    }
    fseek(f, 0, SEEK_SET);
    uint8_t *buf = (uint8_t *)malloc((size_t)sz);
    if (!buf) {
        fclose(f);
        return NULL;
    }
    size_t got = fread(buf, 1, (size_t)sz, f);
    fclose(f);
    if (got != (size_t)sz) {
        free(buf);
        return NULL;
    }
    *out_len = got;
    return buf;
}

static void throw_runtime_exception(JNIEnv *env, const char *msg) {
    jclass cls = (*env)->FindClass(env, "java/lang/RuntimeException");
    if (cls) {
        (*env)->ThrowNew(env, cls, msg ? msg : "TinyASR native error");
    }
}

JNIEXPORT jint JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeVersion(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)tinyasr_version();
}

JNIEXPORT jint JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativePinToBigCores(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)pin_to_big_cores();
}

JNIEXPORT jlong JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeLoadModels(
    JNIEnv *env, jclass clazz,
    jstring asr_path_j, jstring vad_path_j, jstring para_path_j, jint threads
) {
    (void)clazz;
    if (!asr_path_j || !vad_path_j) {
        throw_runtime_exception(env, "Model path or VAD path is null");
        return 0;
    }

    const char *asr_path = (*env)->GetStringUTFChars(env, asr_path_j, NULL);
    const char *vad_path = (*env)->GetStringUTFChars(env, vad_path_j, NULL);
    const char *para_path = para_path_j ? (*env)->GetStringUTFChars(env, para_path_j, NULL) : NULL;

    char err[512];
    memset(err, 0, sizeof err);

    int big = pin_to_big_cores();
    tinyasr_models *m = tinyasr_load_file(asr_path, vad_path, err, sizeof err);
    if (!m) {
        LOGE("tinyasr_load_file failed: %s", err);
        (*env)->ReleaseStringUTFChars(env, asr_path_j, asr_path);
        (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);
        if (para_path) (*env)->ReleaseStringUTFChars(env, para_path_j, para_path);
        throw_runtime_exception(env, err[0] ? err : "Failed to load tinyasr model");
        return 0;
    }

    if (para_path && para_path[0] != '\0') {
        char perr[512];
        memset(perr, 0, sizeof perr);
        if (!tinyasr_set_para_file(m, para_path, perr, sizeof perr)) {
            LOGE("tinyasr_set_para_file failed: %s", perr);
        } else {
            LOGI("Loaded tinypar paragraph model from %s", para_path);
        }
    }

    uint32_t chosen_threads = (threads > 0) ? (uint32_t)threads : (uint32_t)(big > 0 ? big : 2);
    tinyasr_set_threads(m, chosen_threads);
    LOGI("Loaded tinyasr model (%u languages, %u threads)", tinyasr_lang_count(m), chosen_threads);

    (*env)->ReleaseStringUTFChars(env, asr_path_j, asr_path);
    (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);
    if (para_path) (*env)->ReleaseStringUTFChars(env, para_path_j, para_path);

    return (jlong)(intptr_t)m;
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFreeModels(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env;
    (void)clazz;
    if (handle != 0) {
        tinyasr_free((tinyasr_models *)(intptr_t)handle);
    }
}

JNIEXPORT jint JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeChunkMs(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env;
    (void)clazz;
    return (jint)tinyasr_chunk_ms((const tinyasr_models *)(intptr_t)handle);
}

JNIEXPORT jobjectArray JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeGetLanguages(JNIEnv *env, jclass clazz, jlong handle) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)handle;
    uint32_t count = tinyasr_lang_count(m);
    jclass strCls = (*env)->FindClass(env, "java/lang/String");
    jobjectArray arr = (*env)->NewObjectArray(env, (jsize)count, strCls, NULL);
    for (uint32_t i = 0; i < count; i++) {
        const char *code = tinyasr_lang(m, i);
        jstring s = (*env)->NewStringUTF(env, code ? code : "");
        (*env)->SetObjectArrayElement(env, arr, (jsize)i, s);
        (*env)->DeleteLocalRef(env, s);
    }
    return arr;
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeSetThreads(JNIEnv *env, jclass clazz, jlong handle, jint threads) {
    (void)env;
    (void)clazz;
    if (handle != 0) {
        tinyasr_set_threads((tinyasr_models *)(intptr_t)handle, (uint32_t)(threads > 0 ? threads : 1));
    }
}

/* ---------------- Live Streaming Session ---------------- */

JNIEXPORT jlong JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeSessionNew(
    JNIEnv *env, jclass clazz, jlong models_handle, jstring lang_j, jint beam, jboolean low_cpu
) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)models_handle;
    if (!m || !lang_j) return 0;

    const char *lang = (*env)->GetStringUTFChars(env, lang_j, NULL);
    char err[512];
    memset(err, 0, sizeof err);

    tinyasr_session *s = tinyasr_session_new(
        m, lang, monotonic_seconds,
        (uint32_t)(beam >= 0 ? beam : 0),
        low_cpu ? 1 : 0,
        err, sizeof err
    );
    (*env)->ReleaseStringUTFChars(env, lang_j, lang);

    if (!s) {
        LOGE("tinyasr_session_new failed: %s", err);
        throw_runtime_exception(env, err[0] ? err : "Failed to create session");
        return 0;
    }
    return (jlong)(intptr_t)s;
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeSessionSetContext(
    JNIEnv *env, jclass clazz, jlong session_handle,
    jstring title_j, jstring desc_j, jstring caption_j, jfloat score
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(intptr_t)session_handle;
    if (!s) return;
    const char *title = title_j ? (*env)->GetStringUTFChars(env, title_j, NULL) : NULL;
    const char *desc = desc_j ? (*env)->GetStringUTFChars(env, desc_j, NULL) : NULL;
    const char *caption = caption_j ? (*env)->GetStringUTFChars(env, caption_j, NULL) : NULL;

    tinyasr_session_set_context(s, title, desc, caption, score);

    if (title) (*env)->ReleaseStringUTFChars(env, title_j, title);
    if (desc) (*env)->ReleaseStringUTFChars(env, desc_j, desc);
    if (caption) (*env)->ReleaseStringUTFChars(env, caption_j, caption);
}

JNIEXPORT jstring JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeSessionPush(
    JNIEnv *env, jclass clazz, jlong session_handle, jfloatArray pcm_j, jint length
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(intptr_t)session_handle;
    if (!s || !pcm_j || length <= 0) return (*env)->NewStringUTF(env, "[]");

    jfloat *pcm = (*env)->GetFloatArrayElements(env, pcm_j, NULL);
    if (!pcm) return (*env)->NewStringUTF(env, "[]");

    const char *json = tinyasr_session_push(s, pcm, (size_t)length);
    (*env)->ReleaseFloatArrayElements(env, pcm_j, pcm, JNI_ABORT);

    return (*env)->NewStringUTF(env, json ? json : "[]");
}

JNIEXPORT jstring JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeSessionFinish(
    JNIEnv *env, jclass clazz, jlong session_handle
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(intptr_t)session_handle;
    if (!s) return (*env)->NewStringUTF(env, "[]");
    const char *json = tinyasr_session_finish(s);
    return (*env)->NewStringUTF(env, json ? json : "[]");
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeSessionFree(
    JNIEnv *env, jclass clazz, jlong session_handle
) {
    (void)env;
    (void)clazz;
    if (session_handle != 0) {
        tinyasr_session_free((tinyasr_session *)(intptr_t)session_handle);
    }
}

/* ---------------- File Transcription ---------------- */

JNIEXPORT jlong JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFileNew(
    JNIEnv *env, jclass clazz, jlong models_handle, jstring lang_j, jint beam
) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)models_handle;
    if (!m || !lang_j) return 0;

    const char *lang = (*env)->GetStringUTFChars(env, lang_j, NULL);
    char err[512];
    memset(err, 0, sizeof err);

    tinyasr_file *f = tinyasr_file_new(m, lang, (uint32_t)(beam >= 0 ? beam : 0), err, sizeof err);
    (*env)->ReleaseStringUTFChars(env, lang_j, lang);

    if (!f) {
        LOGE("tinyasr_file_new failed: %s", err);
        throw_runtime_exception(env, err[0] ? err : "Failed to create file transcriber");
        return 0;
    }
    return (jlong)(intptr_t)f;
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFileSetContext(
    JNIEnv *env, jclass clazz, jlong file_handle,
    jstring title_j, jstring desc_j, jstring caption_j, jfloat score
) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_handle;
    if (!f) return;
    const char *title = title_j ? (*env)->GetStringUTFChars(env, title_j, NULL) : NULL;
    const char *desc = desc_j ? (*env)->GetStringUTFChars(env, desc_j, NULL) : NULL;
    const char *caption = caption_j ? (*env)->GetStringUTFChars(env, caption_j, NULL) : NULL;

    tinyasr_file_set_context(f, title, desc, caption, score);

    if (title) (*env)->ReleaseStringUTFChars(env, title_j, title);
    if (desc) (*env)->ReleaseStringUTFChars(env, desc_j, desc);
    if (caption) (*env)->ReleaseStringUTFChars(env, caption_j, caption);
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFilePush(
    JNIEnv *env, jclass clazz, jlong file_handle, jfloatArray pcm_j, jint length
) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_handle;
    if (!f || !pcm_j || length <= 0) return;

    jfloat *pcm = (*env)->GetFloatArrayElements(env, pcm_j, NULL);
    if (!pcm) return;

    tinyasr_file_push(f, pcm, (size_t)length);
    (*env)->ReleaseFloatArrayElements(env, pcm_j, pcm, JNI_ABORT);
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFileFinish(JNIEnv *env, jclass clazz, jlong file_handle) {
    (void)env;
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_handle;
    if (f) tinyasr_file_finish(f);
}

JNIEXPORT jstring JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFileNext(JNIEnv *env, jclass clazz, jlong file_handle) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_handle;
    if (!f) return NULL;
    const char *json = tinyasr_file_next(f);
    if (!json) return NULL;
    return (*env)->NewStringUTF(env, json);
}

JNIEXPORT jfloat JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFileProgress(JNIEnv *env, jclass clazz, jlong file_handle) {
    (void)env;
    (void)clazz;
    return (jfloat)tinyasr_file_progress((const tinyasr_file *)(intptr_t)file_handle);
}

JNIEXPORT jfloat JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFilePosition(JNIEnv *env, jclass clazz, jlong file_handle) {
    (void)env;
    (void)clazz;
    return (jfloat)tinyasr_file_position((const tinyasr_file *)(intptr_t)file_handle);
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeFileFree(JNIEnv *env, jclass clazz, jlong file_handle) {
    (void)env;
    (void)clazz;
    if (file_handle != 0) {
        tinyasr_file_free((tinyasr_file *)(intptr_t)file_handle);
    }
}

/* ---------------- TinyLID Language Detection ---------------- */

JNIEXPORT jlong JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeLidLoad(
    JNIEnv *env, jclass clazz, jstring lid_path_j, jstring vad_path_j, jint threads
) {
    (void)clazz;
    if (!lid_path_j) return 0;

    const char *lid_path = (*env)->GetStringUTFChars(env, lid_path_j, NULL);
    size_t lid_len = 0;
    uint8_t *lid_bytes = read_entire_file(lid_path, &lid_len);
    (*env)->ReleaseStringUTFChars(env, lid_path_j, lid_path);

    if (!lid_bytes) {
        LOGE("Failed to read tinylid model file");
        return 0;
    }

    int big = pin_to_big_cores();
    TinylidModel *lid = tinylid_load(lid_bytes, lid_len);
    free(lid_bytes);
    if (!lid) {
        LOGE("tinylid_load failed");
        return 0;
    }

    if (vad_path_j) {
        const char *vad_path = (*env)->GetStringUTFChars(env, vad_path_j, NULL);
        size_t vad_len = 0;
        uint8_t *vad_bytes = read_entire_file(vad_path, &vad_len);
        (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);
        if (vad_bytes) {
            if (tinylid_set_vad(lid, vad_bytes, vad_len) == 0) {
                LOGI("Attached Silero VAD to TinyLID");
            }
            free(vad_bytes);
        }
    }

    uint32_t t = (threads > 0) ? (uint32_t)threads : (uint32_t)(big > 0 ? big : 2);
    tinylid_set_threads(lid, t);
    LOGI("Loaded tinylid (%u languages, %u threads)", tinylid_num_languages(lid), t);
    return (jlong)(intptr_t)lid;
}

JNIEXPORT void JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeLidFree(JNIEnv *env, jclass clazz, jlong lid_handle) {
    (void)env;
    (void)clazz;
    if (lid_handle != 0) {
        tinylid_free((TinylidModel *)(intptr_t)lid_handle);
    }
}

JNIEXPORT jstring JNICALL
Java_com_sudodevos_tinyasr_core_engine_TinyAsrNative_nativeLidDetect(
    JNIEnv *env, jclass clazz, jlong lid_handle, jfloatArray pcm_j, jint length, jstring candidates_j
) {
    (void)clazz;
    const TinylidModel *lid = (const TinylidModel *)(intptr_t)lid_handle;
    if (!lid || !pcm_j || length <= 0) return (*env)->NewStringUTF(env, "");

    jfloat *pcm = (*env)->GetFloatArrayElements(env, pcm_j, NULL);
    if (!pcm) return (*env)->NewStringUTF(env, "");

    const char *candidates = candidates_j ? (*env)->GetStringUTFChars(env, candidates_j, NULL) : NULL;
    char lang_out[64];
    memset(lang_out, 0, sizeof lang_out);
    float prob = 0.0f;

    int32_t rc = tinylid_detect(lid, pcm, (size_t)length, candidates, lang_out, sizeof lang_out, &prob);

    if (candidates) (*env)->ReleaseStringUTFChars(env, candidates_j, candidates);
    (*env)->ReleaseFloatArrayElements(env, pcm_j, pcm, JNI_ABORT);

    if (rc != 1) {
        return (*env)->NewStringUTF(env, "");
    }
    char buf[128];
    snprintf(buf, sizeof buf, "{\"lang\":\"%s\",\"p\":%.4f}", lang_out, prob);
    return (*env)->NewStringUTF(env, buf);
}
