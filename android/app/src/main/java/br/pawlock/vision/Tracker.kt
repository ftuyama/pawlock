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
    var flagged: Boolean = false
    val crops = ArrayDeque<Bitmap>()
}

/** Associa detecções a rastros por sobreposição e guarda os últimos recortes. */
class Tracker {

    private var nextId = 1L
    private val tracks = mutableListOf<Track>()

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

        tracks.removeAll { now - it.lastSeen > Config.TRACK_TTL_MS }
        return tracks.toList()
    }

    private fun move(track: Track, detection: Detection, frame: Bitmap, now: Long) {
        track.box = detection.box
        track.confidence = detection.confidence
        track.lastSeen = now
        thumb(frame, detection.box)?.let {
            track.crops.addLast(it)
            while (track.crops.size > Config.EXAMPLES_PER_NAME) track.crops.removeFirst()
        }
    }

    /** Quadrado central do recorte, reduzido ao tamanho de exemplo. */
    private fun thumb(frame: Bitmap, box: RectF): Bitmap? {
        val left = box.left.toInt().coerceIn(0, frame.width - 1)
        val top = box.top.toInt().coerceIn(0, frame.height - 1)
        val right = box.right.toInt().coerceIn(left + 1, frame.width)
        val bottom = box.bottom.toInt().coerceIn(top + 1, frame.height)

        val side = min(right - left, bottom - top)
        if (side < 16) return null

        val square = Bitmap.createBitmap(frame, left + (right - left - side) / 2, top + (bottom - top - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, Config.EXAMPLE_SIZE, Config.EXAMPLE_SIZE, true)
        if (scaled !== square) square.recycle()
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
