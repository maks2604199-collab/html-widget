package com.htmlwidget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.URL

class WidgetService : Service() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var web: WebView
    private var ready = false
    @Volatile private var temp: Double? = null
    @Volatile private var code: Int? = null
    @Volatile private var running = true
    private val w = 800
    private val hh = 400

    // Частота кадров анимации. Если лагает, поставь 15 или 20.
    private val FPS = 30
    private val frameMs = 1000L / FPS

    // Один битмап на все кадры, чтобы не выделять память 30 раз в секунду
    private val bmp: Bitmap by lazy { Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888) }
    private val cv: Canvas by lazy { Canvas(bmp) }
    private val cn: ComponentName by lazy { ComponentName(this, WidgetProvider::class.java) }
    private val rv: RemoteViews by lazy { RemoteViews(packageName, R.layout.widget) }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("w", "Виджет", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "w")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("Виджет обновляется").build())
        web = WebView(applicationContext).apply {
            settings.javaScriptEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView?, u: String?) { ready = true }
            }
            measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(hh, View.MeasureSpec.EXACTLY))
            layout(0, 0, w, hh)
            onResume()
        }
        Thread {
            while (running) { loadWeather(); Thread.sleep(600_000) }
        }.also { it.isDaemon = true }.start()
        h.post(clock)
        h.post(frame)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        ready = false
        val html = getSharedPreferences("w", MODE_PRIVATE).getString("html", null)
            ?: assets.open("default.html").bufferedReader().readText()
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        return START_STICKY
    }

    private fun loadWeather() {
        try {
            val con = URL("https://api.open-meteo.com/v1/forecast?latitude=55.03&longitude=82.92&current=temperature_2m,weather_code")
                .openConnection().apply { connectTimeout = 10000; readTimeout = 10000 }
            val c = JSONObject(con.getInputStream().bufferedReader().readText()).getJSONObject("current")
            temp = c.getDouble("temperature_2m")
            code = c.getInt("weather_code")
        } catch (e: Exception) {}
    }

    // Раз в секунду: батарея, время, погода внутри страницы
    private val clock = object : Runnable {
        override fun run() {
            if (ready) {
                val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val lvl = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
                val sc = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val st = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val chg = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
                web.evaluateJavascript("tick(${lvl * 100 / sc},$chg,${temp ?: "null"},${code ?: "null"})", null)
            }
            h.postDelayed(this, 1000)
        }
    }

    // FPS раз в секунду: снимок страницы в виджет
    private val frame = object : Runnable {
        override fun run() {
            val t0 = SystemClock.uptimeMillis()
            if (ready) render()
            val spent = SystemClock.uptimeMillis() - t0
            h.postDelayed(this, maxOf(1L, frameMs - spent))
        }
    }

    private fun render() {
        web.draw(cv)
        rv.setImageViewBitmap(R.id.img, bmp)
        AppWidgetManager.getInstance(this).updateAppWidget(cn, rv)
    }

    override fun onDestroy() {
        running = false
        h.removeCallbacksAndMessages(null)
        web.destroy()
        bmp.recycle()
        super.onDestroy()
    }
}
