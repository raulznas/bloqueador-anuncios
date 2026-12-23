package com.raul.bloqueador

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Busca la última versión publicada en GitHub (Releases del repositorio),
 * la descarga y la instala encima de la actual.
 */
object Actualizador {
    private const val API = "https://api.github.com/repos/raulznas/bloqueador-anuncios/releases/latest"
    const val ACCION_RESULTADO = "com.raul.bloqueador.RESULTADO_INSTALACION"

    data class Version(val numero: Int, val nombre: String, val notas: String, val urlApk: String)

    @Suppress("DEPRECATION")
    fun versionActual(c: Context): Int {
        val info = c.packageManager.getPackageInfo(c.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toInt()
        else info.versionCode
    }

    fun nombreVersionActual(c: Context): String =
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?"

    /** Llamar desde un hilo de fondo. Devuelve la última versión publicada o lanza excepción. */
    fun buscarUltima(): Version {
        val con = URL(API).openConnection() as HttpURLConnection
        con.setRequestProperty("Accept", "application/vnd.github+json")
        con.setRequestProperty("User-Agent", "Bloqueador-Android")
        con.connectTimeout = 15000
        con.readTimeout = 15000
        try {
            if (con.responseCode != 200) throw Exception("GitHub respondió ${con.responseCode}")
            val json = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            val etiqueta = json.getString("tag_name")          // p. ej. "v0.1.7"
            val numero = etiqueta.substringAfterLast('.').toIntOrNull()
                ?: throw Exception("Etiqueta rara: $etiqueta")
            val assets = json.getJSONArray("assets")
            var url: String? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) {
                    url = a.getString("browser_download_url")
                    break
                }
            }
            return Version(
                numero = numero,
                nombre = json.optString("name", etiqueta),
                notas = json.optString("body", ""),
                urlApk = url ?: throw Exception("La versión no tiene APK"),
            )
        } finally {
            con.disconnect()
        }
    }

    /** Llamar desde un hilo de fondo. */
    fun descargar(c: Context, v: Version, progreso: (Int) -> Unit): File {
        val destino = File(c.cacheDir, "actualizacion.apk")
        var url = URL(v.urlApk)
        var con: HttpURLConnection
        var saltos = 0
        while (true) {
            con = url.openConnection() as HttpURLConnection
            con.instanceFollowRedirects = false
            con.setRequestProperty("User-Agent", "Bloqueador-Android")
            con.connectTimeout = 15000
            con.readTimeout = 30000
            val codigo = con.responseCode
            if (codigo in 300..399 && saltos < 5) {
                val siguiente = con.getHeaderField("Location") ?: throw Exception("Redirección sin destino")
                con.disconnect()
                url = URL(url, siguiente)
                saltos++
                continue
            }
            if (codigo != 200) throw Exception("Descarga falló: $codigo")
            break
        }
        try {
            val total = con.contentLengthLong
            var leidos = 0L
            con.inputStream.use { entrada ->
                destino.outputStream().use { salida ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = entrada.read(buf)
                        if (n < 0) break
                        salida.write(buf, 0, n)
                        leidos += n
                        if (total > 0) progreso((leidos * 100 / total).toInt())
                    }
                }
            }
        } finally {
            con.disconnect()
        }
        return destino
    }

    /** Llamar desde un hilo de fondo. Android pedirá confirmación si hace falta. */
    fun instalar(c: Context, apk: File) {
        val instalador = c.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(c.packageName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = instalador.createSession(params)
        instalador.openSession(id).use { sesion ->
            sesion.openWrite("bloqueador.apk", 0, apk.length()).use { salida ->
                apk.inputStream().use { it.copyTo(salida) }
                sesion.fsync(salida)
            }
            val intent = Intent(c, ResultadoInstalacion::class.java).setAction(ACCION_RESULTADO)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(c, id, intent, flags)
            sesion.commit(pi.intentSender)
        }
    }
}

/** Recibe la respuesta del instalador de Android. */
class ResultadoInstalacion : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android quiere que confirmes: abrimos su pantalla.
                @Suppress("DEPRECATION")
                val confirmar = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirmar != null) {
                    confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    c.startActivity(confirmar)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Registro.anotar(c, "⬆️ Actualización instalada")
            }
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "desconocido"
                Registro.anotar(c, "⚠️ La actualización falló: $msg")
                android.widget.Toast.makeText(c, "La actualización falló: $msg", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
}
