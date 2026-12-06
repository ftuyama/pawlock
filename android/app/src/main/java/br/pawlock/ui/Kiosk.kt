package br.pawlock.ui

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import br.pawlock.PawlockAdminReceiver

/**
 * Tela cheia e, se o app for device owner (ver README), tarefa travada:
 * sem barra de status, sem Home, sem Recentes. Sem device owner só esconde
 * as barras — o usuário traz de volta deslizando.
 */
fun Activity.enterKiosk() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        hide(WindowInsetsCompat.Type.systemBars())
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    val dpm = getSystemService(DevicePolicyManager::class.java)
    if (!dpm.isDeviceOwnerApp(packageName)) return
    val admin = ComponentName(this, PawlockAdminReceiver::class.java)
    dpm.setLockTaskPackages(admin, arrayOf(packageName))
    startLockTask()
}
