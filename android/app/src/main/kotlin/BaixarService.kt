package io.github.nuccig.hilohelper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import io.github.nuccig.hilohelper.Textos.t

/** Só a notificação: em primeiro plano, o Android não corta a rede do download, que corre em `Programa`. */
class BaixarService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            Textos.iniciar(this)
            startForeground(AVISO, aviso(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (e: Exception) {                        // negado: o download segue sem o serviço
            Log.w(MARCA, "download sem serviço", e)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** O `dataSync` tem limite de horas por dia. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    private fun aviso(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, t("android.baixar.canal"), NotificationManager.IMPORTANCE_LOW)
        )
        // o pedido do launcher: traz a tarefa como está, sem outra tela por cima
        val abrir = PendingIntent.getActivity(
            this, 0, packageManager.getLaunchIntentForPackage(packageName)!!, PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CANAL)
            .setSmallIcon(R.drawable.aviso)
            .setContentTitle(t("android.baixando_versao", "versao" to Programa.naLinha?.versao.orEmpty()))
            .setContentIntent(abrir)
            .setOngoing(true)
            .apply {                                    // sem isto o Android 12+ pode segurar a notificação por 10 s
                if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            .build()
    }

    companion object {
        private const val MARCA = "HiLo"
        private const val CANAL = "atualizacao"
        private const val AVISO = 2                     // o 1 é de `CapturaService`

        /** Ligar só com o app na tela. `startService`: um download que acaba logo não derruba o app. */
        fun segurar(contexto: Context, ligar: Boolean) {
            val servico = Intent(contexto, BaixarService::class.java)
            try {
                if (ligar) contexto.startService(servico) else contexto.stopService(servico)
            } catch (e: Exception) {
                Log.w(MARCA, "serviço do download", e)
            }
        }
    }
}
