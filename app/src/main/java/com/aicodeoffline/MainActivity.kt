package com.aicodeoffline

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(15, 18, 25)
    private val panelColor = Color.rgb(26, 31, 42)
    private val accentColor = Color.rgb(115, 145, 255)
    private val secondaryText = Color.rgb(170, 180, 198)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.setBackgroundColor(backgroundColor)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
            setBackgroundColor(backgroundColor)
        }

        val title = TextView(this).apply {
            text = "AI Code Offline"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Tu asistente privado de programación"
            textSize = 14f
            setTextColor(secondaryText)
            setPadding(0, dp(6), 0, dp(22))
        }
        root.addView(subtitle)

        val statusPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(panelColor)
        }

        val statusTitle = TextView(this).apply {
            text = "PROYECTO INICIAL"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
        }
        statusPanel.addView(statusTitle)

        val statusMessage = TextView(this).apply {
            text = "La aplicación base está instalada. El motor llama.cpp y el selector GGUF se incorporarán en las siguientes etapas."
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, 0)
        }
        statusPanel.addView(statusMessage)
        root.addView(statusPanel)

        val sectionTitle = TextView(this).apply {
            text = "PRÓXIMAS CAPACIDADES"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
            setPadding(0, dp(26), 0, dp(10))
        }
        root.addView(sectionTitle)

        val capabilities = listOf(
            "Chat de texto completamente local",
            "Carga de modelos GGUF desde el almacenamiento",
            "Instrucciones de sistema editables",
            "Importación y análisis de proyectos ZIP",
            "Mejoras de código con protección de archivos originales"
        )

        capabilities.forEach { capability ->
            val item = TextView(this).apply {
                text = "•  $capability"
                textSize = 14f
                setTextColor(secondaryText)
                setPadding(0, dp(7), 0, dp(7))
            }
            root.addView(item)
        }

        val footer = TextView(this).apply {
            text = "Diseñada para funcionar sin permisos de Internet."
            textSize = 12f
            setTextColor(secondaryText)
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }
        root.addView(footer)

        val spacer = TextView(this)
        root.addView(
            spacer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val version = TextView(this).apply {
            text = "Versión 0.1.0 • Base Android"
            textSize = 12f
            setTextColor(secondaryText)
            gravity = Gravity.CENTER
        }
        root.addView(version)

        setContentView(root)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
