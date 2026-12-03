package one.tearoom.permissions

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * The device behind a [PermissionFlow]: the activity's grants and rationales, the kit's marks in
 * their own preferences file, and Android's settings. [launcher] opens the system dialog; the
 * binding that owns the Activity Result launcher passes it in.
 */
class ActivityPlatform(private val activity: Activity, private val launcher: (List<String>) -> Unit) : PermissionPlatform {
    override val sdk: Int get() = Build.VERSION.SDK_INT

    override fun isGranted(permission: String) = activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    override fun showsRationale(permission: String) = activity.shouldShowRequestPermissionRationale(permission)

    override fun hasAccess(stage: PermissionKind) = SpecialAccess.isOn(activity, stage)

    private val marks get() = activity.getSharedPreferences(MARKS, Context.MODE_PRIVATE)

    override fun isMarkedBlocked(stage: PermissionKind) = key(stage)?.let { marks.getBoolean(it, false) } ?: false

    override fun markBlocked(stage: PermissionKind, blocked: Boolean) {
        val key = key(stage) ?: return
        marks.edit().apply { if (blocked) putBoolean(key, true) else remove(key) }.apply()
    }

    override fun launch(permissions: List<String>) = launcher(permissions)

    override fun openSettings(stage: PermissionKind) = PermissionSettings.open(activity, stage)

    override fun settingsOption(stage: PermissionKind) = PermissionSettings.option(activity, stage)

    override fun text(id: Int): String = activity.getString(id)

    private fun key(stage: PermissionKind) = stage.permissions(sdk).firstOrNull()

    private companion object {
        /** The kit's own file, so an app's preferences never carry a permission flag (skill android-permissions). */
        const val MARKS = "one.tearoom.permissions"
    }
}

/** Android's settings for a permission, and the name of the option to pick there. */
object PermissionSettings {
    /**
     * The page where [stage] is changed: the app's notification settings for notifications (the toggle
     * is right there); the special accesses' own pages (notification access, "Alarms & reminders", full-screen notifications);
     * App info for everything else, since the permission pages themselves are not public. The app's
     * text names the rest of the way.
     */
    fun intent(context: Context, stage: PermissionKind): Intent = when (stage) {
        PermissionKind.Notifications -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        is PermissionKind.NotificationListener -> SpecialAccess.listenerIntent(context, stage)
        PermissionKind.ExactAlarm -> SpecialAccess.exactAlarmIntent(context)
        PermissionKind.FullScreenIntent -> SpecialAccess.fullScreenIntent(context)
        else -> appInfo(context)
    }

