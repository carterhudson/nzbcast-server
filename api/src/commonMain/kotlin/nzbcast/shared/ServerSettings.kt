package nzbcast.shared

import kotlinx.serialization.Serializable

/**
 * The server's settings as the app edits them. [indexers] holds at least the first one; a null [subtitleLanguage]
 * follows [audioLanguage]. Saving them restarts the server.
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
