package br.pawlock.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import br.pawlock.Config
import br.pawlock.vision.Embedder
import java.io.File
import java.io.FileOutputStream

/**
 * As gatas e os exemplos delas. O disco é a verdade: um diretório por gata com
 * o nome, a marca de autorização e os recortes salvos. Nada de banco.
 */
class Gallery(private val root: File, private val embedder: Embedder) {

    class Cat(val name: String, val dir: File) {
        var authorized = false

        /** Trocado inteiro a cada nomeação: o frame que lê nunca vê lista pela metade. */
        @Volatile
        var examples: List<FloatArray> = emptyList()
    }

    class Match(val name: String?, val score: Float, val ambiguous: Boolean)

    private val byName = LinkedHashMap<String, Cat>()

    @Volatile
    private var snapshot: List<Cat> = emptyList()

    val cats: List<Cat> get() = snapshot

    /** Lê a galeria do disco e recalcula os vetores. Roda em background. */
    fun load(onReady: () -> Unit) {
        Thread {
            synchronized(this) {
                root.mkdirs()
                root.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    val name = File(dir, NAME).takeIf { it.exists() }?.readText()?.trim()
                    if (name.isNullOrEmpty()) return@forEach

                    val cat = Cat(name, dir)
                    cat.authorized = File(dir, AUTHORIZED).exists()
                    cat.examples = dir.listFiles { f -> f.name.endsWith(".jpg") }
                        ?.mapNotNull { jpg ->
                            val bitmap = BitmapFactory.decodeFile(jpg.path) ?: return@mapNotNull null
                            embedder.embed(bitmap).also { bitmap.recycle() }
                        }
                        ?: emptyList()
                    byName[name] = cat
                }
                refresh()
            }
            onReady()
        }.start()
    }

    fun recognize(vector: FloatArray): Match {
        var bestName: String? = null
        var best = -1f
        var second = -1f

        for (cat in snapshot) {
            if (cat.examples.isEmpty()) continue
            val score = cat.examples
                .map { cosine(it, vector) }
                .sortedDescending()
                .take(3)
                .average()
                .toFloat()

            if (score > best) {
                second = best
                best = score
                bestName = cat.name
            } else if (score > second) {
                second = score
            }
        }

        if (best < Config.MATCH_SCORE) return Match(null, best.coerceAtLeast(0f), false)
        val ambiguous = second >= 0f && best - second < Config.AMBIGUITY_GAP
        return Match(if (ambiguous) null else bestName, best, ambiguous)
    }

    /** Nomear = guardar exemplos. É o único jeito de a galeria crescer. */
    fun addExamples(name: String, crops: List<Bitmap>): Int = synchronized(this) {
        val dir = dirOf(name).also { it.mkdirs() }
        File(dir, NAME).writeText(name)

        val cat = byName.getOrPut(name) { Cat(name, dir) }
        cat.examples = cat.examples + crops.mapIndexed { index, bitmap ->
            val file = File(dir, "${System.currentTimeMillis()}_$index.jpg")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            embedder.embed(bitmap)
        }
        refresh()
        crops.size
    }

    fun setAuthorized(name: String, authorized: Boolean) = synchronized(this) {
        val cat = byName[name] ?: return@synchronized
        cat.authorized = authorized
        if (authorized) File(cat.dir, AUTHORIZED).createNewFile() else File(cat.dir, AUTHORIZED).delete()
        refresh()
    }

    fun authorized(name: String): Boolean = snapshot.firstOrNull { it.name == name }?.authorized == true

    fun remove(name: String) = synchronized(this) {
        byName.remove(name)?.dir?.deleteRecursively()
        refresh()
    }

    private fun refresh() {
        snapshot = byName.values.toList()
    }

    private fun dirOf(name: String) = File(root, name.lowercase().filter { it.isLetterOrDigit() || it == '_' })

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }

    private companion object {
        const val NAME = "nome.txt"
        const val AUTHORIZED = "pode_abrir"
    }
}
