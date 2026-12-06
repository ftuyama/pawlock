package br.pawlock.vision

/**
 * Segura a identidade de um rastro entre leituras.
 *
 * Enquanto a gata anda, o recorte muda e o kNN erra alguns frames. Uma leitura
 * ruim não pode apagar o nome na hora. O nome de uma gata bloqueada é mantido
 * por algumas leituras ruins; o de uma autorizada cai na primeira, porque
 * segurar "Tetef" com a Ferinha na frente abriria a tigela.
 */
class IdentityLatch(private val requiredMisses: Int) {

    var name: String? = null
        private set

    private var misses = 0

    /** Aplica uma leitura; `read` nulo significa que não reconheceu ninguém. */
    fun update(read: String?, holdOnMiss: Boolean): String? {
        if (read != null) {
            name = read
            misses = 0
        } else if (name != null) {
            misses++
            if (!holdOnMiss || misses >= requiredMisses) {
                name = null
                misses = 0
            }
        }
        return name
    }

    /** Nomear no app é evidência forte: vale até a próxima leitura. */
    fun claim(read: String) {
        name = read
        misses = 0
    }
}
