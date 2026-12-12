#!/usr/bin/env bash
# Downloads the speech models and native voice libraries Aelina needs, checks each file's
# SHA-256, and puts them where the build expects them. They are large (about 120 MB), so they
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

# 3. Voice: Piper "Jenny (Dioco)", British female, for sherpa-onnx, plus English espeak data.
#    Dataset terms: free incl. commercial use; apps must credit the voice as "Jenny (Dioco)".
if [ ! -f "$ASSETS/tts/en_GB-jenny_dioco-medium.onnx" ]; then
  fetch https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_GB-jenny_dioco-medium.tar.bz2 "$TMP/jenny.tar.bz2" \
    a0888024569bafbefc05a4b48ddf8419d8dbbf3205f4af37cf7c6f1a87cc20c5
  rm -rf "$ASSETS/tts" && mkdir -p "$ASSETS/tts"
  J=vits-piper-en_GB-jenny_dioco-medium
  tar xjf "$TMP/jenny.tar.bz2" -C "$TMP" "$J/en_GB-jenny_dioco-medium.onnx" "$J/tokens.txt" "$J/MODEL_CARD" \
    $(printf "$J/espeak-ng-data/%s " en_dict intonations phondata phonindex phontab \
      lang/gmw/en lang/gmw/en-029 lang/gmw/en-GB-scotland lang/gmw/en-GB-x-gbclan lang/gmw/en-GB-x-gbcwmd \
      lang/gmw/en-GB-x-rp lang/gmw/en-US lang/gmw/en-US-nyc)
  cp -r "$TMP/$J/." "$ASSETS/tts/"
  ( cd "$ASSETS/tts" && sha256sum -c --quiet ) <<'LIST'
bd5207a2752d8766a8b771437776fd7575031a9f9876eaf13b8db778b150993a  en_GB-jenny_dioco-medium.onnx
87c8ef66eae5473ed0cc0366b3964c736ca6c5f676c979522ea31234e47430b9  tokens.txt
LIST
  echo "fetched Jenny voice"
fi

echo "All models ready."
