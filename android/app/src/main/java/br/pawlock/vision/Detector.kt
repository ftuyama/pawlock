package br.pawlock.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import br.pawlock.Config
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.task.core.BaseOptions
import org.tensorflow.lite.task.vision.detector.ObjectDetector

/** Acha gato (classe `cat` do COCO). Não sabe qual gata é — só onde está. */
class Detector(context: Context) {

    private val detector: ObjectDetector = ObjectDetector.createFromFileAndOptions(
        context,
        Config.DETECTOR_MODEL,
        ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setNumThreads(4).build())
            .setScoreThreshold(Config.DETECT_SCORE)
            .setMaxResults(3)
            .build(),
    )

    fun detect(frame: Bitmap): List<Detection> {
        val image = TensorImage.fromBitmap(frame)
        return detector.detect(image).mapNotNull { result ->
            val cat = result.categories.firstOrNull { it.label == CAT_LABEL } ?: return@mapNotNull null
            Detection(RectF(result.boundingBox), cat.score)
        }
    }

    fun close() = detector.close()

    private companion object {
        const val CAT_LABEL = "cat"
    }
}
