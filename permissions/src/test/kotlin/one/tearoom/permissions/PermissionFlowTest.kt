package one.tearoom.permissions

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.CAMERA
import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state machine against a fake device: every row of the skill's matrix that a flow can see. */
class PermissionFlowTest {
    private val texts = PermissionTexts(reason = 1, denied = 2, blocked = 3, allow = 4, openSettings = 5, notNow = 6, partial = 7)
    private val backgroundTexts = texts.copy(reason = 11, denied = 12, blocked = 13)
    private val device = FakeDevice()
    private val results = mutableListOf<PermissionState>()

    private fun flow(permission: AppPermission, initialAsk: PermissionAsk? = null) =
        PermissionFlow(permission, device, initialAsk) { results += it }

    private val camera = AppPermission(PermissionKind.Camera, texts)
    private val cameraOnScreen = AppPermission(PermissionKind.Camera, texts, explain = Explain.SCREEN)
    private val location = AppPermission(PermissionKind.Location(), texts, explain = Explain.SCREEN)
    private val widgets = AppPermission(PermissionKind.BackgroundLocation(), backgroundTexts, explain = Explain.SCREEN, first = location)

    @Test fun `fresh install, the reason first, then the dialog, then the feature`() {
        val flow = flow(camera)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)

        flow.start()
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
        assertNull(device.launched)

        flow.proceed()
        assertEquals(listOf(CAMERA), device.launched)
        assertTrue(flow.state.value.busy)
        assertNull(flow.state.value.ask)

