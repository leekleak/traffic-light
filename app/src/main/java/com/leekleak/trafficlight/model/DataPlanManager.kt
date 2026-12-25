package com.leekleak.trafficlight.model

import com.leekleak.core.util.localNow
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanDao
import com.leekleak.trafficlight.database.DataPlanSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock

data class DataPlanRefresh(
    val plan: DataPlan,
    val snapshot: DataPlanSnapshot,
)

class DataPlanManager(
    private val dao: DataPlanDao,
    private val networkUsageManager: NetworkUsageManager,
    private val clock: Clock = Clock.systemUTC(),
) {
    val activePlans: Flow<List<DataPlan>> = dao.activePlansFlow
    val activePlansWithNotifications: Flow<List<DataPlan>> = dao.getActivePlansWithNotificationsFlow()
    val activePlanNotificationsCount: Flow<Int> = dao.getActivePlansWithNotificationsCountFlow()

    private val snapshotCache = mutableMapOf<String, DataPlanSnapshot>()
    private val snapshotCacheMutex = Mutex()
    private val _snapshots = MutableStateFlow<Map<String, DataPlanSnapshot>>(emptyMap())
    val snapshots: StateFlow<Map<String, DataPlanSnapshot>> = _snapshots.asStateFlow()

    private val dataMutex = Mutex()

    suspend fun getPlan(hashedSubscriberID: String): DataPlan? = dao.getByHash(hashedSubscriberID)

    suspend fun getPlans(): List<DataPlan> = dao.getAll()

    suspend fun addPlan(plan: DataPlan) = dataMutex.withLock {
        invalidateSnapshot(plan.hashedSubscriberID)
        dao.add(plan)
    }

    suspend fun addPlans(plans: List<DataPlan>) = dataMutex.withLock {
        if (plans.isEmpty()) return@withLock
        plans.forEach { invalidateSnapshot(it.hashedSubscriberID) }
        dao.addAll(plans)
    }

    suspend fun createPlan(plainSubscriberID: String?, simIndex: Int, carrierName: String) {
        val subscriberID = plainSubscriberID ?: DataPlan.NULL_SUBSCRIBER
        addPlan(
            DataPlan(
                hashedSubscriberID = CryptoManager.hashIdentifier(subscriberID),
                encryptedSubscriberID = CryptoManager.encrypt(subscriberID),
                simIndex = simIndex,
                carrierName = carrierName
            )
        )
    }

    suspend fun resetPlan(hashedSubscriberID: String) = dataMutex.withLock {
        val plan = dao.getByHash(hashedSubscriberID) ?: return@withLock
        invalidateSnapshot(hashedSubscriberID)
        dao.add(
            DataPlan(
                hashedSubscriberID = plan.hashedSubscriberID,
                encryptedSubscriberID = plan.encryptedSubscriberID,
                simIndex = plan.simIndex,
                carrierName = plan.carrierName
            )
        )
    }

    suspend fun saveConfiguredPlan(plan: DataPlan): DataPlan = dataMutex.withLock {
        val now = clock.localNow()
        val start = plan.getStartDate(next = false, at = now)
        val expiry = plan.getStartDate(next = true, at = now)

        val configuredPlan = plan.copy(
            lastSafetyState = -1,
            mainStartStamp = start.toTimestamp(),
            mainExpiryStamp = expiry.toTimestamp(),
            budgetOvershotNotified = false,
            configured = true
        )
        // If the usage can't be read, take the entered usage as correct up to this moment
        val planToSave = plan.updateUsage(networkUsageManager, now)
            ?.let { configuredPlan.copy(lastUpdateStamp = it.lastUpdateStamp) }
            ?.withoutVolatileUsage(networkUsageManager, now)
            ?: configuredPlan.copy(lastUpdateStamp = now.toTimestamp())
        invalidateSnapshot(planToSave.hashedSubscriberID)
        dao.add(planToSave)
        planToSave
    }

    suspend fun computeUsage(plan: DataPlan, resetUsage: Boolean = false): DataPlanRefresh? {
        val now = clock.localNow()
        val basePlan = if (resetUsage) {
            plan.copy(
                mainDataUsed = 0,
                lastUpdateStamp = 0,
                extras = plan.extras.map { it.copy(dataUsed = 0) },
                mainStartStamp = plan.getStartDate(next = false, at = now).toTimestamp(),
                mainExpiryStamp = plan.getStartDate(next = true, at = now).toTimestamp(),
            )
        } else {
            plan
        }
        val [updatedPlan, snapshot] = withContext(Dispatchers.Default) {
            basePlan.updateUsageAndSnapshot(networkUsageManager, now)
        } ?: return null
        return DataPlanRefresh(updatedPlan, snapshot)
    }

    suspend fun getSnapshot(
        plan: DataPlan,
        maxAgeMs: Long = SNAPSHOT_UPDATE_MS
    ): DataPlanSnapshot? {
        val now = clock.millis()
        if (maxAgeMs > 0) {
            snapshotCacheMutex.withLock {
                snapshotCache[plan.hashedSubscriberID]
                    ?.takeIf { now - it.computedAt <= maxAgeMs }
                    ?.let { return it }
            }
        }

        val snapshot = withContext(Dispatchers.Default) {
            plan.getUsageSnapshot(networkUsageManager, clock.localNow())
        } ?: return null
        snapshotCacheMutex.withLock {
            snapshotCache[plan.hashedSubscriberID] = snapshot
            _snapshots.value = snapshotCache.toMap()
        }
        return snapshot
    }

    suspend fun getSnapshots(
        plans: List<DataPlan>,
        maxAgeMs: Long = SNAPSHOT_UPDATE_MS
    ): Map<String, DataPlanSnapshot> = coroutineScope {
        plans.map { plan ->
            async { getSnapshot(plan, maxAgeMs)?.let { plan.hashedSubscriberID to it } }
        }.awaitAll().filterNotNull().toMap()
    }

    suspend fun ensureSnapshots(maxAgeMs: Long = SNAPSHOT_UPDATE_MS) {
        val activePlans = dao.getActivePlans()
        if (activePlans.isNotEmpty()) {
            getSnapshots(activePlans, maxAgeMs)
        }
    }

    suspend fun refresh(): List<DataPlanRefresh> = dataMutex.withLock {
        val currentPlans = dao.getActivePlans()
        if (currentPlans.isEmpty()) return@withLock emptyList()

        val now = clock.localNow()
        val results = coroutineScope {
            currentPlans.map { plan ->
                async(Dispatchers.Default) {
                    plan.updateUsageAndSnapshot(networkUsageManager, now)
                        ?.let { [updatedPlan, snapshot] -> DataPlanRefresh(updatedPlan, snapshot) }
                }
            }.awaitAll().filterNotNull()
        }

        val changedPlans = results.map { it.plan }.filter { it !in currentPlans }
        if (changedPlans.isNotEmpty()) {
            dao.addAll(changedPlans)
        }

        snapshotCacheMutex.withLock {
            results.forEach { result ->
                snapshotCache[result.plan.hashedSubscriberID] = result.snapshot
            }
            _snapshots.value = snapshotCache.toMap()
        }

        results
    }

    suspend fun refreshPlan(hashedSubscriberID: String): DataPlanRefresh? = dataMutex.withLock {
        val plan = dao.getByHash(hashedSubscriberID) ?: return@withLock null
        val now = clock.localNow()
        val [updatedPlan, snapshot] = withContext(Dispatchers.Default) {
            plan.updateUsageAndSnapshot(networkUsageManager, now)
        } ?: return@withLock null
        if (updatedPlan != plan) {
            dao.add(updatedPlan)
        }
        snapshotCacheMutex.withLock {
            snapshotCache[hashedSubscriberID] = snapshot
            _snapshots.value = snapshotCache.toMap()
        }
        DataPlanRefresh(updatedPlan, snapshot)
    }

    private suspend fun invalidateSnapshot(hashedSubscriberID: String) {
        snapshotCacheMutex.withLock {
            if (snapshotCache.remove(hashedSubscriberID) != null) {
                _snapshots.value = snapshotCache.toMap()
            }
        }
    }

    companion object {
        const val SNAPSHOT_UPDATE_MS = 5_000L
    }
}
