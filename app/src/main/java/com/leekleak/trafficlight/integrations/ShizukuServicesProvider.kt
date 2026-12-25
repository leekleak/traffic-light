package com.leekleak.trafficlight.integrations

import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.model.DataPlanManager
import timber.log.Timber

interface ShizukuServicesProvider {
    suspend fun updateSimData()
    fun shizukuRunning(): Boolean
    fun shizukuPermission(): Int
    fun shizukuRequestPermission()
    fun enable(): Boolean
    fun disable()
}

data class ActiveSim(val subscriberID: String, val simIndex: Int)

/** Matches by hash, so that a plan whose ID can't be decrypted still finds its SIM and can be repaired. */
fun List<DataPlan>.assignSims(activeSims: List<ActiveSim>): List<DataPlan>? = runCatching {
    val hashedSims = activeSims.map { CryptoManager.hashIdentifier(it.subscriberID) to it }
    map { plan ->
        val sim = hashedSims.find { [hash, _] -> hash == plan.hashedSubscriberID }?.second
        when {
            sim == null -> plan.copy(simIndex = -1)
            plan.subscriber != null -> plan.copy(simIndex = sim.simIndex)
            else -> plan.copy(
                simIndex = sim.simIndex,
                encryptedSubscriberID = CryptoManager.encrypt(sim.subscriberID),
            )
        }
    }
}.onFailure { Timber.e(it, "Failed to match plans to SIMs") }.getOrNull()

suspend fun updateSimDataBasic(dataPlanManager: DataPlanManager) {
    val fallbackSim = ActiveSim(DataPlan.NULL_SUBSCRIBER, simIndex = 0)
    val newPlans = dataPlanManager.getPlans().assignSims(listOf(fallbackSim)) ?: return
    if (newPlans.none { it.simIndex >= 0 }) {
        dataPlanManager.createPlan(
            plainSubscriberID = null,
            simIndex = 0,
            carrierName = ""
        )
    }
    dataPlanManager.addPlans(newPlans)
}
