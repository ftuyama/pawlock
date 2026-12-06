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

    /** Recalcular identidade a cada N frames (o detector roda em todos). */
    const val EMBED_EVERY = 3

    /** Fase 0: sem servo, só registra o que faria. */
    const val VIRTUAL_LID = true

    /** Teste de bancada: quanto tempo o botão segura a tampa aberta. */
    const val MANUAL_MS = 60_000L

    /** Tampa aberta com gata bloqueada por esse tempo conta como falso-positivo. */
    const val FALSE_OPEN_MS = 1000L

    /** Tela cheia + modo quiosque quando o S9 é device owner (ver README). */
    const val KIOSK = true
}
