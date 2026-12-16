package nzbcast.server.playback

import io.github.carterhudson.usenet.NntpServer
import io.github.carterhudson.usenet.UsenetClient
import io.github.carterhudson.usenet.ktor.StreamRegistry
import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import nzbcast.server.library.FailedReleaseStore
import nzbcast.server.library.UnavailableStore
import nzbcast.server.sources.Language
import nzbcast.server.sources.LanguagePreferences
import nzbcast.server.sources.fakeSourceService
import nzbcast.server.sources.newznabResults
import nzbcast.server.sources.testDatabase
import nzbcast.shared.PlayFailure
import nzbcast.shared.PlayRequest
import nzbcast.shared.PlayResult
import nzbcast.shared.PlayTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackServiceTest {
    private val database = testDatabase()
    private val failedReleases = FailedReleaseStore(database)

    /** Plays against TMDB and one indexer answered by [answer], and a Usenet server nothing listens on. */
    private fun playback(answer: (Url) -> String?) = PlaybackService(
        sources = fakeSourceService(
            failedReleases = failedReleases,
            answer = answer,
        ),
        languages = LanguagePreferences(
            audio = null,
            subtitles = Language.ENGLISH,
            subtitlesAlways = false,
        ),
        usenet = UsenetClient(
            NntpServer(
                host = "127.0.0.1",
                port = 9,
                tls = false,
                connections = 1,
            ),
        ),
        streams = StreamRegistry(),
        streamBaseUrl = "http://127.0.0.1:8700",
        usenetServers = 1,
        unavailable = UnavailableStore(database),
    )

    private fun movieAnswers(nzb: String): (Url) -> String? = { url ->
        when {
            url.encodedPath == "/3/movie/1" -> """{"id":1,"original_language":"en","external_ids":{"imdb_id":"tt1"}}"""
            url.encodedPath == "/api" -> newznabResults("Movie.2020.1080p.WEB")
            url.encodedPath.startsWith("/get/") -> nzb
            else -> null
        }
    }

    @Test
    fun `an indexer error in place of an NZB leaves the release eligible`() = runTest {
        val result = playback(
            movieAnswers(nzb = """<error code="429" description="Request limit reached"/>"""),
        ).play(PlayRequest(PlayTarget.Movie(1)))

        assertEquals(
            expected = PlayResult.Failed(PlayFailure.Unreachable("Indexer")),
            actual = result,
        )
        assertEquals(
            expected = emptySet(),
            actual = failedReleases.all(),
        )
    }
}
