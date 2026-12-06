package com.htmlwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

class WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        try { c.startForegroundService(Intent(c, WidgetService::class.java)) } catch (e: Exception) {}
    }
}
