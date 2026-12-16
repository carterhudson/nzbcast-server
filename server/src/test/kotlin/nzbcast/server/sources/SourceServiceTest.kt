package nzbcast.server.sources

import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import nzbcast.api.Outcome
import nzbcast.shared.PlayTarget
import nzbcast.shared.Source
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SourceServiceTest {
    private val movie = PlayTarget.Movie(1)

    private val movieDetail = """{"id":1,"original_language":"ja","external_ids":{"imdb_id":"tt1"}}"""

    @Test
    fun `a TMDB failure is reported as TMDB`() = runTest {
        val service = fakeSourceService { url -> newznabResults("Movie.2020.1080p").takeIf { url.isIndexer() } }

        assertEquals(
            expected = "TMDB",
            actual = assertIs<Outcome.Unavailable>(service.sources(movie)).service,
        )
    }

    @Test
    fun `a title without an IMDb id has no releases`() = runTest {
        val service = fakeSourceService { url ->
            if (url.isIndexer()) newznabResults("Movie.2020.1080p") else """{"id":1}"""
        }

        assertEquals(
            expected = Outcome.Ok(emptyList<Source>()),
            actual = service.sources(movie),
        )
    }

    @Test
    fun `the original language comes from the search without asking TMDB again`() = runTest {
        var tmdbRequests = 0
        val service = fakeSourceService { url ->
            if (url.isIndexer()) {
                newznabResults("Movie.2020.1080p")
            } else {
                tmdbRequests++
                movieDetail
            }
        }

        service.sources(movie)
        service.sources(movie)

        assertEquals(
            expected = "ja",
            actual = service.originalLanguage(movie),
        )
        assertEquals(
            expected = 1,
            actual = tmdbRequests,
        )
    }

    @Test
    fun `English audio puts dual audio ahead of untagged releases of a Japanese title`() = runTest {
        val service = fakeSourceService(language = Language.ENGLISH) { url ->
            if (url.isIndexer()) newznabResults("Movie.2020.1080p.WEB", "Movie.2020.DUAL.1080p.WEB") else movieDetail
        }

        assertEquals(
            expected = listOf("Movie.2020.DUAL.1080p.WEB", "Movie.2020.1080p.WEB"),
            actual = assertIs<Outcome.Ok<List<Source>>>(service.sources(movie)).value.map { it.releaseName },
        )
    }

    private fun Url.isIndexer() = encodedPath == "/api"
}
