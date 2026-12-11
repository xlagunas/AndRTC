package cat.xlagunas.conference.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.conference.R
import cat.xlagunas.conference.data.ProxyVideoSink
import cat.xlagunas.conference.di.ConferenceComponent
import cat.xlagunas.conference.di.DaggerConferenceComponent
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.conference.domain.MediaRequest
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.viv.dagger.VivApplication
import co.touchlab.kermit.Logger
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import javax.inject.Inject

private val log = Logger.withTag("ConferenceActivity")

class ConferenceActivity : AppCompatActivity() {
    private lateinit var component: ConferenceComponent
    private lateinit var container: ConstraintLayout
    private lateinit var localSurfaceViewRenderer: SurfaceViewRenderer
    private val remoteRenderers = LinkedHashMap<String, RemoteRenderer>()

    @Inject
    internal lateinit var viewModelFactory: ConferenceViewModelFactory
    lateinit var conference: ConferenceViewModel

    private var pendingRequest: MediaRequest? = null

    /** The user picked the media: only then do the attendees and the local video show. Never goes back to false. */
    private val mediaRequested = MutableStateFlow(false)
    private var requestedPermissions: Array<String> = emptyArray()
    private var permissionsRequestInFlight = false

    /** The permissions screen on top of the call, or null when it is hidden. Saved across recreations. */
    private val screenMode = MutableStateFlow<PermissionsScreenMode?>(null)

    /**
     * The attendees count last shown. Not saved: the Snackbar does not survive a recreation, so a new
     * activity shows a non-zero count again.
     */
    private var shownAttendees = 0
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
        parseTargetOrFinish(this::injectComponent)
        super.onCreate(savedInstanceState)
        permissionsRequestInFlight =
            savedInstanceState?.getBoolean(KEY_PERMISSIONS_REQUEST_IN_FLIGHT) ?: false
        // The request was handled before a recreation: a permissions result may still be on its way.
        savedInstanceState?.restorePendingRequest()?.let { request ->
            pendingRequest = request
            requestedPermissions = requiredPermissions(request)
            mediaRequested.value = true
        }
        // The permissions screen survives a recreation in the mode it had, without asking again.
        screenMode.value = permissionsScreenModeFromSaved(savedInstanceState?.getString(KEY_PERMISSIONS_SCREEN))
        setContentView(R.layout.activity_conference)
        // On top of the call layout; while the mode is null nothing is composed, so touches reach the call.
        addContentView(
            ComposeView(this).apply {
                setContent {
                    VivTheme {
                        val mode by screenMode.collectAsStateWithLifecycle()
                        mode?.let { PermissionsScreen(it, ::onAllowAccess, ::finish) }
                    }
                }
            },
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )

        conference =
            ViewModelProvider(this, viewModelFactory).get(ConferenceViewModel::class.java)
        // Once: a recreation restores the sheet if it is open, and must not ask again after the pick.
        showOnFirstCreation(supportFragmentManager, savedInstanceState, MEDIA_SELECTOR_TAG, ::MediaSelectorFragment)
        initLocalRenderer()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { conference.remoteParticipants.collect(::showParticipants) }
                launch {
                    conference.requestedMedia.collect { state ->
                        if (state is MediaRequestState.Requested) {
                            checkPermissions(state.request)
                            conference.onMediaRequestHandled()
                        }
                    }
                }
                launch {
                    mediaRequested.first { it }
                    conference.conferenceAttendees.collect { attendees ->
                        // Show nothing before the first join, nor an unchanged count on return.
                        if (attendees != shownAttendees) {
                            shownAttendees = attendees
                            showAttendees(attendees)
                        }
                    }
                }
                launch {
                    mediaRequested.first { it }
                    conference.localVideo.collect { localVideo ->
                        if (localVideo is LocalVideoState.Ready) localVideo.sink.setTarget(localSurfaceViewRenderer)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        remoteRenderers.values.forEach { it.release() }
        remoteRenderers.clear()
        if (::localSurfaceViewRenderer.isInitialized) {
            (conference.localVideo.value as? LocalVideoState.Ready)?.sink?.setTarget(null)
            localSurfaceViewRenderer.release()
        }
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PERMISSIONS_REQUEST_IN_FLIGHT, permissionsRequestInFlight)
        pendingRequest?.let { request ->
            outState.putBoolean(KEY_PENDING_REQUEST_AUDIO, request.audio)
            outState.putBoolean(KEY_PENDING_REQUEST_VIDEO, request.video)
        }
        screenMode.value?.let { outState.putString(KEY_PERMISSIONS_SCREEN, it.savedValue) }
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
            DaggerConferenceComponent.builder()
                .parent(VivApplication.appComponent(this@ConferenceActivity))
                .target(target)
                .activity(this@ConferenceActivity)
                .build().apply {
                    inject(this@ConferenceActivity)
                }
    }

