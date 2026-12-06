#!/usr/bin/env bash
# Baixa os dois modelos que o app usa. Roda uma vez, antes do primeiro build.
set -euo pipefail

cd "$(dirname "$0")/../app/src/main/assets"
mkdir -p .

base="https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library"

curl -fL -o efficientdet-lite0.tflite \
  "$base/object/android/efficientdet-lite0/efficientdet-lite0_metadata_1.tflite"

curl -fL -o mobilenet_v3_small_100_224_embedder.tflite \
  "$base/image_embedder/android/mobilenet_v3_small_100_224_embedder/mobilenet_v3_small_100_224_embedder_metadata_1.tflite"

ls -lh ./*.tflite
