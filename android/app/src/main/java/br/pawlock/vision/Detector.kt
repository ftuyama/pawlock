package br.pawlock.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import br.pawlock.Config
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector as MediaPipeDetector

/** Acha gato (classe `cat` do COCO). Não sabe qual gata é — só onde está. */
class Detector(context: Context) {

    private val detector = MediaPipeDetector.createFromOptions(
        context,
        MediaPipeDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(Config.DETECTOR_MODEL).build())
            .setRunningMode(RunningMode.IMAGE)
            .setScoreThreshold(Config.DETECT_SCORE)
            .setMaxResults(3)
            .build(),
    )

    fun detect(frame: Bitmap): List<Detection> {
        val image = BitmapImageBuilder(frame).build()
        return detector.detect(image).detections().mapNotNull { found ->
            val cat = found.categories().firstOrNull { it.categoryName() == CAT_LABEL }
                ?: return@mapNotNull null
            Detection(RectF(found.boundingBox()), cat.score())
        }
    }

    fun close() = detector.close()

    private companion object {
        const val CAT_LABEL = "cat"
    }
}
