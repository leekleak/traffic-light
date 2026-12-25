package com.leekleak.trafficlight.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import com.leekleak.trafficlight.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DeepLinksTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `plan intent resolves to the plan it was created for`() {
        val key = planIntent(context, HASH_A).deepLinkKey() as DataPlansKey

        assertEquals(HASH_A, key.selectedPlanHash)
        assertNotEquals(DataPlansKey(HASH_A), key)
    }

    @Test
    fun `intent without data has no deep link`() {
        assertNull(Intent(context, MainActivity::class.java).deepLinkKey())
        assertNull(Intent(Intent.ACTION_MAIN).deepLinkKey())
    }

    @Test
    fun `unrelated uris have no deep link`() {
        listOf(
            "glance-action:///CALLBACK?appWidgetId=1",
            "https://plans/$HASH_A",
            "trafficlight://history/$HASH_A",
            "trafficlight://plans/$HASH_A/extra",
        ).forEach { uri ->
            assertNull(uri, Intent(Intent.ACTION_VIEW, uri.toUri()).deepLinkKey())
        }
    }

    @Test
    fun `each plan gets its own pending intent`() {
        assertEquals(planPendingIntent(context, HASH_A), planPendingIntent(context, HASH_A))
        assertNotEquals(planPendingIntent(context, HASH_A), planPendingIntent(context, HASH_B))
    }

    private companion object {
        val HASH_A = "a1".repeat(32)
        val HASH_B = "b2".repeat(32)
    }
}
