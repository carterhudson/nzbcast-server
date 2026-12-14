package nzbcast.api

/** One stream inside a release, as ffprobe numbers it. */
data class MediaTrack(
    val index: Int,
    val codec: String,
    val language: String? = null,
)
