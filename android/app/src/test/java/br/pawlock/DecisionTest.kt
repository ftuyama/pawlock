package br.pawlock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecisionTest {

    private val tetef = Recognized("tetef", authorized = true)
    private val ferinha = Recognized("ferinha", authorized = false)

    @Test
    fun semNinguem_reconhecido_ficaAberta() {
        assertTrue(Decision.lidOpen(emptyList()))
    }

    @Test
    fun soAutorizadas_ficaAberta() {
        assertTrue(Decision.lidOpen(listOf(tetef)))
    }

    @Test
    fun bloqueada_reconhecida_fecha() {
        assertFalse(Decision.lidOpen(listOf(ferinha)))
    }

    @Test
    fun bloqueadaJuntoComAutorizada_fecha() {
        assertFalse(Decision.lidOpen(listOf(tetef, ferinha)))
    }

    @Test
    fun desconhecidaNomeadaComoBloqueada_contaFalsoAberto() {
        assertTrue(Decision.countsFalseOpen(wasUnknown = true, authorized = false, ageMs = 1500, thresholdMs = 1000))
    }

    @Test
    fun nomearUmaGataJaReconhecida_naoConta() {
        assertFalse(Decision.countsFalseOpen(wasUnknown = false, authorized = false, ageMs = 1500, thresholdMs = 1000))
    }

    @Test
    fun nomearAutorizada_naoConta() {
        assertFalse(Decision.countsFalseOpen(wasUnknown = true, authorized = true, ageMs = 1500, thresholdMs = 1000))
    }

    @Test
    fun passouRapidoDemais_naoConta() {
        assertFalse(Decision.countsFalseOpen(wasUnknown = true, authorized = false, ageMs = 500, thresholdMs = 1000))
    }
}
