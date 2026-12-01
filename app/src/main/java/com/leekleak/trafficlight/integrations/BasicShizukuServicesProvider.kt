package com.leekleak.trafficlight.integrations

import android.content.pm.PackageManager
import com.leekleak.trafficlight.model.DataPlanManager

class BasicShizukuServicesProvider(val dataPlanManager: DataPlanManager): ShizukuServicesProvider {
    override suspend fun updateSimData() { updateSimDataBasic(dataPlanManager) }
    override fun shizukuRunning(): Boolean = false
    override fun shizukuPermission(): Int = PackageManager.PERMISSION_DENIED
    override fun shizukuRequestPermission() = Unit
    override fun enable() = true
    override fun disable() = Unit
}
