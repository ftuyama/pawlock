# App do S9

Câmera, detecção, nomeação e decisão. O app só pede concessão ao ESP32; quem
fecha é o ESP32 quando a concessão vence.

## Compilar

```sh
./tools/fetch_models.sh          # baixa os 2 .tflite para assets/
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

O wrapper do Gradle está no repositório (Gradle 8.7, AGP 8.5.2). Precisa de JDK 17
e do SDK Android em `ANDROID_HOME` ou em `local.properties`:

```properties
sdk.dir=/caminho/para/o/sdk
```

```sh
sdkmanager "platforms;android-34" "build-tools;34.0.0"
```

Android Studio também serve: abra esta pasta e rode.

## Os dois modelos

| Arquivo | O quê | Tamanho |
|---|---|---|
| `efficientdet-lite0.tflite` | detector de gato (COCO) | ~4,4 MB |
| `mobilenet_v3_small_100_224_embedder.tflite` | extrator de embedding | ~3,9 MB |

Vêm do bucket do MediaPipe (`mediapipe-models`), porque os arquivos originais do
TFLite Task Library ficaram privados.

O app usa a API do MediaPipe (`com.google.mediapipe:tasks-vision`), não a Task
Library antiga: o modelo do MediaPipe tem 2 saídas e a Task Library exige 4
(`Mobile SSD models are expected to have exactly 4 outputs, found 2` — esse foi
o crash da primeira versão instalada no S9).

Sem treino: a identidade de cada gata é uma galeria de exemplos salvos em
`filesDir/galeria/<nome>/`. Nomear no app adiciona exemplos; apagar na Galeria
remove.

## Arquivos

| Arquivo | Papel |
|---|---|
| `MainActivity.kt` | câmera, laço de análise, decisão, concessão a cada 1 s |
| `vision/Detector.kt` | caixa verde (classe `cat`) |
| `vision/Embedder.kt` | recorte → vetor |
| `vision/Tracker.kt` | segue o mesmo gato entre frames, guarda recortes |
| `data/Gallery.kt` | gatas, autorização, exemplos, k-NN |
| `data/Stats.kt` | portão da fase 0 (visitas × abriria p/ errada) |
| `lid/LidClient.kt` | `POST /v1/lease`, `POST /v1/close` |
| `ui/OverlayView.kt` | desenha as caixas e trata o toque |
| `ui/NamingPanel.kt` | painel "Quem é?" |
| `ui/GalleryActivity.kt` | autorizar, ver exemplos, apagar |

## Ajustes

Tudo em `Config.kt`. O que importa na fase 0:

- `MATCH_SCORE` (0,70) — abaixo disso é `?`.
- `AMBIGUITY_GAP` (0,05) — empate entre duas gatas é `?`.
- `VIRTUAL_LID` (`true`) — não chama o ESP32, só decide. Vire `false` na fase 1.
- `MANUAL_MS` (60 s) — quanto tempo o botão de teste segura a tampa aberta.

## Botão de teste do servo

Na tela principal, abaixo da Galeria:

`Servo: abrir (teste)` → manda concessão a cada 1 s por 60 s, ignorando o
`VIRTUAL_LID`. Serve para conferir curso, ângulo e força antes de prender a
tampa.

`Servo: fechar (teste)` → manda `/v1/close`.

Se o status mostrar `servo não responde`, o celular não está na rede do ESP32 ou
o firmware não subiu. O botão não cria rota nova: usa `/v1/lease` e `/v1/close`,
então o ESP32 continua sendo quem fecha quando a concessão vence.

## Limites conhecidos

- Roda com a tela acesa (não há serviço em foreground ainda). Se a tela apagar,
  a câmera para e o ESP32 fecha por TTL — que é o comportamento seguro.
- Só câmera traseira, retrato, 640×480.
- O detector roda a ~7 fps no S9 (Snapdragon 845) a 640×480. Se precisar de mais,
  baixe a resolução da análise antes de trocar de modelo.
