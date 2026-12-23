package com.raul.bloqueador

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import android.os.Build

class MainActivity : Activity() {

    private data class App(val paquete: String, val nombre: String)

    private val handler = Handler(Looper.getMainLooper())
    private var todas: List<App> = emptyList()
    private var visibles: List<App> = emptyList()
    private val iconos = HashMap<String, Drawable?>()
    private var filtro = ""

    private lateinit var estado: TextView
    private lateinit var botonActivar: Button
    private lateinit var adaptador: Adaptador

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val lista = ListView(this)
        val cabecera = construirCabecera()
        lista.addHeaderView(cabecera, null, false)
        adaptador = Adaptador()
        lista.adapter = adaptador
        lista.setOnItemClickListener { _, _, pos, _ ->
            val i = pos - lista.headerViewsCount
            if (i in visibles.indices) elegirModo(visibles[i])
        }
        setContentView(lista)
        cargarApps()
    }

    override fun onResume() {
        super.onResume()
        refrescarEstado()
        adaptador.notifyDataSetChanged()
        val prefs = getSharedPreferences("actualizador", MODE_PRIVATE)
        val ultima = prefs.getLong("ultima_busqueda", 0L)
        if (System.currentTimeMillis() - ultima > 6 * 3600 * 1000L) {
            prefs.edit().putLong("ultima_busqueda", System.currentTimeMillis()).apply()
            buscarActualizacion(manual = false)
        }
    }

    // ---------- Actualizaciones ----------

    private var buscando = false

    private fun buscarActualizacion(manual: Boolean) {
        if (buscando) return
        buscando = true
        Thread {
            try {
                val v = Actualizador.buscarUltima()
                val actual = Actualizador.versionActual(this)
                handler.post {
                    buscando = false
                    if (v.numero > actual) {
                        AlertDialog.Builder(this)
                            .setTitle("Versión nueva: ${v.nombre}")
                            .setMessage(v.notas.ifBlank { "Hay una versión nueva disponible." })
                            .setPositiveButton("Actualizar") { _, _ -> actualizar(v) }
                            .setNegativeButton("Ahora no", null)
                            .show()
                    } else if (manual) {
                        Toast.makeText(this, "Ya tienes la última versión", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    buscando = false
                    if (manual) Toast.makeText(this, "No se pudo comprobar: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun actualizar(v: Actualizador.Version) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Falta un permiso")
                .setMessage("Para actualizarse sola, Bloqueador necesita permiso para instalar apps. Actívalo en la pantalla que se abre y vuelve a pulsar «Buscar actualizaciones».")
                .setPositiveButton("Abrir ajustes") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }
        val texto = TextView(this).apply {
            setPadding(dp(24), dp(16), dp(24), dp(8))
            text = "Descargando… 0 %"
        }
        val dialogo = AlertDialog.Builder(this)
            .setTitle(v.nombre)
            .setView(texto)
            .setCancelable(false)
            .show()
        Thread {
            try {
                val apk = Actualizador.descargar(this, v) { p ->
                    handler.post { texto.text = "Descargando… $p %" }
                }
                handler.post { texto.text = "Instalando…" }
                Actualizador.instalar(this, apk)
                handler.post { dialogo.dismiss() }
            } catch (e: Exception) {
                handler.post {
                    dialogo.dismiss()
                    Toast.makeText(this, "Error al actualizar: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    // ---------- Cabecera ----------

    private fun construirCabecera(): View {
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(8))
        }

        estado = TextView(this).apply { textSize = 16f }
        botonActivar = Button(this).apply {
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val ayudaRestringido = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.GRAY)
            text = "Si Android no te deja activarlo (\"ajuste restringido\"): ve a Información de la app → menú ⋮ → «Permitir ajustes restringidos», y vuelve a intentarlo."
        }
        val botonInfo = Button(this).apply {
            text = "Abrir información de la app"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }

        val chkBurbuja = CheckBox(this).apply {
            text = "Burbuja 🎁 en los juegos en modo Elegibles"
            isChecked = Ajustes.burbuja(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Ajustes.ponerBurbuja(this@MainActivity, v) }
        }
        val chkAuto = CheckBox(this).apply {
            text = "Dejar pasar sin ficha los anuncios que por su nombre parecen de recompensa"
            isChecked = Ajustes.autoRecompensa(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Ajustes.ponerAutoRecompensa(this@MainActivity, v) }
        }
        val chkSilencio = CheckBox(this).apply {
            text = "Silenciar mientras la cortina tapa un anuncio"
            isChecked = Ajustes.silenciar(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Ajustes.ponerSilenciar(this@MainActivity, v) }
        }
        val botonDuracion = Button(this)
        fun textoDuracion() {
            botonDuracion.text = "Duración de la ficha: ${Ajustes.duracionFicha(this)} s"
        }
        textoDuracion()
        botonDuracion.setOnClickListener {
            val opciones = listOf(15, 30, 45, 60, 90)
            val actual = Ajustes.duracionFicha(this)
            val siguiente = opciones[(opciones.indexOf(actual) + 1) % opciones.size]
            Ajustes.ponerDuracionFicha(this, siguiente)
            textoDuracion()
        }
        val version = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.GRAY)
            text = "Versión ${Actualizador.nombreVersionActual(this@MainActivity)} · en desarrollo"
        }
        val botonActualizar = Button(this).apply {
            text = "Buscar actualizaciones"
            setOnClickListener { buscarActualizacion(manual = true) }
        }
        val botonRegistro = Button(this).apply {
            text = "Ver registro de anuncios"
            setOnClickListener { startActivity(Intent(this@MainActivity, RegistroActivity::class.java)) }
        }

        val titulo = TextView(this).apply {
            text = "Apps"
            textSize = 20f
            setPadding(0, dp(16), 0, dp(4))
        }
        val explicacion = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.GRAY)
            text = "Toca una app para elegir su modo:\n" +
                Modo.values().joinToString("\n") { "• ${it.titulo}: ${it.explicacion}" }
        }
        val buscador = EditText(this).apply {
            hint = "Buscar app…"
            setSingleLine(true)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    filtro = s?.toString()?.trim()?.lowercase() ?: ""
                    aplicarFiltro()
                }
            })
        }

        listOf(
            estado, botonActivar, ayudaRestringido, botonInfo, chkBurbuja, chkAuto, chkSilencio,
            botonDuracion, botonRegistro, version, botonActualizar, titulo, explicacion, buscador,
        ).forEach { caja.addView(it) }
        return caja
    }

    private fun servicioActivado(): Boolean {
        val activados = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return PorteroService.activo || activados.contains("$packageName/")
    }

    private fun refrescarEstado() {
        if (servicioActivado()) {
            estado.text = "✅ Portero activado"
            estado.setTextColor(0xFF2E7D32.toInt())
            botonActivar.text = "Ajustes de accesibilidad"
        } else {
            estado.text = "❌ Portero desactivado: actívalo en Accesibilidad → Bloqueador"
            estado.setTextColor(0xFFC62828.toInt())
            botonActivar.text = "Activar Portero"
        }
    }

    // ---------- Lista de apps ----------

    private fun cargarApps() {
        Thread {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val res = pm.queryIntentActivities(intent, 0)
            val apps = res
                .map { App(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .filter { it.paquete != packageName }
                .distinctBy { it.paquete }
            handler.post {
                todas = apps
                aplicarFiltro()
            }
        }.start()
    }

    private fun aplicarFiltro() {
        visibles = todas
            .filter { filtro.isEmpty() || it.nombre.lowercase().contains(filtro) || it.paquete.contains(filtro) }
            .sortedWith(
                compareBy<App> { if (Ajustes.modo(this, it.paquete) == Modo.SIN_TOCAR) 1 else 0 }
                    .thenBy { it.nombre.lowercase() }
            )
        adaptador.notifyDataSetChanged()
    }

    private fun elegirModo(app: App) {
        val modos = Modo.values()
        val actual = Ajustes.modo(this, app.paquete)
        AlertDialog.Builder(this)
            .setTitle(app.nombre)
            .setSingleChoiceItems(
                modos.map { "${it.titulo} — ${it.explicacion}" }.toTypedArray(),
                modos.indexOf(actual),
            ) { d, which ->
                Ajustes.ponerModo(this, app.paquete, modos[which])
                d.dismiss()
                aplicarFiltro()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun icono(paquete: String): Drawable? =
        iconos.getOrPut(paquete) {
            try { packageManager.getApplicationIcon(paquete) } catch (_: PackageManager.NameNotFoundException) { null }
        }

    private inner class Adaptador : BaseAdapter() {
        override fun getCount() = visibles.size
        override fun getItem(position: Int): Any = visibles[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val fila = (convertView as? LinearLayout) ?: crearFila()
            val app = visibles[position]
            val img = fila.getChildAt(0) as ImageView
            val textos = fila.getChildAt(1) as LinearLayout
            val nombre = textos.getChildAt(0) as TextView
            val paquete = textos.getChildAt(1) as TextView
            val etiqueta = fila.getChildAt(2) as TextView

            img.setImageDrawable(icono(app.paquete))
            nombre.text = app.nombre
            paquete.text = app.paquete
            val modo = Ajustes.modo(this@MainActivity, app.paquete)
            etiqueta.text = modo.titulo
            etiqueta.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(modo.color)
            }
            return fila
        }

        private fun crearFila(): LinearLayout {
            val fila = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(10))
            }
            val img = ImageView(this@MainActivity)
            fila.addView(img, LinearLayout.LayoutParams(dp(40), dp(40)))
            val textos = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
            }
            textos.addView(TextView(this@MainActivity).apply { textSize = 16f; setSingleLine(true) })
            textos.addView(TextView(this@MainActivity).apply {
                textSize = 11f; setTextColor(Color.GRAY); setSingleLine(true)
            })
            fila.addView(textos, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val etiqueta = TextView(this@MainActivity).apply {
                setTextColor(Color.WHITE)
                textSize = 12f
                setPadding(dp(10), dp(4), dp(10), dp(4))
            }
            fila.addView(etiqueta)
            return fila
        }
    }
}
