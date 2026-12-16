package nzbcast.server

import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsTest {
    @Test
    fun `server env is read as written, and the environment wins over it`() {
        val config = createTempDirectory()
        config.resolve("nzbcast").createDirectories().resolve("server.env").writeText(
            "NZBCAST_PASSWORD=\"quoted\\back\"\nUSENET_HOST=file.example.com\n",
        )
        val settings = Settings.fromEnvironment(
            mapOf(
                "HOME" to "/nonexistent",
                "XDG_CONFIG_HOME" to config.toString(),
                "USENET_HOST" to "environment.example.com",
            ),
        )
        assertEquals("\"quoted\\back\"", settings.password)
        assertEquals("environment.example.com", settings.usenet.host)
    }

    @Test
    fun `extra indexers follow the first in number order and ones without a URL are left out`() {
        val settings = Settings.fromEnvironment(
            mapOf(
                "HOME" to "/nonexistent",
                "NEWZNAB_URL" to "https://first/api",
                "NEWZNAB_API_KEY" to "key1",
                "NEWZNAB_3_URL" to "https://third/api",
                "NEWZNAB_3_API_KEY" to "key3",
                "NEWZNAB_2_URL" to " https://second/api ",
                "NEWZNAB_2_API_KEY" to "key2",
                "NEWZNAB_4_URL" to "",
                "NEWZNAB_4_API_KEY" to "key4",
            ),
        )

        assertEquals(
            expected = listOf(
                IndexerSettings(
                    url = "https://first/api",
                    apiKey = "key1",
                ),
                IndexerSettings(
                    url = "https://second/api",
                    apiKey = "key2",
                ),
                IndexerSettings(
                    url = "https://third/api",
                    apiKey = "key3",
                ),
            ),
            actual = settings.indexers,
        )
    }
}
