package nzbcast.server

import kotlinx.coroutines.launch
import nzbcast.server.logs.LogBuffer
import nzbcast.server.playback.reportBlockUsage
import nzbcast.server.logs.captureOutput
import nzbcast.server.logs.logRoutes
import nzbcast.server.logs.reportFailures
import nzbcast.api.NzbCore
import nzbcast.server.settings.passwordSetupRoutes
import nzbcast.server.settings.restartSoon
import nzbcast.server.settings.settingsRoutes
import nzbcast.server.settings.signInRoutes
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.websocket.WebSockets
import io.ktor.server.routing.*
import io.ktor.server.routing.get
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import nzbcast.server.catalog.CatalogService
import nzbcast.server.catalog.OmdbClient
import nzbcast.server.catalog.TmdbClient
import nzbcast.server.library.FailedReleaseStore
import nzbcast.server.library.UnavailableStore
import nzbcast.server.library.LibraryDatabase
import nzbcast.server.library.MyListStore
import nzbcast.server.library.ProgressStore
import nzbcast.server.playback.MediaProbe
import nzbcast.server.playback.PlaybackService
import nzbcast.server.sources.NewznabClient
import nzbcast.server.sources.SourceService
import io.github.carterhudson.usenet.UsenetClient
import io.github.carterhudson.usenet.ktor.StreamRegistry
import io.github.carterhudson.usenet.ktor.streamRoutes
import org.koin.ktor.ext.getKoin
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json

/** The server's own probes reach its streams on loopback, so the port is fixed here rather than by the frontend. */
const val SERVER_PORT = 8700

/**
 * Runs the server with a frontend, such as Jellyfin's API, and blocks until it stops. The frontend's routes sit
 * beside the server's own (/stream, /settings, /logs, /health) and reach the server through [NzbCore].
 */
fun runNzbcast(frontend: Route.(NzbCore) -> Unit) {
    // Ktor and Exposed write to SLF4J, which has no backend here; failed requests reach the log through
    // StatusPages instead. This hides SLF4J's warning that it drops everything.
    System.setProperty("slf4j.internal.verbosity", "ERROR")
    val settings = Settings.fromEnvironment()
    val logs = LogBuffer(settings.libraryFile.resolveSibling("server.log"))
    captureOutput(logs)
    val access = Access(
        password = settings.password,
        secret = readOrCreateSecret(settings.libraryFile.resolveSibling("secret.key")),
    )
    embeddedServer(
        factory = CIO,
        port = SERVER_PORT,
    ) {
        module(
            dependencies = module {
                includes(
                    appModule(
                        settings = settings,
                        access = access,
                    ),
                )
                single { logs }
            },
            settings = settings,
            access = access,
            frontend = frontend,
        )
    }.start(wait = true)
}

fun appModule(
    settings: Settings,
    access: Access,
) = module {
    single { TmdbClient(TmdbClient.httpClient(settings.tmdbReadToken)) }
    single { LibraryDatabase.open(settings.libraryFile) }
    single { ProgressStore(get()) }
    single { MyListStore(get()) }
    single {
        // Saving settings rewrites server.env and restarts the server; failures from before then get another try.
        FailedReleaseStore(
            database = get(),
            forgetBefore = settings.environmentFile.toFile().lastModified(),
        )
    }
    single {
        UnavailableStore(
            database = get(),
            forgetBefore = settings.environmentFile.toFile().lastModified(),
        )
    }
    single {
        CatalogService(
            tmdb = get(),
            omdb = settings.omdbApiKey?.let { apiKey ->
                OmdbClient(
                    apiKey = apiKey,
                    http = get(),
                )
            },
            progress = get(),
            myList = get(),
            unavailable = get(),
        )
    }
    single {
        HttpClient(io.ktor.client.engine.cio.CIO) {
            expectSuccess = true
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(
                    json = Json { ignoreUnknownKeys = true },
                    contentType = ContentType.Any,
                )
            }
        }
    }
    single {
        SourceService(
            tmdb = get(),
            indexers = settings.indexers.map { indexer ->
                NewznabClient(
                    http = get(),
                    baseUrl = indexer.url,
                    apiKey = indexer.apiKey,
                )
            },
            language = settings.languages.audio,
            failedReleases = get(),
        )
    }
    single {
        UsenetClient(
            server = settings.usenet,
            fallbacks = settings.usenetBlocks,
        )
    }
    single { StreamRegistry() }
    single {
        PlaybackService(
            sources = get(),
            languages = settings.languages,
            usenet = get(),
            streams = get(),
            streamBaseUrl = "http://127.0.0.1:$SERVER_PORT",
            usenetServers = 1 + settings.usenetBlocks.size,
            unavailable = get(),
        )
    }
    single {
        MediaProbe(
            streams = get(),
            streamBaseUrl = "http://127.0.0.1:$SERVER_PORT",
        )
    }
    single<NzbCore> {
        ServerCore(
            catalog = get(),
            progress = get(),
            myList = get(),
            playback = get(),
            streams = get(),
            mediaProbe = get(),
            access = access,
        )
    }
}

fun Application.module(
    dependencies: Module,
    settings: Settings,
    access: Access,
    frontend: Route.(NzbCore) -> Unit = {},
) {
    install(Koin) { modules(dependencies) }
    install(ContentNegotiation) { json() }
    install(WebSockets)
    knownHostsOnly(settings.hostNames)
    reportFailures()
    routing {
        // "unconfigured" while a required setting is missing, for a frontend to point the viewer at the settings page.
        get("/health") { call.respondText(if (settings.missing.isEmpty()) "ok" else "unconfigured") }
        // First run: until a password is set, the settings page asks only for one and the logs wait for it.
        if (!access.isPasswordSet) {
            passwordSetupRoutes(
                environmentFile = settings.environmentFile,
                restart = ::restartSoon,
            )
        }
        if (access.isPasswordSet) signInRoutes(access)
        passwordRequired(access) {
            if (access.isPasswordSet) settingsRoutes(settings)
            getKoin().getOrNull<LogBuffer>()?.let { logRoutes(it) }
        }
        getKoin()
            .getOrNull<UsenetClient>()
            ?.let { client ->
                streamRoutes(registry = getKoin().get(), client = client)
                if (settings.usenetBlocks.isNotEmpty()) {
                    launch {
                        reportBlockUsage(
                            client = client,
                            blocks = settings.usenetBlocks,
                        )
                    }
                }
            }
        // None without the server's services, as in tests.
        getKoin().getOrNull<NzbCore>()?.let { core -> frontend(core) }
        // The settings page is the server's only page of its own, so the bare address opens it.
        get("/") { call.respondRedirect("/settings") }
    }
}
