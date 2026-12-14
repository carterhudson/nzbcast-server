package nzbcast.server.settings

import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nzbcast.server.Settings
import nzbcast.server.isSameOrigin
import nzbcast.server.sources.Language
import nzbcast.server.sources.NewznabClient
import nzbcast.shared.IndexerStatus
import nzbcast.shared.LanguageChoice
import nzbcast.shared.ServerSettings
import nzbcast.shared.ServerSettingsForm
import org.koin.ktor.ext.inject
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.seconds

private val INDEXER_CHECK_TIMEOUT = 10.seconds

/**
 * The app's server settings form: GET gives the saved settings, with each indexer checked; PUT saves new ones to
 * server.env and restarts, as the settings page does.
 */
fun Route.serverSettingsRoutes(settings: Settings) {
    // Resolved on first request, so the server starts (and /health answers) before it is configured.
    val http by inject<HttpClient>()

    get("/settings/values") {
        val values = readEnvironment(settings.environmentFile)
        val form = serverSettings(values)
        val statuses = coroutineScope {
            form.indexers
                .map { indexer ->
                    async {
                        val number = indexer.number ?: return@async null
                        val prefix = indexerPrefix(number)
                        checkIndexer(
                            http = http,
                            url = values["${prefix}_URL"],
                            apiKey = values["${prefix}_API_KEY"],
                        )?.let { number to it }
                    }
                }
                .awaitAll()
                .filterNotNull()
                .toMap()
        }
        call.respond(
            ServerSettingsForm(
                settings = form,
                languages = Language.entries.map {
                    LanguageChoice(
                        code = it.code,
                        label = it.label,
                    )
                },
                indexerStatuses = statuses,
            ),
        )
    }
    put("/settings/values") {
        if (!call.isSameOrigin()) return@put call.respond(HttpStatusCode.Forbidden, "Cross-site request refused")
        val [values, removed] = environment(
            settings = call.receive<ServerSettings>(),
            saved = readEnvironment(settings.environmentFile),
        )
        writeEnvironment(
            file = settings.environmentFile,
            values = values,
            removed = removed,
        )
        call.respond(HttpStatusCode.NoContent)
        restartSoon()
    }
}

/** Whether an indexer answers with its key; null until both are set. */
internal suspend fun checkIndexer(
    http: HttpClient,
    url: String?,
    apiKey: String?,
): IndexerStatus? {
    if (url.isNullOrBlank() || apiKey.isNullOrBlank()) return null
    return withTimeoutOrNull(INDEXER_CHECK_TIMEOUT) {
        NewznabClient(
            http = http,
            baseUrl = url.trim(),
            apiKey = apiKey.trim(),
        ).status()
    } ?: IndexerStatus.Failed("No answer in ${INDEXER_CHECK_TIMEOUT.inWholeSeconds} seconds")
}

/** Exits a moment after the response leaves; systemd (Restart=always) starts the server with the new values. */
internal fun restartSoon() {
    CoroutineScope(Dispatchers.Default).launch {
        delay(1.seconds)
        exitProcess(0)
    }
}
