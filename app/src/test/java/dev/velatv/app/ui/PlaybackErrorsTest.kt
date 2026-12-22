package dev.velatv.app.ui

import androidx.media3.common.PlaybackException
import dev.velatv.app.data.VideoScaleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PlaybackErrorsTest {

    @Test
    fun `http status error mentions the status code`() {
        assertEquals(
            "The stream server returned HTTP 404.",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, httpStatus = 404),
        )
        assertEquals(
            "The stream server returned HTTP 403.",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, httpStatus = 403),
        )
    }

    @Test
    fun `network errors are explained`() {
        assertEquals(
            "Could not connect to the stream server.",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED),
        )
        assertEquals(
            "The stream server took too long to respond.",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT),
        )
    }

    @Test
    fun `decoder and parsing errors are explained`() {
        assertEquals(
            "This device could not decode the stream.",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED),
        )
        assertEquals(
            "This stream format is not supported.",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED),
        )
    }

    @Test
    fun `unknown errors fall back to the code name`() {
        assertEquals(
            "This stream could not be played (ERROR_CODE_UNSPECIFIED).",
            PlaybackErrors.message(PlaybackException.ERROR_CODE_UNSPECIFIED, codeName = "ERROR_CODE_UNSPECIFIED"),
        )
    }

    @Test
    fun `scale mode cycles through fit zoom stretch`() {
        assertEquals(VideoScaleMode.ZOOM, VideoScaleMode.FIT.next())
        assertEquals(VideoScaleMode.STRETCH, VideoScaleMode.ZOOM.next())
        assertEquals(VideoScaleMode.FIT, VideoScaleMode.STRETCH.next())
        assertNotEquals(VideoScaleMode.FIT, VideoScaleMode.FIT.next())
    }
}
