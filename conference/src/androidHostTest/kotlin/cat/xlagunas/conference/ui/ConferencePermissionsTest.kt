package cat.xlagunas.conference.ui

import android.Manifest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import cat.xlagunas.conference.domain.MediaRequest
import kotlin.test.Test

class ConferencePermissionsTest {
    @Test
    fun givenCameraAndAudio_whenRequiredPermissions_thenCameraAndRecordAudio() {
        val result = requiredPermissions(request(video = true, audio = true))

        assertThat(result).containsExactly(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    }

    @Test
    fun givenCameraOnly_whenRequiredPermissions_thenCamera() {
        val result = requiredPermissions(request(video = true, audio = false))

        assertThat(result).containsExactly(Manifest.permission.CAMERA)
    }

    @Test
    fun givenAudioOnly_whenRequiredPermissions_thenRecordAudio() {
        val result = requiredPermissions(request(video = false, audio = true))

        assertThat(result).containsExactly(Manifest.permission.RECORD_AUDIO)
    }

    @Test
    fun givenNoMedia_whenRequiredPermissions_thenEmpty() {
        val result = requiredPermissions(request(video = false, audio = false))

        assertThat(result).isEmpty()
    }

    private fun request(
        video: Boolean,
        audio: Boolean,
    ) = MediaRequest(audio = audio, video = video)
}
