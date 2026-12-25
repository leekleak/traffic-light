package com.leekleak.trafficlight.services.notifications

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.leekleak.core.R
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.ui.navigation.planPendingIntent
import com.leekleak.core.ui.components.MiniCardState
import timber.log.Timber

object WarningNotificationHelper {
    private const val BUDGET_NOTIFICATION_ID_OFFSET = 1000
    private const val SAFETY_NOTIFICATION_ID_OFFSET = 2000

    fun showBudgetWarning(context: Context, plan: DataPlan) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val simName = context.getString(R.string.sim_card) + " " + (plan.simIndex + 1)

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.warning)
            .setContentTitle(context.getString(R.string.budget_overshoot_notif_title))
            .setContentText(context.getString(R.string.budget_overshoot_notif_text, simName))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(planPendingIntent(context, plan.hashedSubscriberID))
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(BUDGET_NOTIFICATION_ID_OFFSET + plan.simIndex, notification)
        } catch (e: Exception) {
            Timber.e(e, "Failed to show budget warning")
        }
    }

    fun showSafetyWarning(context: Context, plan: DataPlan, state: MiniCardState) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val stateString = when (state) {
            MiniCardState.POSITIVE -> context.getString(R.string.safe)
            MiniCardState.NEUTRAL -> context.getString(R.string.neutral)
            MiniCardState.NEGATIVE -> context.getString(R.string.unsafe)
        }

        val simName = context.getString(R.string.sim_card) + " " + (plan.simIndex + 1)

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.shield)
            .setContentTitle(context.getString(R.string.safety_status_notif_title))
            .setContentText(context.getString(R.string.safety_status_notif_text, simName, stateString))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(planPendingIntent(context, plan.hashedSubscriberID))
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(SAFETY_NOTIFICATION_ID_OFFSET + plan.simIndex, notification)
        } catch (e: Exception) {
            Timber.e(e, "Failed to show safety warning")
        }
    }

    const val NOTIFICATION_CHANNEL_ID = "PlanWarningNotification"
}
