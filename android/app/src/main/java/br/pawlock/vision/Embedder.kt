package br.pawlock.vision

import android.content.Context
import android.graphics.Bitmap
import br.pawlock.Config
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.task.core.BaseOptions
import org.tensorflow.lite.task.vision.embedder.ImageEmbedder
import kotlin.math.sqrt

/** Transforma um recorte de gato num vetor L2-normalizado. */
class Embedder(context: Context) {

    private val embedder: ImageEmbedder = ImageEmbedder.createFromFileAndOptions(
        context,
        Config.EMBEDDER_MODEL,
        ImageEmbedder.ImageEmbedderOptions.builder()
            .setBaseOptions(BaseOptions.builder().setNumThreads(2).build())
            .build(),
    )

    @Synchronized
    fun embed(crop: Bitmap): FloatArray {
        val vector = embedder.embed(TensorImage.fromBitmap(crop)).embedding
        var norm = 0f
        for (x in vector) norm += x * x
        norm = sqrt(norm).coerceAtLeast(1e-6f)
        for (i in vector.indices) vector[i] /= norm
        return vector
    }

    fun close() = embedder.close()
}