    /**
     * Opens [intent]; from an activity on top of it, so back returns to the screen. The activity is
     * found through wrappers (an app's themed or localised Compose context); only without one does
     * the page open in a task of its own. Where the notification listener's own page is missing (a
     * system without it), the list of all notification listeners opens instead; where the
     * "Alarms & reminders" or the full-screen page is missing, App info.
     */
    fun open(context: Context, stage: PermissionKind) {
        if (start(context, intent(context, stage))) return
        when (stage) {
            is PermissionKind.NotificationListener -> start(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            PermissionKind.ExactAlarm, PermissionKind.FullScreenIntent -> start(context, appInfo(context))
            else -> Unit
        }
    }

    private fun appInfo(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    /**
     * The page of one notification channel of the app, with its switch, sound and vibration. Android
     * lets only the user turn a channel off, and some systems hide the list of channels (One UI since
     * 6.1); this link opens the channel's page all the same.
     */
    fun channelIntent(context: Context, channelId: String): Intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)

    /** Opens [channelIntent], on top of the activity like [open]. */
    fun openChannel(context: Context, channelId: String) {
        start(context, channelIntent(context, channelId))
    }

    /** Starts [intent]; false when no activity takes it. */
    private fun start(context: Context, intent: Intent): Boolean {
        val activity = context.activity()
        if (activity == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { (activity ?: context).startActivity(intent) }.isSuccess
    }

    private tailrec fun Context.activity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

    /**
     * The option the settings path names for [stage]: for the background location Android's own name
     * of "Allow all the time" in the language of the settings; for the other kinds the label of the
     * permission's group ("Location", "Notifications"). Empty when Android has none.
     */
    fun option(context: Context, stage: PermissionKind): String = when (stage) {
        is PermissionKind.BackgroundLocation -> backgroundOptionLabel(context)
        // A special app access is never blocked, so no settings path names an option for it.
        is PermissionKind.NotificationListener, PermissionKind.ExactAlarm, PermissionKind.FullScreenIntent -> ""
        else -> groupLabel(context, stage)
    }

    /** [option] for [stage] of [permission], with the app's [PermissionTexts.option] where Android names none. */
    fun option(context: Context, permission: AppPermission, stage: PermissionKind = permission.kind): String =
        option(context, stage).ifEmpty { permission.textsFor(stage).option?.let(context::getString).orEmpty() }

    /**
     * `backgroundPermissionOptionLabel` follows the app's language, the settings page the system's;
     * where the two differ the label is read from the permission controller with the system locales
     * (taken over from Weatherfold, 5 November 2026).
     */
    private fun backgroundOptionLabel(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return ""
        val label = runCatching { context.packageManager.backgroundPermissionOptionLabel.toString() }.getOrDefault("")
        val system = systemLocales(context)
        if (context.resources.configuration.locales == system) return label
        return runCatching {
            val controller = context.packageManager.resolveActivity(Intent(REQUEST_PERMISSIONS), 0)!!.activityInfo.packageName
            val resources = context.createPackageContext(controller, 0)
                .createConfigurationContext(Configuration().apply { setLocales(system) }).resources
            // The controller's resources keep the AOSP package name even in Google's build of it (QA-9).
            val id = listOf(CONTROLLER_RESOURCES, controller)
                .map { resources.getIdentifier("app_permission_button_allow_always", "string", it) }
                .first { it != 0 }
            resources.getString(id)
        }.getOrDefault(label)
    }

    /**
     * The label of the permission group, as Android's settings list it ("Location", "Notifications").
     * `PermissionInfo.group` reports UNDEFINED for platform permissions since Android 10, so the group
     * is named here per kind; the label comes from the framework in the app's language.
     */
    private fun groupLabel(context: Context, stage: PermissionKind): String {
        val sdk = Build.VERSION.SDK_INT
        val group = when (stage) {
            is PermissionKind.Location, is PermissionKind.BackgroundLocation -> "LOCATION"
            PermissionKind.Notifications -> "NOTIFICATIONS"
            PermissionKind.Camera -> "CAMERA"
            PermissionKind.Microphone -> "MICROPHONE"
            PermissionKind.PhysicalActivity -> "ACTIVITY_RECOGNITION"
            is PermissionKind.NearbyDevices -> if (sdk >= 31) "NEARBY_DEVICES" else "LOCATION"
            is PermissionKind.NotificationListener, PermissionKind.ExactAlarm, PermissionKind.FullScreenIntent -> return ""
            is PermissionKind.Media -> when {
                sdk < 33 -> "STORAGE"
                stage.images || stage.video -> "READ_MEDIA_VISUAL"
                else -> "READ_MEDIA_AURAL"
            }
        }
        val pm = context.packageManager
        return runCatching { pm.getPermissionGroupInfo("android.permission-group.$group", 0).loadLabel(pm).toString() }.getOrDefault("")
    }

    private fun systemLocales(context: Context): LocaleList {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return Resources.getSystem().configuration.locales
        return context.getSystemService(LocaleManager::class.java)?.systemLocales ?: Resources.getSystem().configuration.locales
    }

    private const val REQUEST_PERMISSIONS = "android.content.pm.action.REQUEST_PERMISSIONS"
    private const val CONTROLLER_RESOURCES = "com.android.permissioncontroller"
}

/**
 * The flow for an activity, with the Activity Result launcher registered in [registry] (register
 * before the activity starts), [PermissionFlow.refresh] on every resume and [PermissionFlow.paused]
 * on every pause.
 */
internal fun AppPermission.activityFlow(
    activity: ComponentActivity,
    registry: ActivityResultRegistry,
    onResult: (PermissionState) -> Unit,
): PermissionFlow {
    var flow: PermissionFlow? = null
    val launcher = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions(), registry) { answer ->
        flow?.onAnswer(answer)
    }
    val created = PermissionFlow(this, ActivityPlatform(activity) { launcher.launch(it.toTypedArray()) }, onResult = onResult)
    flow = created

    // A rotation keeps the open step and the answers: the saved state is registered now and read after onCreate restored it.
    val saved = activity.savedStateRegistry
    val key = generateSequence(0) { it + 1 }.map { "$SAVED_STATE/$kind/$it" }.first { saved.getSavedStateProvider(it) == null }
    saved.registerSavedStateProvider(key) { created.save().toBundle() }
    activity.lifecycle.addObserver(
        LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> created.restore(SavedFlow.from(saved.consumeRestoredStateForKey(key)))
                Lifecycle.Event.ON_RESUME -> created.refresh()
                Lifecycle.Event.ON_PAUSE -> created.paused()
                else -> Unit
            }
        },
    )
    return created
}

private const val SAVED_STATE = "one.tearoom.permissions"

/** The flow for an activity with another result registry, for tests. */
fun AppPermission.request(activity: ComponentActivity, registry: ActivityResultRegistry, onResult: (PermissionState) -> Unit = {}): PermissionFlow =
    activityFlow(activity, registry, onResult)
