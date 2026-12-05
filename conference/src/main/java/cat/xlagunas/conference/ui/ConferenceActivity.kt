package cat.xlagunas.conference.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cat.xlagunas.conference.R
import cat.xlagunas.conference.data.ProxyVideoSink
import cat.xlagunas.conference.di.ConferenceComponent
import cat.xlagunas.conference.di.DaggerConferenceComponent
import cat.xlagunas.conference.domain.MediaRequest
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
    private var permissionsSnackbar: Snackbar? = null

    /** The denied-permissions Snackbar on screen ([PermissionsOutcome.ShowRetry] or [PermissionsOutcome.ShowSettings]). */
    private var shownPermissionsOutcome: PermissionsOutcome? = null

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
            // otherwise the denied Snackbar comes back.
            if (pendingRequest != null && requestedPermissions.isNotEmpty()) {
                launchPermissionsRequest()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        parseRoomFromUriOrFinish(intent.data, this::injectComponent)
        super.onCreate(savedInstanceState)
        permissionsRequestInFlight =
            savedInstanceState?.getBoolean(KEY_PERMISSIONS_REQUEST_IN_FLIGHT) ?: false
        // The request was handled before a recreation: a permissions result may still be on its way.
        savedInstanceState?.restorePendingRequest()?.let { request ->
            pendingRequest = request
            requestedPermissions = requiredPermissions(request)
            mediaRequested.value = true
        }
        setContentView(R.layout.activity_conference)
        // A Snackbar is a view and is lost on recreation: show it again, without asking again.
        savedInstanceState?.getString(KEY_PERMISSIONS_SNACKBAR)?.let { saved ->
            when (saved) {
                SNACKBAR_RETRY -> showPermissionsSnackbar(PermissionsOutcome.ShowRetry)
                SNACKBAR_SETTINGS -> showPermissionsSnackbar(PermissionsOutcome.ShowSettings)
            }
        }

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
        when (shownPermissionsOutcome) {
            PermissionsOutcome.ShowRetry -> outState.putString(KEY_PERMISSIONS_SNACKBAR, SNACKBAR_RETRY)
            PermissionsOutcome.ShowSettings -> outState.putString(KEY_PERMISSIONS_SNACKBAR, SNACKBAR_SETTINGS)
            else -> Unit
        }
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

    private fun injectComponent(roomId: String) {
        component =
            DaggerConferenceComponent.builder()
                .parent(VivApplication.appComponent(this@ConferenceActivity))
                .roomId(roomId)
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

    private fun parseRoomFromUriOrFinish(
        data: Uri?,
        block: (String) -> Unit,
    ) {
        val roomId = data?.getQueryParameter("roomId")

        if (roomId != null) {
            block(roomId)
        } else {
            log.w("Room can't be parsed from uri, closing activity")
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
            launchPermissionsRequest()
        }
    }

    private fun launchPermissionsRequest() {
        // The Snackbar action dismissed it, if it was on screen.
        shownPermissionsOutcome = null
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

        when (outcome) {
            PermissionsOutcome.Start -> {
                permissionsSnackbar?.dismiss()
                shownPermissionsOutcome = null
                pendingRequest?.let(conference::onStart)
            }
            // A real result that follows an empty (cancelled) one replaces this Snackbar.
            PermissionsOutcome.ShowRetry, PermissionsOutcome.ShowSettings -> showPermissionsSnackbar(outcome)
            PermissionsOutcome.Ignore -> Unit
        }
    }

    private fun showPermissionsSnackbar(outcome: PermissionsOutcome) {
        when (outcome) {
            PermissionsOutcome.ShowRetry ->
                showPermissionsSnackbar(
                    R.string.conference_permissions_rationale,
                    R.string.conference_permissions_retry,
                ) { launchPermissionsRequest() }
            PermissionsOutcome.ShowSettings ->
                showPermissionsSnackbar(
                    R.string.conference_permissions_denied_permanently,
                    R.string.conference_permissions_settings,
                ) { openAppSettings() }
            PermissionsOutcome.Start, PermissionsOutcome.Ignore -> return
        }
        shownPermissionsOutcome = outcome
    }

    private fun showPermissionsSnackbar(
        @StringRes message: Int,
        @StringRes action: Int,
        onAction: () -> Unit,
    ) {
        permissionsSnackbar?.dismiss()
        permissionsSnackbar =
            Snackbar.make(
                findViewById<FrameLayout>(android.R.id.content),
                message,
                Snackbar.LENGTH_INDEFINITE,
            ).setAction(action) { onAction() }.also { it.show() }
    }

    private fun openAppSettings() {
        shownPermissionsOutcome = null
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
        const val KEY_PERMISSIONS_SNACKBAR = "permissions_snackbar"
        const val SNACKBAR_RETRY = "retry"
        const val SNACKBAR_SETTINGS = "settings"
        const val MEDIA_SELECTOR_TAG = "MediaSelector"
    }
}
