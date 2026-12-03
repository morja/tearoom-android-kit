package one.tearoom.permissions

import android.Manifest

/**
 * One kind of runtime permission, as the apps use them: a feature asks for a kind, never for a
 * manifest permission by name. The kind knows which manifest permissions it means on each Android
 * version ([permissions]), which kind must be granted before it ([first]: the foreground location
 * before the background location) and when a grant is only part of what was asked ([partial]: the
 * approximate location, the selected photos). Only constants from `android.Manifest`, so the version
 * branches run in a plain JVM test.
 */
sealed class PermissionKind {
    /** The manifest permissions this kind asks for on [sdk]; empty when that Android version has no such runtime permission. */
    abstract fun permissions(sdk: Int): List<String>

    /** The kind that must be usable before this one is asked for; null for most kinds. */
    open fun first(sdk: Int): PermissionKind? = null

    /** Granted with only some of [permissions]: less than asked for, but something. */
    open fun partial(granted: Set<String>, sdk: Int): Boolean = false

    /** Whether a [partial] grant is enough for the feature. */
    open val partialUsable: Boolean get() = true

    /**
     * A special app access rather than a runtime permission (ADR-0007): Android grants it on a page of
     * its settings, with no dialog, no rationale and no block. The flow opens that page where it would
     * open the dialog and reads the access again on the way back. [permissions] then holds one key of
     * the kit, not a manifest permission, so the rules over granted sets stay the same.
     */
    open val settingsOnly: Boolean get() = false

    /** The device location while the app is in use. */
    data class Location(val precision: Precision = Precision.APPROXIMATE) : PermissionKind() {
        override fun permissions(sdk: Int) =
            if (precision == Precision.APPROXIMATE) listOf(COARSE) else listOf(FINE, COARSE)

        /** The user chose approximate although precise was asked for. */
        override fun partial(granted: Set<String>, sdk: Int) =
            precision != Precision.APPROXIMATE && COARSE in granted && FINE !in granted

        override val partialUsable: Boolean get() = precision != Precision.PRECISE_REQUIRED
    }

    /**
     * "Allow all the time", the second step after [Location] (Android 10 and later; before that the
     * foreground location covers the background). Android never offers it in the first dialog, so the
     * flow asks for the foreground location first and for this one only once that is granted.
     */
    data class BackgroundLocation(val precision: Precision = Precision.APPROXIMATE) : PermissionKind() {
        override fun permissions(sdk: Int) = if (sdk >= 29) listOf(BACKGROUND) else emptyList()
        override fun first(sdk: Int): PermissionKind = Location(precision)
    }

    /** Posting notifications, a runtime permission since Android 13; before that nothing is asked. */
    data object Notifications : PermissionKind() {
        override fun permissions(sdk: Int) = if (sdk >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
    }

    /**
     * Reading the user's photos, videos or audio from the media store. Prefer the photo picker and the
     * document picker, which need no permission; this kind is for an app that must read the library
     * itself. On Android 14 the user may grant selected photos only ([partial]).
     */
    data class Media(val images: Boolean = true, val video: Boolean = false, val audio: Boolean = false) : PermissionKind() {
        init {
            require(images || video || audio) { "Media asks for at least one of images, video, audio" }
        }

        override fun permissions(sdk: Int): List<String> = when {
            sdk >= 34 -> visual() + listOfNotNull(AUDIO.takeIf { audio }, USER_SELECTED.takeIf { images || video })
            sdk >= 33 -> visual() + listOfNotNull(AUDIO.takeIf { audio })
            else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        private fun visual() = listOfNotNull(IMAGES.takeIf { images }, VIDEO.takeIf { video })

        /**
         * "Select photos": Android 14 grants the selection and keeps the full library back. Only the visual
         * permissions can be partial; audio asked for alongside must be granted in full (REV-4 finding 7).
         */
        override fun partial(granted: Set<String>, sdk: Int) =
            sdk >= 34 && USER_SELECTED in granted && visual().any { it !in granted } && (!audio || AUDIO in granted)
    }

    /**
     * Bluetooth and Wi-Fi discovery and connection (Android 12 and later; before that Android ties
     * scanning to the fine location). Wi-Fi discovery on Android 12 still needs the location, fine
     * and coarse together. The app declares `neverForLocation` on `BLUETOOTH_SCAN` in its
     * manifest where it derives no location from the scan.
     */
    data class NearbyDevices(val scan: Boolean = true, val connect: Boolean = true, val wifi: Boolean = false) : PermissionKind() {
        init {
            require(scan || connect || wifi) { "NearbyDevices asks for at least one of scan, connect, wifi" }
        }

        override fun permissions(sdk: Int): List<String> = buildList {
            if (sdk >= 31) {
                if (scan) add(SCAN)
                if (connect) add(CONNECT)
            } else if (scan) {
                add(FINE)
            }
            if (wifi) {
                when {
                    sdk >= 33 -> add(NEARBY_WIFI)
                    // Android 12 ignores a request for the fine location without the coarse one (REV-4 finding 6).
                    sdk >= 31 -> addAll(listOf(FINE, COARSE))
                    FINE !in this -> add(FINE)
                }
            }
        }
    }

