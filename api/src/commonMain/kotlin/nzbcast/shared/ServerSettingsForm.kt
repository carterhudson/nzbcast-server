package nzbcast.shared

import kotlinx.serialization.Serializable

/**
 * What the app's server settings form starts from: the saved [settings], the [languages] to choose from, and each
 * saved indexer's check by its number.
 */
@Serializable
data class ServerSettingsForm(
    val settings: ServerSettings,
    val languages: List<LanguageChoice>,
    val indexerStatuses: Map<Int, IndexerStatus>,
)
