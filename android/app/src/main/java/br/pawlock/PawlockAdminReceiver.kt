package br.pawlock

import android.app.admin.DeviceAdminReceiver

/** Só existe para o S9 poder virar device owner e travar a tela no Pawlock. */
class PawlockAdminReceiver : DeviceAdminReceiver()
