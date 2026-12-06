#!/usr/bin/env bash
# Baixa os dois modelos que o app usa. Roda uma vez, antes do primeiro build.
#
# Os arquivos do TFLite Task Library (bucket download.tensorflow.org) ficaram
# privados; estes são os mesmos modelos, publicados no bucket do MediaPipe, que
# continua aberto e usa o mesmo formato de metadados.
set -euo pipefail

cd "$(dirname "$0")/../app/src/main/assets"

base="https://storage.googleapis.com/mediapipe-models"

curl -fL -o efficientdet-lite0.tflite \
  "$base/object_detector/efficientdet_lite0/int8/1/efficientdet_lite0.tflite"

curl -fL -o mobilenet_v3_small_100_224_embedder.tflite \
  "$base/image_embedder/mobilenet_v3_small/float32/1/mobilenet_v3_small.tflite"

ls -lh ./*.tflite
