#!/usr/bin/env bash
# Downloads the speech models and native voice libraries Caelus needs, checks each file's
# SHA-256, and puts them where the build expects them. They are large (about 180 MB), so they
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

# 3. Voice: Piper "semaine" (speaker spike) for sherpa-onnx, CC BY-NC-SA 4.0, plus English espeak data.
HF=https://huggingface.co/csukuangfj/vits-piper-en_GB-semaine-medium/resolve/b6e43c4f2272f7d24c680d7c7d8f245d9b5d2235
fetch "$HF/en_GB-semaine-medium.onnx" "$ASSETS/tts/en_GB-semaine-medium.onnx" 9e4578375a86fd6354c03f4994f5d9494e57642ed2b60a91b71981e4fcc7abe0
fetch "$HF/tokens.txt" "$ASSETS/tts/tokens.txt" ef3a7e4a8d1af0c9d4dc45aaae1a6242ebe24a7ed6f3d025a49eb29682784c6d
fetch "$HF/MODEL_CARD" "$ASSETS/tts/MODEL_CARD" d3c370c9c73b69347f9487cc24b0cfa5f2a400c47d209f0aa4ce20123562e46d
while read -r sum path; do
  fetch "$HF/$path" "$ASSETS/tts/$path" "$sum"
done <<'LIST'
71bd330ba8a2e3e8076e631508208ef49449d6147c17b7bd2b4b1e1468292e35  espeak-ng-data/en_dict
3f8af65fd3eda9759a10f021d61361c120871f463515229c925995c7f90918cc  espeak-ng-data/intonations
4605d5330801de3641c6e366d15f129ea1f5ffbce8722642aba01ace07ab9c83  espeak-ng-data/lang/gmw/en
faeb8cb201056775f733acbd908c66555fe57bf01cb063920f178f389cbf85d3  espeak-ng-data/lang/gmw/en-029
1ce4282c1f4385dbaf0035e799b2ab1ee9e9a3ab4829100594a3047727b52353  espeak-ng-data/lang/gmw/en-GB-scotland
2040e176f1f7f27bdce81c32d7e2b1662449d54d264afd3c0ed871b8e42b6e46  espeak-ng-data/lang/gmw/en-GB-x-gbclan
927a5ab891c65b30b4426b151d1623a01024f6b773a38497ba1c90cd77a95747  espeak-ng-data/lang/gmw/en-GB-x-gbcwmd
d0625af7f58561b1b8cf96fd7f93eee6553bcb3eadb9020ae0757bf96e5115e5  espeak-ng-data/lang/gmw/en-GB-x-rp
41534c2a22df5dd4f1052ff9e1a33a3ea7bff5a26b5c02bdad5ba8ddb7524704  espeak-ng-data/lang/gmw/en-US
e8ee9168376d1f7d9e7dcda7c4644c36c529a8bea816e6380895364db46ea2e3  espeak-ng-data/lang/gmw/en-US-nyc
4e0288957874029a8c3c9f41a8f517ad4bf18127046decbdd4b9d1d6807ce3a3  espeak-ng-data/phondata
3ca7b8fa3b42624e4b0f152707e7a39245fce569aa99ea47c055d9e622fcf0c4  espeak-ng-data/phonindex
886f3fa402cb0ba73d483aa8ad000af47a6b7cc06293c75a97913fba68a530f6  espeak-ng-data/phontab
LIST

echo "All models ready."
