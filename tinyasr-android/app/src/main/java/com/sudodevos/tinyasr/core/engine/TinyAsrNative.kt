package com.sudodevos.tinyasr.core.engine

object TinyAsrNative {
    init {
        System.loadLibrary("tinyasr_jni")
    }

    @JvmStatic external fun nativeVersion(): Int
    @JvmStatic external fun nativePinToBigCores(): Int

    @JvmStatic external fun nativeLoadModels(
        asrPath: String,
        vadPath: String,
        paraPath: String?,
        threads: Int
    ): Long

    @JvmStatic external fun nativeFreeModels(handle: Long)
    @JvmStatic external fun nativeChunkMs(handle: Long): Int
    @JvmStatic external fun nativeGetLanguages(handle: Long): Array<String>
    @JvmStatic external fun nativeSetThreads(handle: Long, threads: Int)

    // Live streaming session
    @JvmStatic external fun nativeSessionNew(
        modelsHandle: Long,
        lang: String,
        beam: Int,
        lowCpu: Boolean
    ): Long

    @JvmStatic external fun nativeSessionSetContext(
        sessionHandle: Long,
        title: String?,
        desc: String?,
        caption: String?,
        score: Float
    )

    @JvmStatic external fun nativeSessionPush(
        sessionHandle: Long,
        pcm: FloatArray,
        length: Int
    ): String

    @JvmStatic external fun nativeSessionFinish(sessionHandle: Long): String
    @JvmStatic external fun nativeSessionFree(sessionHandle: Long)

    // Chunked file transcription
    @JvmStatic external fun nativeFileNew(
        modelsHandle: Long,
        lang: String,
        beam: Int
    ): Long

    @JvmStatic external fun nativeFileSetContext(
        fileHandle: Long,
        title: String?,
        desc: String?,
        caption: String?,
        score: Float
    )

    @JvmStatic external fun nativeFilePush(
        fileHandle: Long,
        pcm: FloatArray,
        length: Int
    )

    @JvmStatic external fun nativeFileFinish(fileHandle: Long)
    @JvmStatic external fun nativeFileNext(fileHandle: Long): String?
    @JvmStatic external fun nativeFileProgress(fileHandle: Long): Float
    @JvmStatic external fun nativeFilePosition(fileHandle: Long): Float
    @JvmStatic external fun nativeFileFree(fileHandle: Long)

    // Spoken language identification (tinylid)
    @JvmStatic external fun nativeLidLoad(
        lidPath: String,
        vadPath: String?,
        threads: Int
    ): Long

    @JvmStatic external fun nativeLidFree(lidHandle: Long)
    @JvmStatic external fun nativeLidDetect(
        lidHandle: Long,
        pcm: FloatArray,
        length: Int,
        candidates: String?
    ): String
}
