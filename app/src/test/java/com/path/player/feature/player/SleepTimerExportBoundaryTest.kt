package com.path.player.feature.player

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * APEX-03 regression guard for the Android boundary, not just for Kotlin behaviour.
 *
 * The playback service has to stay exported for MediaSession clients, so the sleep timer must
 * have its own non-exported entry point and must not be dispatched from the exported
 * `onStartCommand`. These assertions read the real manifest and the real sources; a future edit
 * that reopens the hole fails here even though it would compile and pass every other test.
 */
class SleepTimerExportBoundaryTest {

    @Test
    fun `the sleep timer receiver is declared and not exported`() {
        val receiver = application().child("receiver", ".feature.player.SleepTimerReceiver")
        assertNotNull("SleepTimerReceiver must be declared in the manifest", receiver)
        assertEquals(
            "another app must not be able to deliver sleep-timer actions to the receiver",
            "false",
            receiver!!.getAttribute("android:exported")
        )
        assertNull(
            "the receiver needs no permission and must not advertise an intent filter",
            receiver.child("intent-filter")
        )
        assertFalse(receiver.hasAttribute("android:permission"))
    }

    @Test
    fun `the playback service stays exported for MediaSession clients without a permission`() {
        val service = application().child("service", ".engine.playback.OsPlaybackService")
        assertNotNull(service)
        assertEquals("true", service!!.getAttribute("android:exported"))
        // Narrowing the service with a permission would break system media controls; the fix for
        // APEX-03 must not rely on that.
        assertFalse(
            "the playback service must not be gated by a new permission",
            service.hasAttribute("android:permission")
        )
        val actions = service.children("intent-filter")
            .flatMap { filter -> filter.children("action") }
            .map { action -> action.getAttribute("android:name") }
        assertTrue(
            "MediaSession discovery must keep working",
            actions.contains("androidx.media3.session.MediaSessionService")
        )
    }

    @Test
    fun `the exported service does not dispatch sleep timer actions`() {
        val service = mainSource("engine/playback/OsPlaybackService.kt").readText()
        assertFalse(
            "OsPlaybackService must not interpret sleep-timer actions: it is exported and any " +
                "installed app can start it",
            service.contains("SleepTimerScheduler.ACTION_")
        )
        val onStartCommand = service.codeOf("override fun onStartCommand(")
        assertFalse(
            "onStartCommand must not dispatch on the incoming action",
            onStartCommand.contains(".action") || onStartCommand.contains("SleepTimer")
        )
        assertTrue(
            "the service must still expose the in-process command target",
            service.contains("SleepTimerCommands.register(sleepTimerTarget)") &&
                service.contains("SleepTimerCommands.unregister(sleepTimerTarget)")
        )
    }

    @Test
    fun `the scheduler never starts the exported service`() {
        val scheduler = mainSource("feature/player/SleepTimerScheduler.kt").readText()
        assertFalse(
            "the scheduler must not send commands to the exported service",
            scheduler.contains("startService(") || scheduler.contains("OsPlaybackService")
        )
        assertTrue(
            "in-app commands must go through the in-process channel",
            scheduler.contains("SleepTimerCommands.arm(") &&
                scheduler.contains("SleepTimerCommands.cancel(") &&
                scheduler.contains("SleepTimerCommands.pause(")
        )
        assertTrue(
            "the alarm must target the non-exported receiver",
            scheduler.contains("PendingIntent.getBroadcast(") &&
                scheduler.contains("SleepTimerReceiver::class.java")
        )
    }

    private fun application(): Element {
        val manifest = repositoryFile("app/src/main/AndroidManifest.xml")
        val document = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(manifest)
        return document.documentElement.child("application")!!
    }

    private fun Element.child(tag: String, name: String): Element? =
        children(tag).firstOrNull { it.getAttribute("android:name") == name }

    private fun Element.child(tag: String): Element? = children(tag).firstOrNull()

    private fun Element.children(tag: String): List<Element> =
        (0 until childNodes.length)
            .map { index -> childNodes.item(index) }
            .filterIsInstance<Element>()
            .filter { it.tagName == tag }

    private fun mainSource(relativePath: String): File =
        repositoryFile("app/src/main/java/com/path/player/$relativePath")

    /**
     * Source text of one declaration, with comment lines removed, so a guard can check what the
     * code does without matching the explanation of what it no longer does.
     */
    private fun String.codeOf(signature: String): String {
        val start = indexOf(signature)
        assertTrue("missing declaration: $signature", start >= 0)
        val rest = substring(start)
        val end = rest.indexOf("\n    override fun ")
        val body = if (end < 0) rest else rest.substring(0, end)
        return body.lineSequence()
            .filterNot { line ->
                val trimmed = line.trim()
                trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")
            }
            .joinToString("\n")
    }

    /** Locates a repository file regardless of the test working directory. */
    private fun repositoryFile(relativePath: String): File {
        var candidate: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (candidate != null) {
            val direct = File(candidate, relativePath)
            if (direct.isFile) return direct
            candidate = candidate.parentFile
        }
        throw AssertionError("could not locate $relativePath from ${System.getProperty("user.dir")}")
    }
}