        device.grant(CAMERA)
        device.answer(flow)
        assertEquals(PermissionStatus.GRANTED, flow.state.value.status)
        assertFalse(flow.state.value.busy)
        assertEquals(1, results.size)
        assertTrue(results.single().usable)
    }

    @Test fun `the screen says why, the dialog at once`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        assertEquals(listOf(CAMERA), device.launched)
    }

    @Test fun `already granted, the feature runs at once, nothing is asked`() {
        device.grant(CAMERA)
        val flow = flow(camera)
        flow.start()
        assertNull(device.launched)
        assertEquals(1, results.size)
        assertTrue(results.single().usable)
    }

    @Test fun `only this time, granted now, asked again on the next start`() {
        device.grant(CAMERA)
        flow(camera).start()
        assertTrue(results.single().usable)

        // The next process: the grant is gone, Android would show its dialog again.
        device.revokeAll()
        val next = flow(cameraOnScreen)
        assertEquals(PermissionStatus.NOT_ASKED, next.state.value.status)
        next.start()
        assertEquals(listOf(CAMERA), device.launched)
    }

    @Test fun `deny once, the text names the permission, the control asks again with the reason`() {
        val flow = flow(camera)
        flow.start()
        flow.proceed()
        device.rationale += CAMERA
        device.answer(flow, dialog = true)

        assertEquals(PermissionStatus.DENIED, flow.state.value.status)
        assertNull(flow.state.value.ask)
        assertEquals(2, PermissionStatus.DENIED.textRes(flow.texts))
        assertFalse(results.single().usable)

        flow.start()
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
    }

    @Test fun `deny twice, no dialog any more, the settings path instead of a dead button`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.rationale += CAMERA
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.DENIED, flow.state.value.status)

        flow.start()
        device.rationale -= CAMERA
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
        assertTrue(device.marked(PermissionKind.Camera))
        assertEquals(2, results.size)

        // The next process remembers the line, unconfirmed; the tap asks Android once more and the silent answer confirms it.
        device.launched = null
        val next = flow(cameraOnScreen)
        assertEquals(PermissionStatus.BLOCKED, next.state.value.status)
        assertFalse(next.state.value.confirmed)
        next.start()
        assertEquals(listOf(CAMERA), device.launched)
        device.answer(next, dialog = false)
        assertEquals(PermissionStatus.BLOCKED, next.state.value.status)
        assertEquals(PermissionAsk.SETTINGS, next.state.value.ask)
        assertTrue(next.state.value.confirmed)

        // Seen in this process: straight to the settings path.
        device.launched = null
        next.dismiss()
        next.start()
        assertNull(device.launched)
        assertEquals(PermissionAsk.SETTINGS, next.state.value.ask)
    }

    @Test fun `a stale mark, Android asks again and the dialog clears it`() {
        device.mark(PermissionKind.Camera)
        val flow = flow(cameraOnScreen)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)

        flow.start()
        assertEquals(listOf(CAMERA), device.launched)
        // A dialog stood and was refused once: Android explains from now on.
        device.rationale += CAMERA
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.DENIED, flow.state.value.status)
        assertFalse(device.marked(PermissionKind.Camera))

        // An unsure answer while the mark stands confirms it: the mark and the answer agree.
        device.mark(PermissionKind.Camera)
        device.rationale -= CAMERA
        flow.start()
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertTrue(flow.state.value.confirmed)
    }

    @Test fun `blocked in the settings, no dialog comes and the activity never pauses`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = false)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
    }

    @Test fun `a first dialog dismissed quickly is not blocked, Android asks again`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
        assertNull(flow.state.value.ask)
        assertFalse(device.marked(PermissionKind.Camera))
    }

    @Test fun `turned off in the settings before the first ask, a slow silent answer with a flash, blocked at the second`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = true)
        assertNull(flow.state.value.ask)
        assertEquals(1, results.size)

        flow.start()
        assertEquals(listOf(CAMERA), device.launched)
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
        assertTrue(device.marked(PermissionKind.Camera))

        // A dialog that was answered in between resets the count.
        val other = flow(AppPermission(PermissionKind.Microphone, texts, explain = Explain.SCREEN))
        other.start()
        device.answer(other, dialog = true)
        device.rationale += android.Manifest.permission.RECORD_AUDIO
        other.start()
        device.answer(other, dialog = true)
        assertEquals(PermissionStatus.DENIED, other.state.value.status)
        device.rationale -= android.Manifest.permission.RECORD_AUDIO
        other.start()
        device.answer(other, dialog = true)
        assertEquals(PermissionStatus.NOT_ASKED, other.state.value.status)
    }

    @Test fun `a dialog dismissed without an answer is not blocked`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
        assertNull(flow.state.value.ask)
        assertFalse(device.marked(PermissionKind.Camera))
    }

    @Test fun `from the settings, a grant finishes, a refusal leaves the line on the screen`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = false)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)

        flow.openSettings()
        assertEquals(PermissionKind.Camera, device.settingsOpenedFor)
        assertTrue(flow.state.value.busy)
        flow.refresh()
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertNull(flow.state.value.ask)
        assertFalse(flow.state.value.busy)
        // The silent answer and the return from the settings are two answers.
        assertEquals(2, results.size)
        assertFalse(results.last().usable)

        flow.openSettings()
        device.grant(CAMERA)
        flow.refresh()
        assertTrue(flow.state.value.usable)
        assertTrue(results.last().usable)
        assertFalse(device.marked(PermissionKind.Camera))
    }

    @Test fun `revoked while running, the next resume shows the real state`() {
        device.grant(CAMERA)
        val flow = flow(camera)
        assertTrue(flow.state.value.usable)

        device.revokeAll()
        flow.refresh()
        assertFalse(flow.state.value.usable)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
        assertTrue(results.isEmpty())
    }

    @Test fun `background location, the foreground step first, the background from the same tap`() {
        val flow = flow(widgets)
        assertEquals(PermissionKind.Location(), flow.state.value.stage)
        assertEquals(1, flow.texts.reason)

        flow.start()
        assertEquals(listOf(ACCESS_COARSE_LOCATION), device.launched)
        device.grant(ACCESS_COARSE_LOCATION)
        device.answer(flow, dialog = true)

        // No tap in between: the background request follows at once.
        assertEquals(listOf(ACCESS_BACKGROUND_LOCATION), device.launched)
        assertEquals(PermissionKind.BackgroundLocation(), flow.state.value.stage)
        assertEquals(11, flow.texts.reason)
        assertTrue(results.isEmpty())

        device.grant(ACCESS_BACKGROUND_LOCATION)
        device.answer(flow, dialog = true)
        assertTrue(flow.state.value.usable)
        assertTrue(results.single().usable)
    }

    @Test fun `background location with the reason sheet, the disclosure between the steps`() {
        val sheet = AppPermission(PermissionKind.BackgroundLocation(), backgroundTexts, first = AppPermission(PermissionKind.Location(), texts))
        val flow = flow(sheet)
        flow.start()
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
        flow.proceed()
        device.grant(ACCESS_COARSE_LOCATION)
        device.answer(flow, dialog = true)

        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
        assertEquals(PermissionKind.BackgroundLocation(), flow.state.value.stage)
        assertEquals(listOf(ACCESS_COARSE_LOCATION), device.launched)
        flow.proceed()
        assertEquals(listOf(ACCESS_BACKGROUND_LOCATION), device.launched)
    }

    @Test fun `background location refused for good, the settings path, and the foreground stays usable`() {
        device.grant(ACCESS_COARSE_LOCATION)
        val flow = flow(widgets)
        assertEquals(PermissionKind.BackgroundLocation(), flow.state.value.stage)
        flow.start()
        assertEquals(listOf(ACCESS_BACKGROUND_LOCATION), device.launched)
        device.answer(flow, dialog = false)

        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
        assertFalse(results.single().usable)
        assertTrue(location.isUsableOn(device))
    }

    @Test fun `the foreground refused, the background is never asked for`() {
        val flow = flow(widgets)
        flow.start()
        device.rationale += ACCESS_COARSE_LOCATION
        device.answer(flow, dialog = true)
        assertEquals(PermissionKind.Location(), flow.state.value.stage)
        assertEquals(PermissionStatus.DENIED, flow.state.value.status)
        assertEquals(listOf(ACCESS_COARSE_LOCATION), device.launched)
        assertFalse(results.single().usable)
    }

    @Test fun `notifications before Android 13, nothing to ask, the feature runs`() {
        device.sdk = 32
        val flow = flow(AppPermission(PermissionKind.Notifications, texts))
        assertEquals(PermissionStatus.NOT_NEEDED, flow.state.value.status)
        flow.start()
        assertNull(device.launched)
        assertTrue(results.single().usable)

        device.sdk = 33
        val later = flow(AppPermission(PermissionKind.Notifications, texts))
        later.start()
        assertEquals(PermissionAsk.REASON, later.state.value.ask)
        later.proceed()
        assertEquals(listOf(POST_NOTIFICATIONS), device.launched)
    }

    @Test fun `approximate instead of precise, usable, said once, never asked for in a loop`() {
        device.grant(ACCESS_COARSE_LOCATION)
        val flow = flow(AppPermission(PermissionKind.Location(Precision.PRECISE), texts))
        assertEquals(PermissionStatus.PARTIAL, flow.state.value.status)
        assertTrue(flow.state.value.usable)
        assertEquals(7, PermissionStatus.PARTIAL.textRes(flow.texts))

        flow.start()
        assertNull(device.launched)
        assertTrue(results.single().usable)
    }

    @Test fun `precise required, approximate is asked for once more, a silent answer blocks`() {
        device.grant(ACCESS_COARSE_LOCATION)
        val flow = flow(AppPermission(PermissionKind.Location(Precision.PRECISE_REQUIRED), texts))
        assertFalse(flow.state.value.usable)
        flow.start()
        assertEquals(listOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION), device.launched)
        device.answer(flow, dialog = false)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
    }

    @Test fun `selected photos on Android 14 are partial and usable`() {
        device.grant(READ_MEDIA_VISUAL_USER_SELECTED)
        val flow = flow(AppPermission(PermissionKind.Media(), texts))
        assertEquals(PermissionStatus.PARTIAL, flow.state.value.status)
        assertTrue(flow.state.value.usable)
        device.grant(READ_MEDIA_IMAGES)
        flow.refresh()
        assertEquals(PermissionStatus.GRANTED, flow.state.value.status)
    }

    @Test fun `a stale mark goes once the system asks again or granted`() {
        device.mark(PermissionKind.Camera)
        device.rationale += CAMERA
        val flow = flow(camera)
        assertEquals(PermissionStatus.DENIED, flow.state.value.status)
        assertFalse(device.marked(PermissionKind.Camera))
    }

    @Test fun `an answer after the screen was rebuilt still finishes`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        val rebuilt = flow(cameraOnScreen)
        device.grant(CAMERA)
        rebuilt.onAnswer(mapOf(CAMERA to true))
        assertTrue(rebuilt.state.value.usable)
        assertTrue(results.single().usable)
    }

    @Test fun `a second tap while the dialog stands does nothing, dismiss closes the reason`() {
        val flow = flow(camera)
        flow.start()
        flow.dismiss()
        assertNull(flow.state.value.ask)
        flow.start()
        flow.proceed()
        device.launched = null
        flow.start()
        flow.proceed()
        assertNull(device.launched)
        // A resume while the dialog stands keeps waiting for the answer.
        flow.refresh()
        assertTrue(flow.state.value.busy)
    }

    @Test fun `the reason survives a rebuild through the initial ask`() {
        val flow = flow(camera, initialAsk = PermissionAsk.REASON)
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
        device.grant(CAMERA)
        flow.refresh()
        assertNull(flow.state.value.ask)
    }

    @Test fun `approximate allowed, precise refused, denied with the partial line, then blocked with the settings path`() {
        val precise = AppPermission(PermissionKind.Location(Precision.PRECISE_REQUIRED), texts, explain = Explain.SCREEN)
        device.grant(ACCESS_COARSE_LOCATION)
        device.rationale += ACCESS_FINE_LOCATION
        val flow = flow(precise)
        assertEquals(PermissionStatus.DENIED, flow.state.value.status)
        assertTrue(flow.state.value.partial)
        assertFalse(flow.state.value.usable)
        assertEquals(7, flow.state.value.textRes(flow.texts))

        // The second refusal of precise: blocked, the settings path, approximate still granted.
        flow.start()
        device.rationale -= ACCESS_FINE_LOCATION
        device.answer(flow, dialog = true)
        assertEquals(PermissionStatus.BLOCKED, flow.state.value.status)
        assertTrue(flow.state.value.partial)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
        assertEquals(3, flow.state.value.textRes(flow.texts))
        flow.dismiss()
        flow.start()
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
    }

    @Test fun `the settings option falls back to the app's text where Android names none`() {
        val withOption = AppPermission(PermissionKind.BackgroundLocation(), backgroundTexts.copy(option = 42), first = location)
        device.grant(ACCESS_COARSE_LOCATION)
        val flow = flow(withOption)
        assertEquals("Allow all the time", flow.settingsOption())
        device.option = ""
        assertEquals("text 42", flow.settingsOption())
        assertEquals("", flow(widgets).settingsOption())
    }

    @Test fun `not now on the reason counts as an answer, once`() {
        val flow = flow(camera)
        flow.start()
        flow.dismiss()
        assertEquals(1, results.size)
        assertFalse(results.single().usable)
        // Nothing open: no second answer.
        flow.dismiss()
        assertEquals(1, results.size)
    }

    @Test fun `not now on a settings path the start opened counts, one shown after an answer does not count twice`() {
        device.mark(PermissionKind.Camera)
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = false)
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
        assertEquals(1, results.size)
        flow.dismiss()
        assertEquals(1, results.size)

        flow.start()
        assertEquals(PermissionAsk.SETTINGS, flow.state.value.ask)
        flow.dismiss()
        assertEquals(2, results.size)
    }

    @Test fun `rotation during the foreground dialog, the answer continues the background step`() {
        val first = flow(widgets)
        first.start()
        assertEquals(listOf(ACCESS_COARSE_LOCATION), device.launched)
        first.paused()
        val saved = first.save()

        val rebuilt = flow(widgets)
        rebuilt.restore(saved)
        assertTrue(rebuilt.state.value.busy)
        device.grant(ACCESS_COARSE_LOCATION)
        device.answer(rebuilt)
        assertEquals(listOf(ACCESS_BACKGROUND_LOCATION), device.launched)
        assertEquals(PermissionKind.BackgroundLocation(), rebuilt.state.value.stage)
        assertTrue(results.isEmpty())
    }

    @Test fun `rotation during the background step, the answer finishes`() {
        device.grant(ACCESS_COARSE_LOCATION)
        val first = flow(widgets)
        first.start()
        assertEquals(listOf(ACCESS_BACKGROUND_LOCATION), device.launched)
        val saved = first.save()

        val rebuilt = flow(widgets)
        rebuilt.restore(saved)
        device.grant(ACCESS_BACKGROUND_LOCATION)
        device.answer(rebuilt)
        assertTrue(rebuilt.state.value.usable)
        assertTrue(results.single().usable)
    }

    @Test fun `rotation while in the settings, the return still answers`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = false)
        flow.openSettings()
        val saved = flow.save()
        results.clear()

        val rebuilt = flow(cameraOnScreen)
        rebuilt.restore(saved)
        device.grant(CAMERA)
        rebuilt.refresh()
        assertTrue(rebuilt.state.value.usable)
        assertTrue(results.single().usable)
    }

    @Test fun `rotation keeps the reason sheet and the answers so far`() {
        val flow = flow(cameraOnScreen)
        flow.start()
        device.answer(flow, dialog = true)
        val saved = flow.save()

        // The unsure answer before the rotation still counts: a second one blocks.
        val rebuilt = flow(cameraOnScreen)
        rebuilt.restore(saved)
        rebuilt.start()
        device.answer(rebuilt, dialog = true)
        assertEquals(PermissionStatus.BLOCKED, rebuilt.state.value.status)

        val microphone = AppPermission(PermissionKind.Microphone, texts)
        val sheet = flow(microphone)
        sheet.start()
        val again = flow(microphone)
        again.restore(sheet.save())
        assertEquals(PermissionAsk.REASON, again.state.value.ask)
        again.dismiss()
        assertFalse(results.last().usable)
    }

    private fun AppPermission.isUsableOn(platform: PermissionPlatform): Boolean {
        val granted = granted(platform)
        return PermissionPolicy.stage(kind, granted, platform.sdk) == kind && PermissionPolicy.usable(kind, granted, platform.sdk)
    }

    /** A device whose grants, rationales, clock and marks the test sets. */
    private val listener = AppPermission(PermissionKind.NotificationListener("app.Listener"), texts)

    @Test fun `notification access, the reason, then its settings page instead of a dialog, granted on the way back`() {
        val flow = flow(listener)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)

        flow.start()
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)

        flow.proceed()
        assertNull(device.launched)
        assertEquals(listener.kind, device.settingsOpenedFor)
        assertTrue(flow.state.value.busy)
        assertTrue(results.isEmpty())

        flow.paused()
        device.access += listener.kind
        flow.refresh()
        assertEquals(PermissionStatus.GRANTED, flow.state.value.status)
        assertFalse(flow.state.value.busy)
        assertTrue(results.single().usable)
    }

    @Test fun `notification access left off in the settings, not asked again, never blocked, the next tap explains again`() {
        val flow = flow(listener)
        repeat(3) {
            flow.start()
            assertEquals(PermissionAsk.REASON, flow.state.value.ask)
            flow.proceed()
            flow.paused()
            flow.refresh()
            assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
            assertNull(flow.state.value.ask)
            assertFalse(flow.state.value.busy)
        }
        assertEquals(3, results.size)
        assertTrue(results.none { it.usable })
        assertNull(device.launched)
        assertFalse(device.marked(listener.kind))
    }

    @Test fun `notification access on the screen's own reason opens the page at once`() {
        val flow = flow(AppPermission(PermissionKind.NotificationListener("app.Listener"), texts, explain = Explain.SCREEN))
        flow.start()
        assertNull(flow.state.value.ask)
        assertEquals(PermissionKind.NotificationListener("app.Listener"), device.settingsOpenedFor)
    }

    @Test fun `notification access already on, the feature runs at once`() {
        device.access += listener.kind
        val flow = flow(listener)
        flow.start()
        assertNull(device.settingsOpenedFor)
        assertTrue(results.single().usable)
    }

    @Test fun `notification access turned off later, the resume shows it, the hint asks again`() {
        device.access += listener.kind
        val flow = flow(listener)
        assertTrue(flow.state.value.usable)

        device.access.clear()
        flow.paused()
        flow.refresh()
        assertFalse(flow.state.value.usable)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
        assertEquals(texts.reason, flow.state.value.textRes(texts))
        assertTrue(results.isEmpty())
    }

    @Test fun `notification access, a rotation in the settings, the return still answers`() {
        val first = flow(listener)
        first.start()
        first.proceed()
        val saved = first.save()

        val rebuilt = flow(listener)
        rebuilt.restore(saved)
        assertTrue(rebuilt.state.value.busy)
        device.access += listener.kind
        rebuilt.refresh()
        assertTrue(rebuilt.state.value.usable)
        assertTrue(results.single().usable)
    }

    private val alarm = AppPermission(PermissionKind.ExactAlarm, texts)

    @Test fun `exact alarms, the reason, then the alarms page instead of a dialog, granted on the way back`() {
        val flow = flow(alarm)
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)

        flow.start()
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
        flow.proceed()
        assertNull(device.launched)
        assertEquals(PermissionKind.ExactAlarm, device.settingsOpenedFor)
        assertTrue(results.isEmpty())

        flow.paused()
        device.access += PermissionKind.ExactAlarm
        flow.refresh()
        assertEquals(PermissionStatus.GRANTED, flow.state.value.status)
        assertTrue(results.single().usable)
    }

    @Test fun `exact alarms left off in the settings, not asked, never blocked, revoked later reads the same`() {
        val flow = flow(alarm)
        flow.start()
        flow.proceed()
        flow.paused()
        flow.refresh()
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
        assertNull(flow.state.value.ask)
        assertFalse(results.single().usable)
        assertFalse(device.marked(PermissionKind.ExactAlarm))

        device.access += PermissionKind.ExactAlarm
        flow.start()
        assertTrue(flow.state.value.usable)
        device.access.clear()
        flow.paused()
        flow.refresh()
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
    }

    @Test fun `full-screen notifications, the reason, then their page, granted on the way back, revoked later reads not asked`() {
        val flow = flow(AppPermission(PermissionKind.FullScreenIntent, texts))
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)

        flow.start()
        assertEquals(PermissionAsk.REASON, flow.state.value.ask)
        flow.proceed()
        assertNull(device.launched)
        assertEquals(PermissionKind.FullScreenIntent, device.settingsOpenedFor)

        flow.paused()
        device.access += PermissionKind.FullScreenIntent
        flow.refresh()
        assertEquals(PermissionStatus.GRANTED, flow.state.value.status)
        assertTrue(results.single().usable)

        device.access.clear()
        flow.paused()
        flow.refresh()
        assertEquals(PermissionStatus.NOT_ASKED, flow.state.value.status)
        assertFalse(device.marked(PermissionKind.FullScreenIntent))
    }

    @Test fun `before Android 12 exact alarms need nothing, no page opens`() {
        device.sdk = 30
        val flow = flow(alarm)
        assertEquals(PermissionStatus.NOT_NEEDED, flow.state.value.status)
        flow.start()
        assertNull(device.settingsOpenedFor)
        assertNull(device.launched)
        assertTrue(results.single().usable)
    }

    class FakeDevice : PermissionPlatform {
        override var sdk = 34
        private val granted = mutableSetOf<String>()
        val rationale = mutableSetOf<String>()
        private val marks = mutableSetOf<String>()
        var launched: List<String>? = null
        var settingsOpenedFor: PermissionKind? = null

        fun grant(vararg permissions: String) = granted.addAll(permissions)

        /** The special app accesses switched on in the settings. */
        val access = mutableSetOf<PermissionKind>()
        fun revokeAll() = granted.clear()
        fun mark(stage: PermissionKind) = marks.add(stage.permissions(sdk).first())
        fun marked(stage: PermissionKind) = stage.permissions(sdk).firstOrNull() in marks

        /** The system answers the open request with the grants as they stand; [dialog] says whether something stood in front of the activity. */
        fun answer(flow: PermissionFlow, dialog: Boolean = true) {
            if (dialog) flow.paused()
            flow.onAnswer(launched.orEmpty().associateWith { it in granted })
        }

        /** What Android names as the option; empty like Android 10 for "Allow all the time". */
        var option = "Allow all the time"

        override fun isGranted(permission: String) = permission in granted
        override fun hasAccess(stage: PermissionKind) = stage in access
        override fun showsRationale(permission: String) = permission in rationale
        override fun isMarkedBlocked(stage: PermissionKind) = stage.permissions(sdk).firstOrNull() in marks
        override fun markBlocked(stage: PermissionKind, blocked: Boolean) {
            val key = stage.permissions(sdk).firstOrNull() ?: return
            if (blocked) marks += key else marks -= key
        }
        override fun launch(permissions: List<String>) { launched = permissions }
        override fun openSettings(stage: PermissionKind) { settingsOpenedFor = stage }
        override fun settingsOption(stage: PermissionKind) = option
        override fun text(id: Int) = "text $id"
    }
}
