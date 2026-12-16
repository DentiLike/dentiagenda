package com.dentilike.dentiagenda

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.google.androidbrowserhelper.trusted.DelegationService

/**
 * v1.7: los avisos de DentiAgenda llegan por Chrome y Chrome se los pasa a esta app.
 * Aquí se publican en un canal propio que suena con res/raw/aviso.mp3 (el sonido de Dentilike).
 */
class AvisosService : DelegationService() {

    override fun onAreNotificationsEnabled(channelName: String): Boolean {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return false
        val canal = Avisos.canal(this) ?: return true
        return canal.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun onNotifyNotificationWithChannel(
        platformTag: String,
        platformId: Int,
        notification: Notification,
        channelName: String
    ): Boolean {
        if (!onAreNotificationsEnabled(channelName)) return false
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val b = Notification.Builder.recoverBuilder(this, notification)
        if (Build.VERSION.SDK_INT >= 26) {
            b.setChannelId(Avisos.CANAL)
        } else if ((notification.defaults and Notification.DEFAULT_SOUND) != 0) {
            // Android 7: el sonido va en la notificación
            @Suppress("DEPRECATION")
            b.setDefaults(notification.defaults and Notification.DEFAULT_SOUND.inv())
            @Suppress("DEPRECATION")
            b.setSound(Avisos.sonido(this))
            @Suppress("DEPRECATION")
            b.setVibrate(longArrayOf(0, 250, 120, 250, 120, 450))
        }
        nm.notify(platformTag, platformId, b.build())
        return true
    }
}

object Avisos {
    /** Si algún día cambia el sonido, hay que cambiar este id: Android no deja cambiar el sonido de un canal ya creado. */
    const val CANAL = "avisos_dentilike_2"   // v1.9: con vibración propia

    fun sonido(ctx: Context): Uri = Uri.parse("android.resource://" + ctx.packageName + "/" + R.raw.aviso)

    /** Crea (una vez) el canal con el sonido de Dentilike y quita los canales viejos que creaba la versión anterior. */
    fun canal(ctx: Context): NotificationChannel? {
        if (Build.VERSION.SDK_INT < 26) return null
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.getNotificationChannel(CANAL)?.let { return it }
        val c = NotificationChannel(CANAL, "Avisos DentiAgenda", NotificationManager.IMPORTANCE_DEFAULT)
        c.description = "Solicitudes de cita, confirmaciones y recordatorios, con el sonido de Dentilike"
        c.setSound(
            sonido(ctx),
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        c.enableVibration(true)
        c.vibrationPattern = longArrayOf(0, 250, 120, 250, 120, 450)   // corto-corto-largo
        nm.createNotificationChannel(c)
        try {
            nm.notificationChannels
                .filter { it.id != CANAL && (it.id.endsWith("_channel_id") || it.id.startsWith("avisos_dentilike_")) }
                .forEach { nm.deleteNotificationChannel(it.id) }
        } catch (e: Exception) {
        }
        return nm.getNotificationChannel(CANAL) ?: c
    }
}
