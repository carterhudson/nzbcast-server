package nzbcast.api

/**
 * One stream inside a release, as ffprobe numbers it, with the [title] its file gives it, such as "SDH". A [forced]
 * subtitle track shows only signs and the like.
 */
data class MediaTrack(
    val index: Int,
    val codec: String,
    val language: String? = null,
    val forced: Boolean = false,
    val title: String? = null,
)
