package com.leekleak.trafficlight.integrations

import android.content.pm.PackageManager.PERMISSION_DENIED
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telephony.SubscriptionInfo
import com.leekleak.shizukuintegration.ShizukuHelper
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.model.DataPlanManager
import com.leekleak.trafficlight.testing.FakeDataPlanDao
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShizukuServicesProviderImplTest {
    private val dataPlanManager = mockk<DataPlanManager>(relaxed = true)
    private val appPreferenceRepo = mockk<AppPreferenceRepo>()
    private val simPlan = DataPlan(hashedSubscriberID = "sim", encryptedSubscriberID = "sim", simIndex = 0)

    @Before
    fun setUp() {
        mockkStatic(KeyStore::class)
        every { KeyStore.getInstance(any<String>()) } returns mockk(relaxed = true)
        mockkObject(CryptoManager)
        every { CryptoManager.decrypt(any()) } answers { firstArg() }
        every { CryptoManager.encrypt(any()) } answers { firstArg() }
        every { CryptoManager.hashIdentifier(any()) } answers { firstArg() }
        mockkConstructor(ShizukuHelper::class)
        coEvery { dataPlanManager.getPlans() } returns listOf(simPlan)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `SIM plans stay active while a granted Shizuku is stopped`() = runTest {
        every { anyConstructed<ShizukuHelper>().shizukuRunning() } returns false
        every { appPreferenceRepo.shizukuPermissionGranted } returns flowOf(true)

        provider().updateSimData()

        coVerify(exactly = 0) { dataPlanManager.addPlans(any()) }
        coVerify(exactly = 0) { dataPlanManager.createPlan(any(), any(), any()) }
    }

    @Test
    fun `falls back when Shizuku is stopped and was never granted`() = runTest {
        every { anyConstructed<ShizukuHelper>().shizukuRunning() } returns false
        every { appPreferenceRepo.shizukuPermissionGranted } returns flowOf(false)

        provider().updateSimData()

        verifyFallback()
    }

    @Test
    fun `falls back when a running Shizuku denies permission`() = runTest {
        every { anyConstructed<ShizukuHelper>().shizukuRunning() } returns true
        every { anyConstructed<ShizukuHelper>().shizukuPermission() } returns PERMISSION_DENIED
        every { appPreferenceRepo.shizukuPermissionGranted } returns flowOf(true)

        provider().updateSimData()

        verifyFallback()
    }

    @Test
    fun `a lone SIM in the second slot keeps its slot on every sync`() = runTest {
        activeSimInSecondSlot("imsi")
        val dao = FakeDataPlanDao()
        val provider = provider(DataPlanManager(dao, mockk()))

        provider.updateSimData()
        assertEquals(1, dao.plans.value.single().simIndex)

        provider.updateSimData()
        assertEquals(1, dao.plans.value.single().simIndex)
    }

    @Test
    fun `an unreadable plan is matched to its SIM and repaired`() = runTest {
        activeSimInSecondSlot("imsi")
        every { CryptoManager.decrypt("broken") } returns null
        val plan = DataPlan(hashedSubscriberID = "imsi", encryptedSubscriberID = "broken", simIndex = 1, note = "note")
        val dao = FakeDataPlanDao()
        dao.add(plan)

        provider(DataPlanManager(dao, mockk())).updateSimData()

        assertEquals(plan.copy(encryptedSubscriberID = "imsi"), dao.plans.value.single())
    }

    private fun activeSimInSecondSlot(subscriberID: String) {
        every { anyConstructed<ShizukuHelper>().shizukuRunning() } returns true
        every { anyConstructed<ShizukuHelper>().shizukuPermission() } returns PERMISSION_GRANTED
        every { anyConstructed<ShizukuHelper>().getSubscriptionInfos() } returns listOf(
            mockk<SubscriptionInfo> {
                every { subscriptionId } returns 7
                every { simSlotIndex } returns 1
                every { carrierName } returns "Carrier"
            }
        )
        every { anyConstructed<ShizukuHelper>().getSubscriberID(7) } returns subscriberID
    }

    private fun verifyFallback() {
        coVerify(exactly = 1) { dataPlanManager.createPlan(null, 0, "") }
        coVerify(exactly = 1) { dataPlanManager.addPlans(listOf(simPlan.copy(simIndex = -1))) }
    }

    private fun TestScope.provider(manager: DataPlanManager = dataPlanManager) =
        ShizukuServicesProviderImpl(manager, appPreferenceRepo, this)
}
