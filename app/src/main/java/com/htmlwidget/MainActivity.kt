package com.htmlwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {
    private fun template() = assets.open("default.html").bufferedReader().readText()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val prefs = getSharedPreferences("w", MODE_PRIVATE)
        val et = EditText(this).apply {
            setText(prefs.getString("html", null) ?: template())
            gravity = Gravity.TOP
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val save = Button(this).apply {
            text = "Сохранить и запустить"
            setOnClickListener {
                prefs.edit().putString("html", et.text.toString()).apply()
                startForegroundService(Intent(this@MainActivity, WidgetService::class.java))
                Toast.makeText(this@MainActivity, "Запущено", Toast.LENGTH_SHORT).show()
            }
        }
        val pin = Button(this).apply {
            text = "Добавить виджет на рабочий стол"
            setOnClickListener {
                val m = getSystemService(AppWidgetManager::class.java)
                if (m.isRequestPinAppWidgetSupported) {
                    m.requestPinAppWidget(ComponentName(this@MainActivity, WidgetProvider::class.java), null, null)
                } else {
                    Toast.makeText(this@MainActivity, "Добавьте из списка виджетов на рабочем столе", Toast.LENGTH_LONG).show()
                }
            }
        }
        val reset = Button(this).apply {
            text = "Вернуть шаблон расписания"
            setOnClickListener { et.setText(template()) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 48, 24, 24)
            addView(save)
            addView(pin)
            addView(reset)
            addView(et, LinearLayout.LayoutParams(-1, 0, 1f))
        })
    }
}
