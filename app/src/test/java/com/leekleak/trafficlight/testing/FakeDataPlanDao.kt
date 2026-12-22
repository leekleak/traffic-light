package com.leekleak.trafficlight.testing

import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeDataPlanDao : DataPlanDao {
    val plans = MutableStateFlow<List<DataPlan>>(emptyList())

    override suspend fun getAll(): List<DataPlan> = plans.value

    override suspend fun getByHash(hashedID: String): DataPlan? =
        plans.value.find { it.hashedSubscriberID == hashedID }

    override val allPlansFlow: Flow<List<DataPlan>>
        get() = plans.map { it.sortedBy { plan -> plan.simIndex } }

    override val activePlansFlow: Flow<List<DataPlan>>
        get() = allPlansFlow.map { plans -> plans.filter { it.simIndex != -1 } }

    override fun getActivePlansWithNotificationsFlow(): Flow<List<DataPlan>> =
        activePlansFlow.map { plans -> plans.filter { it.notification } }

    override fun getActivePlansWithNotificationsCountFlow(): Flow<Int> =
        getActivePlansWithNotificationsFlow().map { it.size }

    override suspend fun getActivePlans(): List<DataPlan> =
        plans.value.filter { it.simIndex != -1 }.sortedBy { it.simIndex }

    override suspend fun add(dataPlan: DataPlan) {
        plans.update { current ->
            current.filterNot { it.hashedSubscriberID == dataPlan.hashedSubscriberID } + dataPlan
        }
    }

    override suspend fun addAll(plans: List<DataPlan>) {
        this.plans.update { current ->
            val updated = current.associateBy { it.hashedSubscriberID }.toMutableMap()
            plans.forEach { updated[it.hashedSubscriberID] = it }
            updated.values.toList()
        }
    }
}
