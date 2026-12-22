package com.leekleak.trafficlight.integrations

import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.model.DataPlanManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.security.KeyStore

class UpdateSimDataBasicTest {
    private val dataPlanManager = mockk<DataPlanManager>(relaxed = true)

    @Before
    fun setUp() {
        mockkStatic(KeyStore::class)
        every { KeyStore.getInstance(any<String>()) } returns mockk(relaxed = true)
        mockkObject(CryptoManager)
        every { CryptoManager.decrypt(any()) } answers { firstArg() }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `creates the fallback plan when only SIM plans were active`() = runTest {
        val simPlan = testPlan("sim", simIndex = 0)
        coEvery { dataPlanManager.getPlans() } returns listOf(simPlan)

        updateSimDataBasic(dataPlanManager)

        coVerify(exactly = 1) { dataPlanManager.createPlan(null, 0, "") }
        coVerify(exactly = 1) { dataPlanManager.addPlans(listOf(simPlan.copy(simIndex = -1))) }
    }

    @Test
    fun `reuses an existing fallback plan`() = runTest {
        val simPlan = testPlan("sim", simIndex = 0)
        val fallbackPlan = testPlan(DataPlan.NULL_SUBSCRIBER, simIndex = -1)
        coEvery { dataPlanManager.getPlans() } returns listOf(simPlan, fallbackPlan)

        updateSimDataBasic(dataPlanManager)

        coVerify(exactly = 0) { dataPlanManager.createPlan(any(), any(), any()) }
        coVerify(exactly = 1) {
            dataPlanManager.addPlans(listOf(simPlan.copy(simIndex = -1), fallbackPlan.copy(simIndex = 0)))
        }
    }

    private fun testPlan(subscriberID: String, simIndex: Int) = DataPlan(
        hashedSubscriberID = subscriberID,
        encryptedSubscriberID = subscriberID,
        simIndex = simIndex,
    )
}
