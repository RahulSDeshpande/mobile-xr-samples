package dev.mise

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mise.cook.Recipes
import dev.mise.timers.TimerService
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowPowerManager

@RunWith(AndroidJUnit4::class)
class TimerServiceTest {
    private val app: MiseApplication = ApplicationProvider.getApplicationContext()
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val pasta = Recipes.first { it.id == "tomato-butter-pasta" }

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.session.start(pasta)
        settle()
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()
    private fun pass(seconds: Long) =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    private fun finished(title: String): Notification? = notifications.allNotifications
        .find { it.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == title }

    @Test
    fun `the service starts with the first timer and not before`() {
        assertNull(shadowOf(app).peekNextStartedService())
        app.session.startTimer(2)
        app.session.startTimer(3)
        settle()
        assertEquals(TimerService::class.java.name, shadowOf(app).nextStartedService.component?.className)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test
    fun `the service holds the processor awake until the last timer ends`() {
        app.session.startTimer(2)
        app.session.startTimer(3)
        settle()
        val controller = Robolectric.buildService(TimerService::class.java, Intent())
            .create().startCommand(0, 1)
        val service = shadowOf(controller.get())
        settle()
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld)
        val shown = service.lastForegroundNotification
        assertEquals("Garlic", shown.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("Then Tomatoes", shown.extras.getCharSequence(Notification.EXTRA_TEXT).toString())

        pass(125)
        assertFalse(service.isStoppedBySelf)
        assertEquals(
            "Tomatoes",
            service.lastForegroundNotification.extras.getCharSequence(Notification.EXTRA_TITLE).toString(),
        )

        pass(480)
        assertTrue(service.isStoppedBySelf)
        controller.destroy()
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    @Test
    fun `an ended timer raises an alarm that goes away when it is started again`() {
        app.session.startTimer(2)
        pass(121)
        assertNotNull(finished("Garlic: time's up"))
        app.session.startTimer(2)
        settle()
        assertNull(finished("Garlic: time's up"))
    }

    @Test
    fun `the alarm only sounds when no screen is speaking`() {
        app.isPhoneScreenVisible = true
        app.session.startTimer(2)
        pass(121)
        assertTrue(isSilent(finished("Garlic: time's up")!!))

        app.isPhoneScreenVisible = false
        app.session.startTimer(2)
        pass(121)
        assertFalse(isSilent(finished("Garlic: time's up")!!))
    }

    /** How NotificationCompat marks one: grouped, with only the group's summary allowed to sound. */
    private fun isSilent(notification: Notification) =
        notification.groupAlertBehavior == Notification.GROUP_ALERT_SUMMARY

    @Test
    fun `alarms go away with the session`() {
        app.session.startTimer(2)
        pass(121)
        app.session.end()
        settle()
        assertNull(finished("Garlic: time's up"))
    }
}
