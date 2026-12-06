package br.pawlock.vision

import android.content.Context
import android.graphics.Bitmap
import br.pawlock.Config
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder as MediaPipeEmbedder

/** Transforma um recorte de gato num vetor L2-normalizado. */
class Embedder(context: Context) {

    private val embedder = MediaPipeEmbedder.createFromOptions(
        context,
        MediaPipeEmbedder.ImageEmbedderOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(Config.EMBEDDER_MODEL).build())
            .setRunningMode(RunningMode.IMAGE)
            .setL2Normalize(true)
            .build(),
    )

    @Synchronized
    fun embed(crop: Bitmap): FloatArray {
        val result = embedder.embed(BitmapImageBuilder(crop).build())
        return result.embeddingResult().embeddings().first().floatEmbedding()
    }

    fun close() = embedder.close()
}
