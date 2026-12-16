package nzbcast.api

/** What a release holds, read once with ffprobe. */
data class ProbedMedia(
    /** ffprobe's format name, such as "matroska,webm" or "mov,mp4,m4a,3gp,3g2,mj2". */
    val container: String,
    val video: MediaTrack,
    val audio: List<MediaTrack>,
    val durationSeconds: Double,
    val subtitles: List<MediaTrack> = emptyList(),
)
