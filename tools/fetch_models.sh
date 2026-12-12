#!/usr/bin/env bash
# Downloads the speech models and native voice libraries Caelus needs, checks each file's
# SHA-256, and puts them where the build expects them. They are large (about 230 MB), so they
# are kept out of git. Run once before building; GitHub Actions runs it automatically.
#
#   ./tools/fetch_models.sh
set -euo pipefail
cd "$(dirname "$0")/.."

ASSETS=app/src/main/assets
JNI=app/src/main/jniLibs
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

fetch() { # url dest sha256
  local url=$1 dest=$2 sum=$3
  if [ -f "$dest" ] && echo "$sum  $dest" | sha256sum -c --status; then return; fi
  mkdir -p "$(dirname "$dest")"
  curl -fsSL --retry 3 -o "$dest.part" "$url"
  echo "$sum  $dest.part" | sha256sum -c --quiet
  mv "$dest.part" "$dest"
  echo "fetched $dest"
}

# 1. Hearing: Vosk small Indian-English model (Apache-2.0).
if [ ! -f "$ASSETS/model-en-in/uuid" ]; then
  fetch https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip "$TMP/vosk.zip" \
    20663dcac4d5cb783a579c54d98339344a688e4ec6e1b4a4b059fd1235454cc7
  unzip -q "$TMP/vosk.zip" -d "$TMP"
  rm -rf "$ASSETS/model-en-in" && mkdir -p "$ASSETS"
  mv "$TMP/vosk-model-small-en-in-0.4" "$ASSETS/model-en-in"
  rm -f "$ASSETS/model-en-in/README"
  # Vosk unpacks the model to storage once per uuid; a fixed value keeps that stable.
  echo "caelus-en-in-0.4" > "$ASSETS/model-en-in/uuid"
fi

# 2. Voice engine: sherpa-onnx 1.13.8 for Android (Apache-2.0), arm64 and armv7 only.
if [ ! -f "$JNI/arm64-v8a/libsherpa-onnx-jni.so" ] || [ ! -f "$JNI/armeabi-v7a/libsherpa-onnx-jni.so" ]; then
  fetch https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-v1.13.8-android.tar.bz2 "$TMP/sherpa.tar.bz2" \
    2ff63469a71cb6009aa2e3ed5f4a670f8abdcbe4bb9ffd23776afc792a6b4f44
  for abi in arm64-v8a armeabi-v7a; do
    tar xjf "$TMP/sherpa.tar.bz2" -C "$TMP" "./jniLibs/$abi/libonnxruntime.so" "./jniLibs/$abi/libsherpa-onnx-jni.so"
    mkdir -p "$JNI/$abi"
    mv "$TMP/jniLibs/$abi/"*.so "$JNI/$abi/"
  done
fi

# 3. Voice: Kokoro v0.19 (int8) for sherpa-onnx, Apache-2.0, speaker "bm_george", plus English espeak data.
if [ ! -f "$ASSETS/tts/model.int8.onnx" ]; then
  fetch https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2 "$TMP/kokoro.tar.bz2" \
    c9f0dd393615805b0bab050c340834d5e684e732aec91c0e860cd30e982c08bd
  rm -rf "$ASSETS/tts" && mkdir -p "$ASSETS/tts"
  K=kokoro-int8-en-v0_19
  tar xjf "$TMP/kokoro.tar.bz2" -C "$TMP" "$K/model.int8.onnx" "$K/voices.bin" "$K/tokens.txt" "$K/LICENSE" \
    $(printf "$K/espeak-ng-data/%s " en_dict intonations phondata phonindex phontab \
      lang/gmw/en lang/gmw/en-029 lang/gmw/en-GB-scotland lang/gmw/en-GB-x-gbclan lang/gmw/en-GB-x-gbcwmd \
      lang/gmw/en-GB-x-rp lang/gmw/en-US lang/gmw/en-US-nyc)
  cp -r "$TMP/$K/." "$ASSETS/tts/"
  ( cd "$ASSETS/tts" && sha256sum -c --quiet ) <<'LIST'
e0530c5031c03c5dc957edfc6d72582c2246e9b4566643ff67eeb03610c11641  model.int8.onnx
a372c67b056ef0b695c375d39b99630d23fb07ad4c8d87aa32a19a62fca523ad  voices.bin
4f31c71282d14af4e926cd12462078fe9d20d00c589e63fe2750a8f56d6d7f7b  tokens.txt
71bd330ba8a2e3e8076e631508208ef49449d6147c17b7bd2b4b1e1468292e35  espeak-ng-data/en_dict
4e0288957874029a8c3c9f41a8f517ad4bf18127046decbdd4b9d1d6807ce3a3  espeak-ng-data/phondata
LIST
  echo "fetched Kokoro voice"
fi

echo "All models ready."
