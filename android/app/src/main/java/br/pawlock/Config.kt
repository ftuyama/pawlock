package br.pawlock

/** Tudo que é ajustável mora aqui. */
object Config {

    /** ESP32 em softAP. */
    const val ESP32_BASE = "http://192.168.4.1"

    const val LEASE_MS = 3000
    const val LEASE_RENEW_MS = 1000L

    /** Modelos embarcados em app/src/main/assets. */
    const val DETECTOR_MODEL = "efficientdet-lite0.tflite"
    const val EMBEDDER_MODEL = "mobilenet_v3_small_100_224_embedder.tflite"

    /** Confiança mínima do detector para desenhar a caixa. */
    const val DETECT_SCORE = 0.40f

    /** Similaridade mínima para dizer "é a Tetef". */
    const val MATCH_SCORE = 0.70f

    /** Melhor e segunda melhor mais perto que isso: ambígua, não abre. */
    const val AMBIGUITY_GAP = 0.05f

    const val TRACK_IOU = 0.35f
    const val TRACK_TTL_MS = 1500L

    /** Recortes guardados por toque e lado da miniatura salva. */
    const val EXAMPLES_PER_NAME = 15
    const val EXAMPLE_SIZE = 128
    const val CROP_MARGIN = 0.10f

    /** Teto de exemplos por gata no disco, e similaridade que conta como duplicata. */
    const val EXAMPLES_MAX_PER_CAT = 60
    const val DEDUP_SCORE = 0.97f

    /** Recalcular identidade a cada N frames (o detector roda em todos). */
    const val EMBED_EVERY = 3

    /** Se o último recorte não reconhece, tenta este tanto de recortes antigos. */
    const val IDENTITY_OLD_CROPS = 2

    /** Distância entre esses recortes, em frames (o rastro guarda 15). */
    const val IDENTITY_CROP_STRIDE = 5

    /** Leituras ruins seguidas que uma gata bloqueada aguenta antes de virar `?`. */
    const val IDENTITY_MISSES = 3

    /** Fase 0: sem servo, só registra o que faria. */
    const val VIRTUAL_LID = true

    /** Teste de bancada: quanto tempo o botão segura a tampa aberta. */
    const val MANUAL_MS = 60_000L

    /** Tampa aberta com gata bloqueada por esse tempo conta como falso-positivo. */
    const val FALSE_OPEN_MS = 1000L

    /** Sem frame novo por esse tempo, a câmera morreu: para de renovar a concessão. */
    const val FRAME_STALE_MS = 1500L

    /** Tela cheia + modo quiosque quando o S9 é device owner (ver README). */
    const val KIOSK = true
}