    private fun initLocalRenderer() {
        container = findViewById(R.id.conference_container)
        localSurfaceViewRenderer =
            findViewById<SurfaceViewRenderer>(R.id.local_renderer).apply {
                init(conference.getEGLContext(), null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                // Drawn above the remote videos when it is a picture-in-picture.
                setZOrderMediaOverlay(true)
                setEnableHardwareScaler(true)
            }
        applyLayout(emptyList())
    }

    /** Adds a renderer for each new participant, releases the ones that left and lays them all out. */
    private fun showParticipants(participants: List<RemoteParticipant>) {
        val sessionIds = participants.map { it.sessionId }.toSet()
        remoteRenderers.keys.filterNot { it in sessionIds }.forEach { sessionId ->
            remoteRenderers.remove(sessionId)?.let { removed ->
                removed.release()
                container.removeView(removed.view)
            }
        }
        participants.filterNot { it.sessionId in remoteRenderers }.forEach { participant ->
            val view =
                SurfaceViewRenderer(this).apply {
                    id = View.generateViewId()
                    init(conference.getEGLContext(), null)
                    setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                    setEnableHardwareScaler(true)
                }
            // Below the local renderer, which stays the last child.
            container.addView(view, 0)
            participant.videoSink.setTarget(view)
            remoteRenderers[participant.sessionId] = RemoteRenderer(view, participant.videoSink)
        }
        applyLayout(participants.map { remoteRenderers.getValue(it.sessionId).view })
    }

    private fun applyLayout(remoteViews: List<View>) {
        val layout = conferenceLayout(remoteViews.size)
        remoteViews.zip(layout.remotes).forEach { (view, cell) -> place(view, cell) }
        val localCell = layout.local
        if (localCell == null) {
            localSurfaceViewRenderer.visibility = View.GONE
        } else {
            localSurfaceViewRenderer.visibility = View.VISIBLE
            place(localSurfaceViewRenderer, localCell)
        }
    }

    private fun place(
        view: View,
        cell: Cell,
    ) {
        view.layoutParams =
            ConstraintLayout.LayoutParams(0, 0).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                matchConstraintDefaultWidth = ConstraintLayout.LayoutParams.MATCH_CONSTRAINT_PERCENT
                matchConstraintDefaultHeight = ConstraintLayout.LayoutParams.MATCH_CONSTRAINT_PERCENT
                matchConstraintPercentWidth = cell.width
                matchConstraintPercentHeight = cell.height
                // The bias places the view within the space it leaves free in the parent.
                horizontalBias = bias(cell.left, cell.width)
                verticalBias = bias(cell.top, cell.height)
            }
    }

    private fun bias(
        offset: Float,
        size: Float,
    ): Float = if (size >= 1f) 0f else offset / (1f - size)

    private class RemoteRenderer(val view: SurfaceViewRenderer, private val sink: ProxyVideoSink) {
        fun release() {
            sink.setTarget(null)
            view.release()
        }
    }

    /** An incoming call's deep link carries the room; an outgoing call carries the contact in extras. */
    private fun parseTargetOrFinish(block: (CallTarget) -> Unit) {
        val target =
            callTargetFrom(
                roomId = intent.data?.getQueryParameter("roomId"),
                contactId = intent.getLongExtra(ConferenceEntry.EXTRA_CONTACT_ID, -1).takeIf { it >= 0 },
                contactName = intent.getStringExtra(ConferenceEntry.EXTRA_CONTACT_NAME),
                contactUsername = intent.getStringExtra(ConferenceEntry.EXTRA_CONTACT_USERNAME),
            )

        if (target != null) {
            block(target)
        } else {
            log.w("Neither a room nor a contact to call in the intent, closing activity")
            finish()
        }
    }

    private fun showAttendees(attendees: Int) {
        Snackbar.make(
            findViewById<FrameLayout>(android.R.id.content),
            "Joined room with other $attendees attendants",
            Snackbar.LENGTH_INDEFINITE,
        ).show()
    }

    private fun checkPermissions(mediaRequest: MediaRequest) {
        pendingRequest = mediaRequest
        requestedPermissions = requiredPermissions(mediaRequest)
        mediaRequested.value = true

        if (requestedPermissions.isEmpty()) {
            conference.onStart(mediaRequest)
        } else if (!permissionsRequestInFlight) {
            // Explain first; the system request starts from the screen's primary button.
            screenMode.value = PermissionsScreenMode.Explain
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
                // Null when no media was picked yet; the picked media survives recreations in the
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
        const val MEDIA_SELECTOR_TAG = "MediaSelector"
    }
}
