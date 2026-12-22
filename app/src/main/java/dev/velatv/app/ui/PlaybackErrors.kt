package dev.velatv.app.ui

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource

/** Turns ExoPlayer playback failures into short, user-readable explanations. */
object PlaybackErrors {

    fun message(errorCode: Int, httpStatus: Int? = null, codeName: String = "UNKNOWN"): String =
        when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
                "Could not connect to the stream server."

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "The stream server took too long to respond."

            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                if (httpStatus != null) {
                    "The stream server returned HTTP $httpStatus."
                } else {
                    "The stream server refused the request."
                }

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "The stream was not found on the server (HTTP 404)."

            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "The stream server denied access. Check the playlist credentials or permissions."

            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
                "This stream uses plain HTTP, which is blocked on this device."

            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ->
                "The link did not return a video stream."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "The stream data is damaged or not a valid video stream."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "This stream format is not supported."

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                "This device could not decode the stream."

            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW ->
                "The live stream fell too far behind. Try again."

            PlaybackException.ERROR_CODE_TIMEOUT ->
                "The stream timed out."

            else -> "This stream could not be played ($codeName)."
        }

    /** Digs the HTTP status code (e.g. 404, 403) out of a playback failure, when there is one. */
    fun httpStatusOf(error: PlaybackException): Int? {
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 8) {
            if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
            cause = cause.cause
            depth++
        }
        return null
    }
}
