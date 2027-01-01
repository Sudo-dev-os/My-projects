#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TINYASR_DIR="${SCRIPT_DIR}/tinyasr"
JNI_DIR="${SCRIPT_DIR}/bridge"
OUT_DIR="${SCRIPT_DIR}/../app/src/main/jniLibs/arm64-v8a"

NDK_HOME="${ANDROID_NDK_HOME:-/opt/android-sdk/ndk/27.2.12479018}"
TOOLCHAIN="${NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64"
CC="${TOOLCHAIN}/bin/aarch64-linux-android28-clang"
AR="${TOOLCHAIN}/bin/llvm-ar"
STRIP="${TOOLCHAIN}/bin/llvm-strip"

echo "==> Building tinyasr Rust staticlib for aarch64-linux-android..."
export CC_aarch64_linux_android="${CC}"
export AR_aarch64_linux_android="${AR}"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="${CC}"

cargo build \
  --manifest-path "${TINYASR_DIR}/Cargo.toml" \
  --release \
  --features c-api \
  --target aarch64-linux-android

STATIC_LIB="${TINYASR_DIR}/target/aarch64-linux-android/release/libtinyasr.a"
if [[ ! -f "${STATIC_LIB}" ]]; then
  echo "ERROR: ${STATIC_LIB} not found!"
  exit 1
fi

echo "==> Linking libtinyasr_jni.so..."
mkdir -p "${OUT_DIR}"
"${CC}" -shared -fPIC -O3 \
  -I"${TINYASR_DIR}/include" \
  "${JNI_DIR}/tinyasr_jni.c" \
  -Wl,--whole-archive "${STATIC_LIB}" -Wl,--no-whole-archive \
  -llog -lm -ldl -pthread \
  -Wl,-z,max-page-size=16384 \
  -o "${OUT_DIR}/libtinyasr_jni.so"

"${STRIP}" --strip-unneeded "${OUT_DIR}/libtinyasr_jni.so"

echo "==> Built ${OUT_DIR}/libtinyasr_jni.so:"
ls -lh "${OUT_DIR}/libtinyasr_jni.so"
"${TOOLCHAIN}/bin/llvm-nm" -D --defined-only "${OUT_DIR}/libtinyasr_jni.so" | grep "Java_com_sudodevos_tinyasr" | head -n 20
