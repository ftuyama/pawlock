# App do S9

Câmera, detecção, nomeação e decisão. O app só pede concessão ao ESP32; quem
fecha é o ESP32 quando a concessão vence.

## Compilar

```sh
./tools/fetch_models.sh          # baixa os 2 .tflite para assets/
./gradlew assembleDebug
adb install -t -r app/build/outputs/apk/debug/app-debug.apk
```

O `-t` é obrigatório: o build debug é `testOnly` (ver
[`app/src/debug/AndroidManifest.xml`](app/src/debug/AndroidManifest.xml)), e é
isso que deixa o `tools/kiosk.sh off` desfazer o quiosque.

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
| `Decision.kt` | regra do aberto/fechado e do contador, testável (`src/test`) |
| `PawlockAdminReceiver.kt` | device owner: trava a tela no modo quiosque |
| `vision/Detector.kt` | caixa verde (classe `cat`) |
| `vision/Embedder.kt` | recorte → vetor |
| `vision/Tracker.kt` | segue o mesmo gato entre frames, guarda recortes |
| `vision/IdentityLatch.kt` | segura o nome entre leituras ruins (só bloqueadas) |
| `data/Gallery.kt` | gatas, autorização, exemplos, k-NN |
| `data/Stats.kt` | portão da fase 0 (visitas × abriria p/ errada) |
| `lid/LidClient.kt` | `POST /v1/lease`, `POST /v1/close` |
| `ui/OverlayView.kt` | desenha as caixas e trata o toque |
| `ui/Kiosk.kt` | tela cheia e tarefa travada (device owner) |
| `ui/NamingPanel.kt` | painel "Quem é?" |
| `ui/GalleryActivity.kt` | autorizar, ver exemplos, apagar |

## Ajustes

Tudo em `Config.kt`. O que importa na fase 0:

- `MATCH_SCORE` (0,70) — abaixo disso é `?`.
- `AMBIGUITY_GAP` (0,05) — empate entre duas gatas é `?`.
- `EXAMPLES_MAX_PER_CAT` (60) — teto de exemplos por gata; os mais antigos saem.
- `DEDUP_SCORE` (0,97) — recorte quase igual a um exemplo existente não é salvo.
- `VIRTUAL_LID` (`true`) — não chama o ESP32, só decide. Vire `false` na fase 1.
- `MANUAL_MS` (60 s) — quanto tempo o botão de teste mantém a tampa no estado que ele escolheu.

## Botão de teste do servo

Na tela principal, abaixo da Galeria:

O botão é um toggle que segue o estado real: com a tampa aberta ele mostra
`Servo: fechar (teste)`; com ela fechada, `Servo: abrir (teste)`. Cada toque
segura o novo estado por 60 s, ignorando o `VIRTUAL_LID` e a decisão automática
— sem isso o "aberto por padrão" reabriria logo depois de um fechar. Abrir manda
concessão a cada 1 s; fechar manda `/v1/close`.

Se o status mostrar `servo não responde`, o celular não está na rede do ESP32 ou
o firmware não subiu. O botão não cria rota nova: usa `/v1/lease` e `/v1/close`,
então o ESP32 continua sendo quem fecha quando a concessão vence.

## Tela travada (quiosque)

O app já é declarado como `HOME` e entra em tela cheia sozinho. Para travar de
verdade — sem barra de status, sem Home, sem Recentes — o S9 precisa ser **device
owner**. Não precisa de root nem de fábrica nova; só não pode haver conta Google
cadastrada no aparelho:

```sh
./gradlew assembleDebug
./tools/kiosk.sh on        # instala e trava
./tools/kiosk.sh status    # quem manda no aparelho
./tools/kiosk.sh off       # devolve o celular
```

O `on` recusa se achar conta no aparelho e não roda duas vezes (a segunda só
abre o app). O `off` roda `dpm remove-active-admin`, então nada fica preso.

Sem device owner o app abre em tela cheia e nada trava: os botões de navegação
voltam a cada deslize e alguém pode trocar de app. Se a tela de escolha de
launcher aparecer ao apertar Home, basta marcar "Pawlock" como padrão.

O botão de power não é bloqueável. Quem segurar e reiniciar cai na tela de
bloqueio — mas, como o app é a `HOME`, ele volta sozinho assim que o celular
ligar.

## Limites conhecidos

- Roda com a tela acesa (não há serviço em foreground ainda). Se a tela apagar,
  a câmera para e o ESP32 fecha por TTL — que é o comportamento seguro.
- Só câmera traseira, retrato, 640×480.
- O detector roda a ~7 fps no S9 (Snapdragon 845) a 640×480. Se precisar de mais,
  baixe a resolução da análise antes de trocar de modelo.
