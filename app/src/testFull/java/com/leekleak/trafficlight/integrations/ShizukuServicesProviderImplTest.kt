package com.leekleak.trafficlight.integrations

import android.content.pm.PackageManager.PERMISSION_DENIED
import com.leekleak.shizukuintegration.ShizukuHelper
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.model.DataPlanManager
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

    private fun verifyFallback() {
        coVerify(exactly = 1) { dataPlanManager.createPlan(null, 0, "") }
        coVerify(exactly = 1) { dataPlanManager.addPlans(listOf(simPlan.copy(simIndex = -1))) }
    }

    private fun TestScope.provider() = ShizukuServicesProviderImpl(dataPlanManager, appPreferenceRepo, this)
}
