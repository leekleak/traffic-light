package com.leekleak.trafficlight.ui.navigation

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import androidx.navigation3.runtime.deeplink.UriDeepLinkMatcher
import com.leekleak.trafficlight.MainActivity

private const val PLANS_URI = "trafficlight://plans"

private val planMatcher = UriDeepLinkMatcher(
    uriPattern = "$PLANS_URI/{${DataPlansKey::selectedPlanHash.name}}".toUri(),
    serializer = DataPlansKey.serializer(),
)

fun planIntent(context: Context, hashedSubscriberID: String): Intent =
    Intent(context, MainActivity::class.java).apply {
        // Must stay in the URI: PendingIntents that differ only by extras are treated as the same one
        data = "$PLANS_URI/$hashedSubscriberID".toUri()
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

fun planPendingIntent(context: Context, hashedSubscriberID: String): PendingIntent =
    PendingIntent.getActivity(
        context, 0, planIntent(context, hashedSubscriberID), PendingIntent.FLAG_IMMUTABLE
    )

fun Intent.deepLinkKey(): NavKey? {
    val uri = data ?: return null
    return planMatcher.match(DeepLinkRequest(uri))?.key?.copy(openedAt = System.currentTimeMillis())
}
