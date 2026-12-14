package nzbcast.shared

import kotlinx.serialization.Serializable

/** A language the server can prefer, by its [code] (for example "en"), with the [label] to show. */
@Serializable
data class LanguageChoice(
    val code: String,
    val label: String,
)
