package br.pawlock.lid

import br.pawlock.Config
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Fala com o ESP32. O app só pede concessão; quem decide fechar é o ESP32,
 * sozinho, quando a concessão vence.
 */
class LidClient(private val base: String = Config.ESP32_BASE) {

    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var lastAction: String = "—"
        private set

    fun lease(force: Boolean = false) = send("lease", "/v1/lease", """{"ttl_ms":${Config.LEASE_MS}}""", force)

    fun close(force: Boolean = false) = send("close", "/v1/close", null, force)

    private fun send(action: String, path: String, body: String?, force: Boolean) {
        // O modo virtual só cala o laço automático. O botão de teste fura ele:
        // é justamente para descobrir se o servo e a rede respondem.
        if (Config.VIRTUAL_LID && !force) {
            lastAction = "$action (virtual)"
            return
        }
        executor.execute {
            try {
                val connection = URL(base + path).openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 500
                connection.readTimeout = 500
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }
                connection.responseCode
                connection.disconnect()
                lastAction = action
                lastError = null
            } catch (e: FileNotFoundException) {
                lastError = e.message
            } catch (e: Exception) {
                lastError = e.message
            }
        }
    }
}
