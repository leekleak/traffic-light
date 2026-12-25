package com.leekleak.trafficlight.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_SCREEN_ON
import android.content.IntentFilter
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.Dispatchers
import timber.log.Timber
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalAtomicApi::class, ExperimentalGlanceApi::class)
class WidgetReceiver: GlanceAppWidgetReceiver() {
    override val coroutineContext: CoroutineContext get() = Dispatchers.IO
    override val glanceAppWidget: GlanceAppWidget get() = Widget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        registerReceiver(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SCREEN_ON -> {
                startAlarmManager(context)
            }
            else -> {
                super.onReceive(context, intent)
            }
        }
    }

    override fun onDisabled(context: Context?) {
        context?.let { unregisterReceiver(it) }
        super.onDisabled(context)
    }

    fun registerReceiver(context: Context) {
        if (registered.load()) return
        context.applicationContext.registerReceiver(this, IntentFilter().apply {
            addAction(ACTION_SCREEN_ON)
        })
        registered.store(true)
    }

    fun unregisterReceiver(context: Context) {
        if (!registered.load()) return
        try {
            context.applicationContext.unregisterReceiver(this)
            registered.store(false)
        } catch (e: IllegalArgumentException) {
            Timber.e(e, "WidgetReceiver not registered")
        }
    }

    companion object {
        private var registered = AtomicBoolean(false)
    }
}