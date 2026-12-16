package nzbcast.server.settings

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.basicAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import nzbcast.server.Access
import nzbcast.server.Settings
import nzbcast.server.module
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsPageTest {
    @Test
    fun `the page says a key or password is set without showing any of it`() = testApplication {
        val config = createTempDirectory()
        config.resolve("nzbcast").createDirectories().resolve("server.env").writeText(
            "NZBCAST_PASSWORD=hunter2\nTMDB_READ_TOKEN=token-wxyz\nUSENET_PASS=pass-qrst\n",
        )
        val settings = Settings.fromEnvironment(
            mapOf(
                "HOME" to "/nonexistent",
                "XDG_CONFIG_HOME" to config.toString(),
                "NZBCAST_PASSWORD" to "hunter2",
            ),
        )
        application {
            module(
                dependencies = org.koin.dsl.module {
                    single { HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }) }
                },
                settings = settings,
                access = Access(
                    password = settings.password,
                    secret = ByteArray(32),
                ),
            )
        }
        val page = client.get("/settings") {
            basicAuth(
                username = "me",
                password = "hunter2",
            )
        }.bodyAsText()
        assertTrue("Set. Leave blank to keep it." in page)
        listOf("hunter2", "wxyz", "qrst").forEach { assertFalse(it in page, it) }
    }
}