    /** The camera: ask on first use, handle a refusal, that is all. */
    data object Camera : PermissionKind() {
        override fun permissions(sdk: Int) = listOf(Manifest.permission.CAMERA)
    }

    /** The microphone: ask on first use, handle a refusal, that is all. */
    data object Microphone : PermissionKind() {
        override fun permissions(sdk: Int) = listOf(Manifest.permission.RECORD_AUDIO)
    }

    /** Step counting and activity recognition (a runtime permission since Android 10; before that nothing is asked). Lazy Moves' departures. */
    data object PhysicalActivity : PermissionKind() {
        override fun permissions(sdk: Int) = if (sdk >= 29) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()
    }

    /**
     * Reading the notifications and the media sessions of other apps through the app's own
     * `NotificationListenerService` ([service], its fully qualified class name; the package is the
     * app's). A special app access ([settingsOnly]): the reason, then the notification-access page of
     * Android's settings for that component, then the state read again on every resume. It is never
     * refused or blocked, only on or off, and the user may turn it off at any time (ADR-0007).
     */
    data class NotificationListener(val service: String) : PermissionKind() {
        init {
            require(service.isNotBlank()) { "NotificationListener needs the class name of the app's NotificationListenerService" }
        }

        override fun permissions(sdk: Int) = listOf(NOTIFICATION_LISTENER)
        override val settingsOnly: Boolean get() = true
    }

    /**
     * Scheduling exact alarms ("Alarms & reminders"), for an alarm the user set for a time, such as a
     * wake-up alarm through `AlarmManager.setAlarmClock`. A special app access ([settingsOnly]) from
     * Android 12; before that every app may schedule exact alarms and nothing is asked. The flow shows
     * the reason, opens the "Alarms & reminders" page for the app and reads the access again on every
     * resume. Only on or off, never refused or blocked (ADR-0008).
     *
     * The app declares `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />` in
     * its manifest. Android 14 and later no longer grant it to new installs, so the user switches it on.
     * Turning it off cancels all of the app's exact alarms; the app schedules them again when the access
     * comes back, on `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` and when it next
     * runs. `USE_EXACT_ALARM`, granted at install but restricted by Google Play to alarm-clock and calendar
     * apps, is a different way the kit does not cover.
     */
    data object ExactAlarm : PermissionKind() {
        override fun permissions(sdk: Int) = if (sdk >= 31) listOf(EXACT_ALARM) else emptyList()
        override val settingsOnly: Boolean get() = true
    }

    /**
     * Showing a full-screen notification over the lock screen, such as a ringing alarm or an incoming
     * call (`Notification.Builder.setFullScreenIntent`). A special app access ([settingsOnly]) from
     * Android 14; before that the manifest permission `USE_FULL_SCREEN_INTENT` grants it at install and
     * nothing is asked. Google Play grants it at install only to apps it has approved as an alarm clock or
     * a phone app, and the user may turn it off at any time; without it Android shows the notification
     * only as a banner and the screen stays dark. The flow shows the reason, opens the app's page for
     * full-screen notifications and reads the access again on every resume. Only on or off, never refused
     * or blocked (ADR-0013).
     *
     * The app declares `<uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />` in its
     * manifest and its use in the Play Console.
     */
    data object FullScreenIntent : PermissionKind() {
        override fun permissions(sdk: Int) = if (sdk >= 34) listOf(FULL_SCREEN_INTENT) else emptyList()
        override val settingsOnly: Boolean get() = true
    }

    internal companion object {
        /** The kit's key for the notification-listener access in granted sets; no manifest permission has this name. */
        const val NOTIFICATION_LISTENER = "one.tearoom.permissions.access.NOTIFICATION_LISTENER"

        /** The kit's key for the exact-alarm access in granted sets; not the manifest permission, which Android grants through the page. */
        const val EXACT_ALARM = "one.tearoom.permissions.access.EXACT_ALARM"

        /** The kit's key for the full-screen access in granted sets; not the manifest permission, which Android grants through the page. */
        const val FULL_SCREEN_INTENT = "one.tearoom.permissions.access.FULL_SCREEN_INTENT"

        const val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION
        const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
        const val BACKGROUND = Manifest.permission.ACCESS_BACKGROUND_LOCATION
        const val IMAGES = Manifest.permission.READ_MEDIA_IMAGES
        const val VIDEO = Manifest.permission.READ_MEDIA_VIDEO
        const val AUDIO = Manifest.permission.READ_MEDIA_AUDIO
        const val USER_SELECTED = Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        const val SCAN = Manifest.permission.BLUETOOTH_SCAN
        const val CONNECT = Manifest.permission.BLUETOOTH_CONNECT
        const val NEARBY_WIFI = Manifest.permission.NEARBY_WIFI_DEVICES
    }
}

/** How exact the location must be. Fine and coarse are asked together; the user may still choose approximate. */
enum class Precision {
    /** Coarse only, about city level; precise is never asked for. */
    APPROXIMATE,

    /** Precise asked for, approximate accepted: the app works with it and says what precise would improve. */
    PRECISE,

    /** Precise asked for and needed: approximate counts as missing, with the app's text why. */
    PRECISE_REQUIRED,
}
