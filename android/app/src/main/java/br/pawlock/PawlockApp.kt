package br.pawlock

import android.app.Application
import br.pawlock.data.Gallery
import br.pawlock.data.Stats
import br.pawlock.vision.Embedder
import java.io.File

/** Galeria e contadores são únicos: as duas telas enxergam o mesmo estado. */
class PawlockApp : Application() {

    lateinit var gallery: Gallery
        private set

    lateinit var stats: Stats
        private set

    override fun onCreate() {
        super.onCreate()
        gallery = Gallery(File(filesDir, "galeria"), Embedder(this)).also { it.load { } }
        stats = Stats(File(filesDir, "fase0.txt")).also { it.load() }
    }
}
