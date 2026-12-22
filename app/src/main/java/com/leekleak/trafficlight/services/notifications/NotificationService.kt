package com.leekleak.trafficlight.services.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.provider.Settings
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.model.DataPlanManager
import com.leekleak.trafficlight.model.PermissionManager
import com.leekleak.trafficlight.services.overlay.OverlayContent
import com.leekleak.trafficlight.services.overlay.OverlayWindow
import com.leekleak.trafficlight.services.overlay.SpeedGraphOverlayContent
import com.leekleak.trafficlight.services.overlay.SplitOverlayContent
import com.leekleak.trafficlight.ui.tools.overlay.OverlayType
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import timber.log.Timber
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class NotificationService : LifecycleService() {
    private val appPreferenceRepo: AppPreferenceRepo by inject()
    private val dataPlanManager: DataPlanManager by inject()
    private val permissionManager: PermissionManager by inject()
    private var overlay: OverlayWindow? = null
    private var overlayType: OverlayType? = null
    private var foregroundNotification: PersistentNotification? = null
    private var notificationIDCounter = AtomicInteger(1)
    private val activeNotifications = Collections.synchronizedList(mutableListOf<PersistentNotification>())
    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    activeNotifications.forEach { it.screenStateChange(true) }
                    overlay?.screenStateChange(true)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    activeNotifications.forEach { it.screenStateChange(false) }
                    overlay?.screenStateChange(false)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Timber.i("Creating UsageService")

        registerReceiver(screenStateReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })

        lifecycleScope.launch {
            appPreferenceRepo.notification.collect { enabled ->
                if (enabled) {
                    val id = notificationIDCounter.getAndIncrement()
                    val notif = get<SpeedNotification> { parametersOf(lifecycleScope, id) }
                    activeNotifications.add(notif)
                    notif.start()
                    updateForegroundNotification()
                } else {
                    val notif = activeNotifications.find { it is SpeedNotification }
                    notif?.let { notification ->
                        activeNotifications.remove(notification)
                        updateForegroundNotification()
                        notification.cancel()
                    }
                }
            }
        }
        lifecycleScope.launch {
            combine(
                appPreferenceRepo.overlay,
                appPreferenceRepo.overlayType,
                permissionManager.overlayPermission
            ) { enabled, type, _ -> type.takeIf { enabled } }.collect { enabledType ->
                val type = enabledType?.takeIf { Settings.canDrawOverlays(this@NotificationService) }
                if (type == overlayType) return@collect

                overlay?.close()
                overlay = type?.let {
                    val content: OverlayContent = when (it) {
                        OverlayType.Graph -> get<SpeedGraphOverlayContent>()
                        OverlayType.Split -> get<SplitOverlayContent>()
                    }
                    get<OverlayWindow> { parametersOf(lifecycleScope, content) }.also { window -> window.show() }
                }
                overlayType = type
            }
        }
        lifecycleScope.launch {
            dataPlanManager.activePlansWithNotifications.collect { list ->
                val activePlanNotifications = activeNotifications.filterIsInstance<PlanNotification>()
                val activeHashes = list.map { it.hashedSubscriberID }.toSet()
                list.forEach { plan ->
                    val notification = activePlanNotifications.find { it.hashedSubscriberID == plan.hashedSubscriberID }
                    if (notification != null || !plan.notification) return@forEach

                    val id = notificationIDCounter.getAndIncrement()
                    val notif = get<PlanNotification> { parametersOf(lifecycleScope, id, plan.hashedSubscriberID) }
                    activeNotifications.add(notif)
                    notif.start()
                    updateForegroundNotification()
                }
                activePlanNotifications.forEach { notification ->
                    if (notification.hashedSubscriberID !in activeHashes) {
                        activeNotifications.remove(notification)
                        updateForegroundNotification()
                        notification.cancel()
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay?.configurationChange(newConfig)
    }

    override fun onDestroy() {
        unregisterReceiver(screenStateReceiver)
        activeNotifications.forEach { it.cancel() }
        activeNotifications.clear()
        overlay?.close()
        overlay = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        Timber.i("Starting background service")
        updateForegroundNotification()
        return START_STICKY
    }

    fun updateForegroundNotification() {
        if (activeNotifications.contains(foregroundNotification)) return
        val firstNotification = activeNotifications.firstOrNull()

        if (firstNotification != null) {
            try {
                Timber.i("Starting foreground service")
                firstNotification.startForeground(this)
                firstNotification.start()
                foregroundNotification = firstNotification
            } catch (e: SecurityException) {
                Timber.e(e, "Failed to start foreground service due to permissions")
            } catch (e: IllegalStateException) {
                Timber.e(e, "Failed to start foreground service due to state")
            }
        } else if (foregroundNotification != null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foregroundNotification = null
        }
    }

    companion object {
        fun startService(context: Context) {
            try {
                context.startService(Intent(context, NotificationService::class.java))
            } catch (e: SecurityException) {
                Timber.e(e, "Failed to start NotificationService due to permissions")
            } catch (e: IllegalStateException) {
                Timber.e(e, "Failed to start NotificationService due to background limits")
            }
        }
    }
}