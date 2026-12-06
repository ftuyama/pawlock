# App do S9

Câmera, detecção, nomeação e decisão. O app só pede concessão ao ESP32; quem
fecha é o ESP32 quando a concessão vence.

## Compilar

```sh
./tools/fetch_models.sh          # baixa os 2 .tflite para assets/
gradle wrapper --gradle-version 8.7
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Android Studio também serve: abra esta pasta e rode. Precisa de JDK 17.

O wrapper (`gradlew`) não está no repositório; o comando acima gera.

## Os dois modelos

| Arquivo | O quê | Tamanho |
|---|---|---|
| `efficientdet-lite0.tflite` | detector de gato (COCO) | ~4,4 MB |
| `mobilenet_v3_small_100_224_embedder.tflite` | extrator de embedding | ~6 MB |

Vêm do TFLite Task Library. Se o `curl` der 403, baixe pela página do modelo no
[tfhub.dev](https://tfhub.dev) e ponha o arquivo em `app/src/main/assets/` com
o mesmo nome.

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
- `tensorflow-lite-task-vision:0.4.4` é a última versão do Task Library; a
  migração para LiteRT fica para quando houver motivo.
