package com.raul.bloqueador

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class RegistroActivity : Activity() {
    private lateinit var texto: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val pad = (12 * d).toInt()

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val botones = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val compartir = Button(this).apply {
            text = "Compartir"
            setOnClickListener {
                val todo = Registro.leer(this@RegistroActivity).joinToString("\n")
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, todo)
                }
                startActivity(Intent.createChooser(i, "Compartir registro"))
            }
        }
        val borrar = Button(this).apply {
            text = "Borrar"
            setOnClickListener {
                Registro.borrar(this@RegistroActivity)
                cargar()
            }
        }
        botones.addView(compartir)
        botones.addView(borrar)

        texto = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(this).apply { addView(texto) }

        raiz.addView(botones)
        raiz.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(raiz)
    }

    override fun onResume() {
        super.onResume()
        cargar()
    }

    private fun cargar() {
        val l = Registro.leer(this)
        texto.text = if (l.isEmpty()) "Todavía no hay nada. Juega un rato a un juego vigilado y vuelve aquí." else l.joinToString("\n\n")
    }
}
