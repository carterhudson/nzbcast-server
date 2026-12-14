package nzbcast.shared

import kotlinx.serialization.Serializable

/**
 * One Newznab indexer in the server's settings. [number] is the one it is saved under (1 for the first, NEWZNAB_URL,
 * then NEWZNAB_2_URL and so on); null for one added in the app and not yet saved.
 */
@Serializable
data class IndexerAccount(
    val number: Int?,
    val url: String,
    val apiKey: Secret,
)
