package dev.mise

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.xr.projected.experimental.ExperimentalProjectedApi
import androidx.xr.projected.testing.ProjectedTestRule
import dev.mise.cook.Recipes
import dev.mise.glasses.HudActivity
import dev.mise.phone.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalProjectedApi::class, ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GlassesLinkTest {
    @get:Rule
    val glasses = ProjectedTestRule()

    private val app: MiseApplication = ApplicationProvider.getApplicationContext()

    @Test
    fun `connected glasses are noticed`() = runTest {
        assertTrue(app.glasses.isConnected.first())
        glasses.isDeviceConnected = false
        assertFalse(app.glasses.isConnected.first())
    }

    @Test
    fun `showing the HUD launches it on the glasses display`() {
        ActivityScenario.launch(MainActivity::class.java).onActivity { phone ->
            assertTrue(app.glasses.showHud(from = phone))
            val started = shadowOf(phone).nextStartedActivityForResult
            assertEquals(HudActivity::class.java.name, started.intent.component?.className)
            assertTrue(started.options!!.getInt("android.activity.launchDisplayId") > 0)
        }
    }

    @Test
    fun `losing the glasses is reported rather than crashing`() {
        ActivityScenario.launch(MainActivity::class.java).onActivity { phone ->
            glasses.isDeviceConnected = false
            assertFalse(app.glasses.showHud(from = phone))
        }
    }

    @Test
    fun `the phone can take the HUD down and keeps the session`() {
        app.session.start(Recipes[1])
        val hud = ActivityScenario.launch(HudActivity::class.java)
        assertTrue(app.glasses.isHudShowing.value)
        hud.onActivity {
            app.glasses.hideHud()
            assertTrue(it.isFinishing)
        }
        hud.close()
        assertFalse(app.glasses.isHudShowing.value)
        assertEquals(Recipes[1], app.session.state.value.recipe)
    }
}
