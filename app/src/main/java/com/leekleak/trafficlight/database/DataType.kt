package com.leekleak.trafficlight.database

import android.content.Context
import android.net.NetworkCapabilities
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.leekleak.core.R
import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.DataUID

/**
 *
 * Data Type
 *
 */
enum class DataType(
    @StringRes override val labelRes: Int,
    @DrawableRes override val iconRes: Int,
    val queryIndices: List<Int>
) : LabelIconProvider {
    All(
        R.string.all_networks,
        R.drawable.resource_public,
        listOf(NetworkCapabilities.TRANSPORT_CELLULAR, NetworkCapabilities.TRANSPORT_WIFI)
    ),
    Mobile(R.string.cellular, R.drawable.cellular, listOf(NetworkCapabilities.TRANSPORT_CELLULAR)),
    Wifi(R.string.wifi, R.drawable.wifi, listOf(NetworkCapabilities.TRANSPORT_WIFI)),
    None(R.string.none, R.drawable.close, emptyList())
}

/**
 *
 * Data Direction
 *
 */
enum class DataDirection(
    @StringRes override val labelRes: Int,
    @DrawableRes override val iconRes: Int
) : LabelIconProvider {
    Bidirectional(R.string.bidirectional, R.drawable.mobiledata_arrows),
    Download(R.string.download, R.drawable.arrow_downward_alt),
    Upload(R.string.upload, R.drawable.arrow_upward_alt)
}

/**
 *
 * Data State
 *
 */
enum class DataState(
    @StringRes override val labelRes: Int,
    @DrawableRes override val iconRes: Int
) : LabelIconProvider {
    All(R.string.all_states, R.drawable.select_all),
    Foreground(R.string.foreground, R.drawable.flip_to_front),
    Background(R.string.background, R.drawable.flip_to_back)
}

interface LabelIconProvider {
    @get:StringRes val labelRes: Int
    @get:DrawableRes val iconRes: Int
}

/**
 *
 * Query
 *
 */
data class UsageQuery (
    val dataType: DataType,
    val dataDirection: DataDirection = DataDirection.Bidirectional,
    val dataUID: DataUID = allApp,
    val dataState: DataState = DataState.All,
) {
    fun toString(context: Context): String {
        if (dataType == DataType.None) return context.getString(dataType.labelRes)
        val parts = buildList {
            add(context.getString(dataType.labelRes))
            if (dataDirection != DataDirection.Bidirectional)
                add(context.getString(dataDirection.labelRes))
            if (dataState != DataState.All)
                add(context.getString(dataState.labelRes))
            if (dataUID.uidQuery != null)
                add(dataUID.getName(context))
        }

        val isRtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        return (if (isRtl) parts.reversed() else parts).joinToString(" · ")
    }
}
