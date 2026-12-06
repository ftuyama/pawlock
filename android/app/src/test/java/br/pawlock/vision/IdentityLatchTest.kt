package br.pawlock.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IdentityLatchTest {

    private val latch = IdentityLatch(requiredMisses = 3)

    @Test
    fun leituraBoa_defineNome() {
        assertEquals("ferinha", latch.update("ferinha", holdOnMiss = true))
    }

    @Test
    fun autorizada_someNaPrimeiraFalha() {
        latch.update("tetef", holdOnMiss = false)
        assertNull(latch.update(null, holdOnMiss = false))
    }

    @Test
    fun bloqueada_aguentaDuasFalhas() {
        latch.update("ferinha", holdOnMiss = true)
        assertEquals("ferinha", latch.update(null, holdOnMiss = true))
        assertEquals("ferinha", latch.update(null, holdOnMiss = true))
    }

    @Test
    fun bloqueada_someNaTerceiraFalha() {
        latch.update("ferinha", holdOnMiss = true)
        repeat(2) { latch.update(null, holdOnMiss = true) }
        assertNull(latch.update(null, holdOnMiss = true))
    }

    @Test
    fun leituraBoa_zeraAsFalhas() {
        latch.update("ferinha", holdOnMiss = true)
        latch.update(null, holdOnMiss = true)
        latch.update(null, holdOnMiss = true)
        latch.update("ferinha", holdOnMiss = true)
        assertEquals("ferinha", latch.update(null, holdOnMiss = true))
    }

    @Test
    fun outraGata_trocaNaHora() {
        latch.update("ferinha", holdOnMiss = true)
        assertEquals("tetef", latch.update("tetef", holdOnMiss = false))
    }

    @Test
    fun claim_seguraNomeManual() {
        latch.claim("ferinha")
        assertEquals("ferinha", latch.update(null, holdOnMiss = true))
    }
}
