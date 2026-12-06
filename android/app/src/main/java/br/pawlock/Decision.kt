package br.pawlock

/** Gata que o app reconheceu, e se ela pode abrir. */
class Recognized(val name: String, val authorized: Boolean)

/**
 * Regras de decisão puras, sem Android, para poderem ser testadas.
 *
 * O laço da câmera e a nomeação só chamam estas funções.
 */
object Decision {

    /** Aberto por padrão: a tigela só fecha se reconheceu alguma gata bloqueada. */
    fun lidOpen(recognized: List<Recognized>): Boolean = recognized.none { !it.authorized }

    /**
     * Nomear como bloqueada uma gata que o app mostrou como `?` conta como
     * abertura indevida: a tampa ficou aberta para ela enquanto era desconhecida.
     */
    fun countsFalseOpen(wasUnknown: Boolean, authorized: Boolean, ageMs: Long, thresholdMs: Long): Boolean =
        wasUnknown && !authorized && ageMs >= thresholdMs
}
