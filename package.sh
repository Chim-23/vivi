#!/usr/bin/env bash
# 打包 Debug APK（Git Bash / WSL 可用）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

read_sdk_from_local_properties() {
  if [[ ! -f "$ROOT/local.properties" ]]; then
    return 1
  fi
  local raw
  raw="$(grep -E '^sdk\.dir=' "$ROOT/local.properties" | head -n1 | cut -d= -f2-)"
  raw="${raw//\\:/:}"
  raw="${raw//\\/\/}"
  printf '%s' "$raw"
}

SDK_DIR="$(read_sdk_from_local_properties || true)"
if [[ -z "${SDK_DIR:-}" ]]; then
  SDK_DIR="${ANDROID_HOME:-D:/AndroidSdk}"
fi
export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"

release_kotlin_language_server_lock() {
  # Cursor / VS Code Kotlin 语言服务常会锁住 build 下的 classes.jar
  if command -v powershell.exe >/dev/null 2>&1; then
    powershell.exe -NoProfile -Command \
      "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -match 'kotlinLanguageServer|org.javacs.kt' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force -ErrorAction SilentlyContinue }" \
      2>/dev/null || true
    sleep 1
  fi
}

run_gradle() {
  if [[ -x "$ROOT/gradlew" ]]; then
    "$ROOT/gradlew" "$@"
  elif [[ -f "$ROOT/gradlew.bat" ]]; then
    # Git Bash / MSYS 下可直接执行 gradlew.bat
    "$ROOT/gradlew.bat" "$@"
  else
    echo "错误: 未找到 gradlew / gradlew.bat" >&2
    exit 1
  fi
}

BUILD_TYPE="${1:-debug}"
case "$BUILD_TYPE" in
  debug) TASK=":app:assembleDebug" ;;
  release) TASK=":app:assembleRelease" ;;
  *)
    echo "用法: $0 [debug|release]  (默认 debug)" >&2
    exit 1
    ;;
esac

echo "ANDROID_HOME=$ANDROID_HOME"
echo "任务: $TASK"
release_kotlin_language_server_lock

if ! run_gradle "$TASK" --no-daemon; then
  echo "Gradle 失败，尝试释放 Kotlin LS 后重试…" >&2
  release_kotlin_language_server_lock
  rm -f "$ROOT/feature-browser/build/intermediates/compile_library_classes_jar/debug/classes.jar" \
        "$ROOT/feature-player/build/intermediates/compile_library_classes_jar/debug/classes.jar" 2>/dev/null || true
  run_gradle "$TASK" --no-daemon
fi

APK_DIR="$ROOT/app/build/outputs/apk/$BUILD_TYPE"
APK_FILE="$(find "$APK_DIR" -maxdepth 1 -name '*.apk' -type f 2>/dev/null | head -n1)"
if [[ -n "$APK_FILE" ]]; then
  echo ""
  echo "打包完成:"
  ls -lh "$APK_FILE"
else
  echo "构建成功，但未在 $APK_DIR 找到 APK" >&2
  exit 1
fi