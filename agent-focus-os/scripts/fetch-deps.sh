#!/usr/bin/env bash
# Downloads what is not kept in git: the speech library, the models and the public AOSP platform test key.
# Usage: scripts/fetch-deps.sh [--no-models]
set -euo pipefail
cd "$(dirname "$0")/.."
. scripts/common.sh
export HF_HUB_DISABLE_XET=1

get() { # url destination
    [ -s "$2" ] && return
    mkdir -p "$(dirname "$2")"
    curl -fsSL --retry 3 -o "$2.part" "$1" && mv "$2.part" "$2"
}

HF=https://huggingface.co
get "$HF/csukuangfj/sherpa-onnx-libs/resolve/main/android/aar/sherpa-onnx-1.12.21.aar" app/libs/sherpa-onnx.aar

# The AOSP test key is published in the AOSP source; emulator "default" images are signed with it.
KEYS=https://android.googlesource.com/platform/build/+/refs/heads/android17-release/target/product/security
mkdir -p keys
for f in platform.pk8 platform.x509.pem; do
    [ -s "keys/$f" ] || { curl -fsSL "$KEYS/$f?format=TEXT" | base64 --decode > "keys/$f"; }
done
if [ ! -s keys/platform.p12 ]; then
    openssl pkcs8 -inform DER -nocrypt -in keys/platform.pk8 -out keys/platform.key.pem
    openssl pkcs12 -export -inkey keys/platform.key.pem -in keys/platform.x509.pem \
        -name platform -passout pass:android -out keys/platform.p12
    rm keys/platform.key.pem
fi

[ "${1:-}" = "--no-models" ] && exit 0
get "$HF/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm" \
    models/gemma-4-E2B-it.litertlm
"$PYTHON" -m venv models/.venv
models/.venv/$VENV_BIN/python -m pip install -q huggingface_hub
models/.venv/$VENV_BIN/python -I -c '
from huggingface_hub import snapshot_download
snapshot_download("csukuangfj/vits-piper-en_US-amy-low", local_dir="models/tts")'
echo "done"
