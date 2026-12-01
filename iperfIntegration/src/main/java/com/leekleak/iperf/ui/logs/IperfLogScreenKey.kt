package com.leekleak.iperf.ui.logs

import androidx.navigation3.runtime.NavKey
import com.leekleak.iperf.IperfSide
import kotlinx.serialization.Serializable

@Serializable
data class IperfLogScreenKey(val side: IperfSide) : NavKey
