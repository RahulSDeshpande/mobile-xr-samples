package dev.mise

import android.Manifest
import android.app.Application
import android.os.Bundle
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mise.voice.AndroidEars
import dev.mise.voice.Heard
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSpeechRecognizer

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AndroidEarsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
    }

    /** The recogniser that was started last. */
    private fun recognizer(): ShadowSpeechRecognizer {
        ShadowLooper.idleMainLooper()
        return shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
    }

    @Test
    fun `without permission the microphone is left alone`() = runTest {
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        assertEquals(Heard.NotAllowed, AndroidEars(app).listen {})
    }

    @Test
    fun `words are passed on`() = runTest(UnconfinedTestDispatcher()) {
        val heard = async { AndroidEars(app).listen {} }
        recognizer().triggerOnResults(
            Bundle().apply {
                putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("next"))
            },
        )
        assertEquals(Heard.Words("next"), heard.await())
    }

    @Test
    fun `a missing language pack is reported as not ready when there is no second choice`() =
        runTest(UnconfinedTestDispatcher()) {
            val heard = async { AndroidEars(app).listen {} }
            recognizer().triggerOnError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
            assertEquals(Heard.NotReady, heard.await())
        }
}
