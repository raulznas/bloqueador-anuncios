package com.raul.bloqueador

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock

/**
 * Notificación con el botón «Activar pase». Solo aparece mientras juegas a un
 * juego en modo Elegibles (y si has elegido la notificación como forma de
 * activar el pase). Al pulsarlo, el siguiente anuncio se deja ver.
 */
object NotificacionPase {
    private const val CANAL = "pase_v2"
    private const val ID = 4242
    const val ACCION_ACTIVAR = "com.raul.bloqueador.ACTIVAR_PASE"
    const val ACCION_CANCELAR = "com.raul.bloqueador.CANCELAR_PASE"

    private var juegoActual: String? = null

    fun permitida(c: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun crearCanal(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CANAL) != null) return
        nm.deleteNotificationChannel("pase")
        // Importancia normal (sale en la lista principal y en la barra de estado) pero sin sonido ni vibración.
        val canal = NotificationChannel(CANAL, "Pase de recompensa", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Botón para dejar ver el próximo anuncio mientras juegas"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(canal)
    }

    /** Muestra (o actualiza) la notificación para el juego que tienes delante. */
    /** Devuelve null si se mostró, o el motivo si no se pudo. */
    fun mostrar(c: Context, paquete: String, nombreJuego: String): String? {
        if (!permitida(c)) return "falta el permiso de notificaciones"
        juegoActual = paquete
        crearCanal(c)
        val nm = c.getSystemService(NotificationManager::class.java) ?: return "sin gestor de notificaciones"
        if (!nm.areNotificationsEnabled()) return "las notificaciones de AdPass están desactivadas en Android"
        val canalActual = nm.getNotificationChannel(CANAL)
        if (canalActual != null && canalActual.importance == NotificationManager.IMPORTANCE_NONE) return "el canal «Pase de recompensa» está desactivado"

        val activo = Pase.activa()
        val accion = if (activo) ACCION_CANCELAR else ACCION_ACTIVAR
        val pi = PendingIntent.getBroadcast(
            c, if (activo) 2 else 1,
            Intent(c, ReceptorPase::class.java).setAction(accion),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val abrirApp = PendingIntent.getActivity(
            c, 3,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val b = Notification.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_regalo)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(abrirApp)
            .setColor(0xFF6750A4.toInt())

        if (activo) {
            val fin = System.currentTimeMillis() + Pase.segundosRestantes() * 1000L
            b.setContentTitle("🎁 Pase activo")
                .setContentText("El próximo anuncio de $nombreJuego se dejará ver. Pulsa ya el botón de recompensa.")
                .setUsesChronometer(true)
                .setShowWhen(true)
                .setWhen(fin)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) b.setChronometerCountDown(true)
            b.addAction(Notification.Action.Builder(null, "Cancelar pase", pi).build())
        } else {
            b.setContentTitle("AdPass · $nombreJuego")
                .setContentText("¿Vas a pedir una recompensa? Activa el pase antes de pulsar el botón.")
                .addAction(Notification.Action.Builder(null, "🎁 Activar pase", pi).build())
        }
        return try {
            nm.notify(ID, b.build())
            null
        } catch (e: Exception) {
            "error al mostrarla: ${e.javaClass.simpleName} ${e.message ?: ""}"
        }
    }

    fun quitar(c: Context) {
        juegoActual = null
        c.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }

    fun juegoMostrado(): String? = juegoActual
}

/** Recibe los toques en los botones de la notificación. */
class ReceptorPase : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        when (intent.action) {
            NotificacionPase.ACCION_ACTIVAR -> {
                Pase.armar(c)
                PorteroService.instancia?.alActivarPaseDesdeNotificacion()
            }
            NotificacionPase.ACCION_CANCELAR -> Pase.gastar(c)
        }
    }
}
