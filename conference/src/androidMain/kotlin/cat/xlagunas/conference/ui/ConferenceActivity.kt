package cat.xlagunas.conference.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.xlagunas.conference.di.ConferenceComponent
import cat.xlagunas.conference.di.HasConferenceDependencies
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.core.call.dismissIncomingCallNotification
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.designsystem.theme.VivTheme
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.flow.MutableStateFlow

private val log = Logger.withTag("ConferenceActivity")

class ConferenceActivity : AppCompatActivity() {
    private lateinit var component: ConferenceComponent

    @Inject
    internal lateinit var viewModelFactory: ConferenceViewModelFactory
    lateinit var conference: ConferenceViewModel

    private var pendingRequest: MediaRequest? = null

    private var requestedPermissions: Array<String> = emptyArray()
    private var permissionsRequestInFlight = false

    /** The permissions screen on top of the call, or null when it is hidden. Saved across recreations. */
    private val screenMode = MutableStateFlow<PermissionsScreenMode?>(null)

    /**
     * True while an external link waits for "Join call?": until then no media starts and no room is
     * joined. Saved across recreations.
     */
    private val joinConfirmationPending = MutableStateFlow(false)

    private val permissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions(), ::onPermissionsResult)
    private val settingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // Back from Settings: request again. Granted permissions return synchronously and start the call;
            // otherwise the result updates the permissions screen.
            if (pendingRequest != null && requestedPermissions.isNotEmpty()) {
                launchPermissionsRequest()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Not on a recreation: it would remove a newer call's notification.
        if (savedInstanceState == null) dismissIncomingCallIfAnswered(intent)
        val decision = entryDecisionOrFinish()
        decision?.target?.let(::injectComponent)
        super.onCreate(savedInstanceState)
        // Finishing: nothing was injected, so there is no call to set up.
        if (decision == null) return
        permissionsRequestInFlight =
            savedInstanceState?.getBoolean(KEY_PERMISSIONS_REQUEST_IN_FLIGHT) ?: false
        // The request was handled before a recreation: a permissions result may still be on its way.
        savedInstanceState?.restorePendingRequest()?.let { request ->
            pendingRequest = request
            requestedPermissions = requiredPermissions(request)
        }
        // The permissions screen survives a recreation in the mode it had, without asking again.
        screenMode.value = permissionsScreenModeFromSaved(savedInstanceState?.getString(KEY_PERMISSIONS_SCREEN))
        joinConfirmationPending.value =
            savedInstanceState?.getBoolean(KEY_JOIN_CONFIRMATION_PENDING) ?: decision.needsConfirmation
        conference =
            ViewModelProvider(this, viewModelFactory).get(ConferenceViewModel::class.java)
        setContentView(
            ComposeView(this).apply {
                setContent {
                    Box {
                        CallScreen(conference, ::finish)
                        // On top of the call in the system theme; while the mode is null nothing is
                        // composed, so touches reach the call.
                        VivTheme {
                            val mode by screenMode.collectAsStateWithLifecycle()
                            mode?.let { PermissionsScreen(it, ::onAllowAccess, ::finish) }
                        }
                        val confirmationPending by joinConfirmationPending.collectAsStateWithLifecycle()
                        if (confirmationPending) JoinCallScreen(onJoin = ::onJoinConfirmed, onCancel = ::finish)
                    }
                }
            },
        )
        // Once: a recreation restores the pending request from the saved state instead. An external link
        // waits for the user to join.
        if (savedInstanceState == null && !decision.needsConfirmation) checkPermissions(CALL_MEDIA)
    }

    /**
     * Single top: a second call while this one runs (a double tap on the call button, another link)
     * is delivered here and dropped, so it never starts a second call.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dismissIncomingCallIfAnswered(intent)
        log.w("Ignoring a new conference intent while a call is on screen")
    }

    /**
     * Tapping a notification action does not dismiss the notification, so answering does: an in-app
     * entry with a room id. The contact call button (an outgoing call, no room id) leaves it, and so
     * does the exported room link: another app can start it.
     */
    private fun dismissIncomingCallIfAnswered(intent: Intent) {
        val inApp = conferenceEntryKind(intent.component?.className) == ConferenceEntryKind.InApp
        if (inApp && intent.data?.getQueryParameter("roomId") != null) {
            dismissIncomingCallNotification(this)
        }
    }

    /** "Join call?" answered Join: from here on, as an in-app entry. */
    private fun onJoinConfirmed() {
        if (!joinConfirmationPending.compareAndSet(expect = true, update = false)) return
        checkPermissions(CALL_MEDIA)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PERMISSIONS_REQUEST_IN_FLIGHT, permissionsRequestInFlight)
        pendingRequest?.let { request ->
            outState.putBoolean(KEY_PENDING_REQUEST_AUDIO, request.audio)
            outState.putBoolean(KEY_PENDING_REQUEST_VIDEO, request.video)
        }
        screenMode.value?.let { outState.putString(KEY_PERMISSIONS_SCREEN, it.savedValue) }
        outState.putBoolean(KEY_JOIN_CONFIRMATION_PENDING, joinConfirmationPending.value)
    }

    private fun Bundle.restorePendingRequest(): MediaRequest? =
        if (containsKey(KEY_PENDING_REQUEST_AUDIO)) {
            MediaRequest(
                audio = getBoolean(KEY_PENDING_REQUEST_AUDIO),
                video = getBoolean(KEY_PENDING_REQUEST_VIDEO),
            )
        } else {
            null
        }

    private fun injectComponent(target: CallTarget) {
        component =
            createGraphFactory<ConferenceComponent.Factory>()
                .create(
                    dependencies = (application as HasConferenceDependencies).conferenceDependencies(),
                    target = target,
                )
        component.inject(this)
    }

    /**
     * What this intent opens (see [conferenceEntryDecision]): the contact extras count only through the
     * in-app entry, an external room link asks first. Returns null, after finishing the activity, when
     * there is nothing to open.
     */
    private fun entryDecisionOrFinish(): ConferenceEntryDecision? {
        val kind = conferenceEntryKind(intent.component?.className)
        val decision =
            conferenceEntryDecision(
                kind = kind,
                roomId = intent.data?.getQueryParameter("roomId"),
                contactId = intent.getLongExtra(ConferenceEntry.EXTRA_CONTACT_ID, -1).takeIf { it >= 0 },
                contactName = intent.getStringExtra(ConferenceEntry.EXTRA_CONTACT_NAME),
                contactUsername = intent.getStringExtra(ConferenceEntry.EXTRA_CONTACT_USERNAME),
                contactImageUrl = intent.getStringExtra(ConferenceEntry.EXTRA_CONTACT_IMAGE),
            )
        if (decision == null) {
            log.w("Nothing to open for this $kind intent, closing activity")
            finish()
        }
        return decision
    }

    private fun checkPermissions(mediaRequest: MediaRequest) {
        pendingRequest = mediaRequest
        requestedPermissions = requiredPermissions(mediaRequest)
        val allGranted =
            requestedPermissions.all {
                ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
            }

        // Already granted: straight to the call. Otherwise explain first; the system request starts
        // from the screen's primary button.
        val mode = initialPermissionsScreenMode(allGranted)
        if (mode == null) {
            conference.onStart(mediaRequest)
        } else if (!permissionsRequestInFlight) {
            screenMode.value = mode
        }
    }

    /** The permissions screen's primary button. */
    private fun onAllowAccess() {
        when (screenMode.value) {
            PermissionsScreenMode.Explain -> launchPermissionsRequest()
            PermissionsScreenMode.Settings -> openAppSettings()
            null -> Unit
        }
    }

    /** The permissions screen stays visible underneath the system dialog. */
    private fun launchPermissionsRequest() {
        permissionsRequestInFlight = true
        permissionsLauncher.launch(requestedPermissions)
    }

    private fun onPermissionsResult(result: Map<String, Boolean>) {
        permissionsRequestInFlight = false
        val outcome =
            permissionsOutcome(
                requested = requestedPermissions,
                result = result,
                // Null when no media was requested yet; the requested media survives recreations in the
                // saved state, so a result that arrives after one still starts the conference.
                hasPendingRequest = pendingRequest != null,
                shouldShowRationale = ::shouldShowRequestPermissionRationale,
            )
        if (outcome != PermissionsOutcome.Start && outcome != PermissionsOutcome.Ignore) {
            log.w("Conference permissions not granted ($outcome): $result")
        }

        // Start hides the screen, ShowRetry explains again, ShowSettings points to Settings and
        // Ignore (an empty, cancelled result) keeps the screen as it is.
        screenMode.value = outcome.nextScreenMode(screenMode.value)
        if (outcome == PermissionsOutcome.Start) {
            pendingRequest?.let(conference::onStart)
        }
    }

    private fun openAppSettings() {
        settingsLauncher.launch(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            ),
        )
    }

    private companion object {
        const val KEY_PERMISSIONS_REQUEST_IN_FLIGHT = "permissions_request_in_flight"
        const val KEY_PENDING_REQUEST_AUDIO = "pending_request_audio"
        const val KEY_PENDING_REQUEST_VIDEO = "pending_request_video"
        const val KEY_PERMISSIONS_SCREEN = "permissions_screen"
        const val KEY_JOIN_CONFIRMATION_PENDING = "join_confirmation_pending"
    }
}
