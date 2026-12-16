package nzbcast.shared

import kotlinx.serialization.Serializable

/**
 * The server's settings as the app edits them. [indexers] holds at least the first one. A blank [audioLanguage] plays
 * each title's original language; a null [subtitleLanguage] is English. Saving them restarts the server.
 */
@Serializable
data class ServerSettings(
    val tmdbReadToken: Secret,
    val omdbApiKey: Secret,
    val indexers: List<IndexerAccount>,
    val usenet: UsenetAccount,
    val blocks: List<UsenetAccount>,
    val audioLanguage: String,
    val subtitleLanguage: String?,
    val subtitlesAlways: Boolean,
)
