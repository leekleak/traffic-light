package com.leekleak.trafficlight.integrations

import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telephony.SubscriptionInfo
import com.leekleak.shizukuintegration.ShizukuHelper
import com.leekleak.trafficlight.BuildConfig
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.model.DataPlanManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

class ShizukuServicesProviderImpl(
    private val dataPlanManager: DataPlanManager,
    private val appPreferenceRepo: AppPreferenceRepo,
    private val scope: CoroutineScope,
): ShizukuServicesProvider {

    val shizukuHelper = ShizukuHelper(
        BuildConfig.APPLICATION_ID,
        BuildConfig.DEBUG,
        BuildConfig.VERSION_CODE
    ) {
        scope.launch { updateSimData() }
    }

    private fun getSubscriptionInfos(): List<SubscriptionInfo>? = shizukuHelper.getSubscriptionInfos()

    private fun getSubscriberID(subscriptionId: Int): String? = shizukuHelper.getSubscriberID(subscriptionId)

    override suspend fun updateSimData() {
        val running = shizukuRunning()
        // The permission can't be queried while Shizuku is stopped, so use the last known value.
        val granted = if (running) {
            shizukuPermission() == PERMISSION_GRANTED
        } else {
            appPreferenceRepo.shizukuPermissionGranted.first()
        }

        if (!granted) {
            updateSimDataBasic(dataPlanManager)
        } else if (running) {
            val activeSims = (getSubscriptionInfos() ?: return)
                .sortedBy { it.simSlotIndex }
                .map { info -> getSubscriberID(info.subscriptionId) to info }
            val plans = dataPlanManager.getPlans().assignSims(
                activeSims.map { [id, info] -> ActiveSim(id ?: DataPlan.NULL_SUBSCRIBER, info.simSlotIndex) }
            ) ?: return
            val knownHashes = plans.map { it.hashedSubscriberID }
            activeSims.forEach { [activeID, info] ->
                if (activeID != null && CryptoManager.hashIdentifier(activeID) !in knownHashes) {
                    dataPlanManager.createPlan(
                        plainSubscriberID = activeID,
                        simIndex = info.simSlotIndex,
                        carrierName = info.carrierName?.toString() ?: ""
                    )
                }
            }
            dataPlanManager.addPlans(plans)
        }
    }

    override fun shizukuRunning(): Boolean = shizukuHelper.shizukuRunning()
    override fun shizukuPermission(): Int = shizukuHelper.shizukuPermission()
    override fun shizukuRequestPermission(): Unit = shizukuHelper.shizukuRequestPermission()

    override fun enable(): Boolean {
        return try {
            shizukuHelper.bind()
            true
        } catch (e: RuntimeException) {
            Timber.e(e, "Failure binding to shizuku")
            false
        }
    }

    override fun disable() {
        try {
            shizukuHelper.unbind()
        } catch (e: RuntimeException) {
            Timber.e(e, "Failure unbinding from shizuku")
        }
    }
}