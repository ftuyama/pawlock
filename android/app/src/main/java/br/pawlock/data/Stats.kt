package br.pawlock.data

import java.io.File

/** Portão da fase 0: quantas visitas rotuladas e quantas abririam para quem não pode. */
class Stats(private val file: File) {

    var labeled = 0
        private set
    var falseOpen = 0
        private set

    fun load() {
        if (!file.exists()) return
        val lines = file.readLines()
        labeled = lines.getOrNull(0)?.toIntOrNull() ?: 0
        falseOpen = lines.getOrNull(1)?.toIntOrNull() ?: 0
    }

    fun recordVisit() {
        labeled++
        save()
    }

    fun recordFalseOpen() {
        falseOpen++
        save()
    }

    val ratio: Float get() = if (labeled == 0) 0f else falseOpen.toFloat() / labeled

    private fun save() = file.writeText("$labeled\n$falseOpen\n")
}
