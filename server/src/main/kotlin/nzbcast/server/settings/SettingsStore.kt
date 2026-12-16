package nzbcast.server.settings

import nzbcast.server.blockNumbers
import nzbcast.server.indexerNumbers
import nzbcast.server.sources.Language
import nzbcast.shared.IndexerAccount
import nzbcast.shared.Secret
import nzbcast.shared.ServerSettings
import nzbcast.shared.UsenetAccount

/** The names this form owns outright; numbered accounts are matched by [NUMBERED_ACCOUNT]. */
private val MANAGED_NAMES = setOf(
    "TMDB_READ_TOKEN",
    "OMDB_API_KEY",
    "NEWZNAB_URL",
    "NEWZNAB_API_KEY",
    "USENET_HOST",
    "USENET_PORT",
    "USENET_USER",
    "USENET_PASS",
    "USENET_CONNECTIONS",
    "NZBCAST_LANGUAGE",
    "NZBCAST_SUBTITLE_LANGUAGE",
    "NZBCAST_SUBTITLES",
)

private val NUMBERED_ACCOUNT = Regex("NEWZNAB_\\d+_(URL|API_KEY)|USENET_BLOCK_\\d+_(HOST|PORT|USER|PASS|CONNECTIONS)")

/** The end of a saved key, shown so the viewer can tell which key it is. Passwords never show one. */
internal fun String.keyEnding(): String = trim().takeLast(4)

/** server.env's [values] as the app's form edits them. Secrets say only whether they are set, and keys how they end. */
internal fun serverSettings(values: Map<String, String>): ServerSettings {
    fun secret(name: String) = Secret(isSet = !values[name].isNullOrBlank())
    fun key(name: String) = secret(name).copy(ending = values[name]?.keyEnding()?.ifEmpty { null })
    fun number(name: String) = values[name]?.trim()?.toIntOrNull()
    fun usenet(
        prefix: String,
        number: Int?,
    ) = UsenetAccount(
        number = number,
        host = values["${prefix}_HOST"].orEmpty(),
        port = number("${prefix}_PORT"),
        user = values["${prefix}_USER"].orEmpty(),
        password = secret("${prefix}_PASS"),
        connections = number("${prefix}_CONNECTIONS"),
    )

    return ServerSettings(
        tmdbReadToken = key("TMDB_READ_TOKEN"),
        omdbApiKey = key("OMDB_API_KEY"),
        indexers = (listOf(1) + indexerNumbers(values)).map { number ->
            val prefix = indexerPrefix(number)
            IndexerAccount(
                number = number,
                url = values["${prefix}_URL"].orEmpty(),
                apiKey = key("${prefix}_API_KEY"),
            )
        },
        usenet = usenet(
            prefix = "USENET",
            number = null,
        ),
        blocks = blockNumbers(values).map { number ->
            usenet(
                prefix = "USENET_BLOCK_$number",
                number = number,
            )
        },
        audioLanguage = Language.audioSetting(values["NZBCAST_LANGUAGE"])?.code.orEmpty(),
        subtitleLanguage = values["NZBCAST_SUBTITLE_LANGUAGE"]?.takeIf { it.isNotBlank() },
        subtitlesAlways = values["NZBCAST_SUBTITLES"]?.trim() == "always",
    )
}

/**
 * The server.env values for [settings], given the [saved] ones, and the names to drop from the file. Values the form
 * does not own are kept. Accounts are numbered afresh in list order, each keeping its saved secret, found by its old
 * number, when it sends no new one. A blank value is left out.
 */
internal fun environment(
    settings: ServerSettings,
    saved: Map<String, String>,
): Pair<Map<String, String>, Set<String>> {
    val values = saved
        .filterKeys { it !in MANAGED_NAMES && !NUMBERED_ACCOUNT.matches(it) }
        .toMutableMap()
    fun put(
        name: String,
        value: String?,
    ) {
        val cleaned = value?.clean()
        if (!cleaned.isNullOrEmpty()) values[name] = cleaned
    }
    fun Secret.value(savedName: String?) = newValue ?: savedName?.let(saved::get)
    fun putUsenet(
        prefix: String,
        savedPrefix: String?,
        account: UsenetAccount,
    ) {
        put("${prefix}_HOST", account.host)
        put("${prefix}_PORT", account.port?.toString())
        put("${prefix}_USER", account.user)
        put("${prefix}_PASS", account.password.value(savedPrefix?.let { "${it}_PASS" }))
        put("${prefix}_CONNECTIONS", account.connections?.toString())
    }

    put("TMDB_READ_TOKEN", settings.tmdbReadToken.value("TMDB_READ_TOKEN"))
    put("OMDB_API_KEY", settings.omdbApiKey.value("OMDB_API_KEY"))
    settings.indexers.forEachIndexed { index, indexer ->
        val prefix = indexerPrefix(index + 1)
        put("${prefix}_URL", indexer.url)
        put("${prefix}_API_KEY", indexer.apiKey.value(indexer.number?.let { "${indexerPrefix(it)}_API_KEY" }))
    }
    putUsenet(
        prefix = "USENET",
        savedPrefix = "USENET",
        account = settings.usenet,
    )
    settings.blocks.forEachIndexed { index, block ->
        putUsenet(
            prefix = "USENET_BLOCK_${index + 1}",
            savedPrefix = block.number?.let { "USENET_BLOCK_$it" },
            account = block,
        )
    }
    put("NZBCAST_LANGUAGE", settings.audioLanguage.takeIf { it.isNotBlank() })
    put("NZBCAST_SUBTITLE_LANGUAGE", settings.subtitleLanguage)
    put("NZBCAST_SUBTITLES", "always".takeIf { settings.subtitlesAlways })

    return values to (saved.keys - values.keys)
}

/** NEWZNAB for the first indexer, NEWZNAB_2 for the second and so on. */
internal fun indexerPrefix(number: Int) = if (number == 1) "NEWZNAB" else "NEWZNAB_$number"
