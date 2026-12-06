package br.pawlock.vision

import android.graphics.Bitmap
import android.graphics.RectF
import br.pawlock.Config
import kotlin.math.max
import kotlin.math.min

data class Detection(val box: RectF, val confidence: Float)

/** Um gato seguido frame a frame. O nome só existe depois que você toca na caixa. */
class Track(val id: Long) {
    var box: RectF = RectF()
    var confidence: Float = 0f
    var lastSeen: Long = 0L
    var name: String? = null
    var score: Float = 0f
    var ambiguous: Boolean = false
    var counted: Boolean = false

    /** Primeiro frame em que este rastro apareceu. */
    var firstSeen: Long = 0L

    /** Recortes recentes. O laço da câmera trima enquanto a tela pode nomear. */
    val crops = ArrayDeque<Bitmap>()

    /** Segura o nome entre leituras de identidade. */
    val identity = IdentityLatch(Config.IDENTITY_MISSES)

    /** Usa a lista com o rastro travado: um recorte não é reciclado durante a nomeação. */
    fun <T> withCrops(block: (List<Bitmap>) -> T): T = synchronized(this) { block(crops.toList()) }
}

/** Associa detecções a rastros por sobreposição e guarda os últimos recortes. */
class Tracker {

    private var nextId = 1L
    private val tracks = mutableListOf<Track>()

    @Synchronized
    fun update(frame: Bitmap, detections: List<Detection>, now: Long): List<Track> {
        val free = tracks.toMutableList()

        for (detection in detections) {
            val match = free
                .map { it to iou(it.box, detection.box) }
                .maxByOrNull { it.second }
                ?.takeIf { it.second >= Config.TRACK_IOU }
                ?.first

            val track = match ?: Track(nextId++).also { tracks += it }
            free.remove(track)
            move(track, detection, frame, now)
        }

        val dead = tracks.filter { now - it.lastSeen > Config.TRACK_TTL_MS }
        tracks.removeAll(dead)
        dead.forEach { track -> synchronized(track) {
            track.crops.forEach { it.recycle() }
            track.crops.clear()
        } }
        return tracks.toList()
    }

    /** Recicla tudo ao fechar. Sem isso os bitmaps ficam até o processo morrer. */
    @Synchronized
    fun clear() {
        for (track in tracks) synchronized(track) {
            track.crops.forEach { it.recycle() }
            track.crops.clear()
        }
        tracks.clear()
    }

    private fun move(track: Track, detection: Detection, frame: Bitmap, now: Long) {
        track.box = detection.box
        track.confidence = detection.confidence
        track.lastSeen = now
        if (track.firstSeen == 0L) track.firstSeen = now
        synchronized(track) {
            thumb(frame, detection.box)?.let {
                track.crops.addLast(it)
                while (track.crops.size > Config.EXAMPLES_PER_NAME) track.crops.removeFirst().recycle()
            }
        }
    }

    /**
     * Corpo inteiro, com 10% de margem. O quadrado central cortava patas e
     * cabeça justamente quando a gata estava longe — que é quando o padrão de
     * cor (o que distingue as três) está todo dentro da caixa.
     */
    private fun thumb(frame: Bitmap, box: RectF): Bitmap? {
        val marginX = (box.width() * Config.CROP_MARGIN).toInt()
        val marginY = (box.height() * Config.CROP_MARGIN).toInt()

        val left = (box.left.toInt() - marginX).coerceIn(0, frame.width - 1)
        val top = (box.top.toInt() - marginY).coerceIn(0, frame.height - 1)
        val right = (box.right.toInt() + marginX).coerceIn(left + 1, frame.width)
        val bottom = (box.bottom.toInt() + marginY).coerceIn(top + 1, frame.height)

        if (right - left < 16 || bottom - top < 16) return null

        val crop = Bitmap.createBitmap(frame, left, top, right - left, bottom - top)
        val scaled = Bitmap.createScaledBitmap(crop, Config.EXAMPLE_SIZE, Config.EXAMPLE_SIZE, true)
        if (scaled !== crop) crop.recycle()
        return scaled
    }

    private fun iou(a: RectF, b: RectF): Float {
        val w = min(a.right, b.right) - max(a.left, b.left)
        val h = min(a.bottom, b.bottom) - max(a.top, b.top)
        if (w <= 0f || h <= 0f) return 0f
        val intersection = w * h
        val union = a.width() * a.height() + b.width() * b.height() - intersection
        return if (union <= 0f) 0f else intersection / union
    }
}
