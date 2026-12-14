package nzbcast.server.settings

import nzbcast.shared.IndexerAccount
import nzbcast.shared.Secret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsStoreTest {
    private val saved = mapOf(
        "TMDB_READ_TOKEN" to "token",
        "NEWZNAB_URL" to "https://first/api",
        "NEWZNAB_API_KEY" to "key1",
        "NEWZNAB_2_URL" to "https://second/api",
        "NEWZNAB_2_API_KEY" to "key2",
        "NEWZNAB_3_URL" to "https://third/api",
        "NEWZNAB_3_API_KEY" to "key3",
        "USENET_HOST" to "news.example.com",
        "USENET_PASS" to "secret",
        "USENET_CONNECTIONS" to "30",
        "USENET_BLOCK_1_HOST" to "block.example.com",
        "USENET_BLOCK_1_PASS" to "blockSecret",
        "NZBCAST_LANGUAGE" to "fr",
        "NZBCAST_DATA_DIR" to "/data",
    )

    @Test
    fun `the form never sends a secret and saving it unchanged writes the same values`() {
        val settings = serverSettings(saved)

        assertTrue(settings.usenet.password.isSet)
        assertFalse(settings.omdbApiKey.isSet)
        assertEquals(
            expected = saved to emptySet(),
            actual = environment(
                settings = settings,
                saved = saved,
            ),
        )
    }

    @Test
    fun `keys show how they end and passwords show nothing`() {
        val settings = serverSettings(saved)

        assertEquals(
            expected = listOf("oken", "key1", null),
            actual = listOf(
                settings.tmdbReadToken.ending,
                settings.indexers.first().apiKey.ending,
                settings.usenet.password.ending,
            ),
        )
    }

    @Test
    fun `removing an indexer moves the next one up with its saved key`() {
        val settings = serverSettings(saved).let { settings ->
            settings.copy(indexers = settings.indexers.filterNot { it.number == 2 })
        }

        val [values, removed] = environment(
            settings = settings,
            saved = saved,
        )

        assertEquals(
            expected = "https://third/api" to "key3",
            actual = values["NEWZNAB_2_URL"] to values["NEWZNAB_2_API_KEY"],
        )
        assertEquals(
            expected = setOf("NEWZNAB_3_URL", "NEWZNAB_3_API_KEY"),
            actual = removed,
        )
    }

    @Test
    fun `a new indexer and a new secret are written and a blank value is dropped`() {
        val settings = serverSettings(saved).let { settings ->
            settings.copy(
                tmdbReadToken = Secret(newValue = " newToken "),
                indexers = settings.indexers + IndexerAccount(
                    number = null,
                    url = "https://fourth/api",
                    apiKey = Secret(newValue = "key4"),
                ),
                usenet = settings.usenet.copy(connections = null),
            )
        }

        val [values, removed] = environment(
            settings = settings,
            saved = saved,
        )

        assertEquals(
            expected = listOf("newToken", "https://fourth/api", "key4", null),
            actual = listOf(
                values["TMDB_READ_TOKEN"],
                values["NEWZNAB_4_URL"],
                values["NEWZNAB_4_API_KEY"],
                values["USENET_CONNECTIONS"],
            ),
        )
        assertEquals(
            expected = setOf("USENET_CONNECTIONS"),
            actual = removed,
        )
    }
}
