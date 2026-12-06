package br.pawlock

import android.app.Application
import br.pawlock.data.Gallery
import br.pawlock.data.Stats
import br.pawlock.vision.Embedder
import java.io.File

/** Galeria, contadores e extrator de vetores são únicos: as duas telas veem o mesmo estado. */
class PawlockApp : Application() {

    lateinit var embedder: Embedder
        private set

    lateinit var gallery: Gallery
        private set

    lateinit var stats: Stats
        private set

    override fun onCreate() {
        super.onCreate()
        embedder = Embedder(this)
        gallery = Gallery(File(filesDir, "galeria"), embedder).also { it.load { } }
        stats = Stats(File(filesDir, "fase0.txt")).also { it.load() }
    }
}
