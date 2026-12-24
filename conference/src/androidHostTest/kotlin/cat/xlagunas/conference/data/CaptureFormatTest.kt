package cat.xlagunas.conference.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class CaptureFormatTest {
    @Test
    fun givenTheExactFormat_whenPicking_thenItIsUsed() {
        val supported = listOf(CaptureSize(640, 480, 30), CaptureSize(1280, 720, 30), CaptureSize(1920, 1080, 30))

        assertThat(closestCaptureFormat(supported, TARGET)).isEqualTo(CaptureSize(1280, 720, 30))
    }

    @Test
    fun givenNo720p_whenPicking_thenTheClosestSizeIsUsed() {
        val supported = listOf(CaptureSize(1920, 1080, 30), CaptureSize(1280, 960, 30), CaptureSize(640, 480, 30))

        assertThat(closestCaptureFormat(supported, TARGET)).isEqualTo(CaptureSize(1280, 960, 30))
    }

    @Test
    fun givenAFasterFormat_whenPicking_thenFpsIsCappedAtThirty() {
        val supported = listOf(CaptureSize(1280, 720, 60))

        assertThat(closestCaptureFormat(supported, TARGET)).isEqualTo(CaptureSize(1280, 720, 30))
    }

    @Test
    fun givenASlowerFormat_whenPicking_thenItsFpsIsKept() {
        val supported = listOf(CaptureSize(1280, 720, 15))

        assertThat(closestCaptureFormat(supported, TARGET)).isEqualTo(CaptureSize(1280, 720, 15))
    }

    @Test
    fun givenNoFormats_whenPicking_thenNull() {
        assertThat(closestCaptureFormat(emptyList(), TARGET)).isNull()
    }

    private companion object {
        val TARGET = CaptureSize(1280, 720, 30)
    }
}
