package nzbcast.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import nzbcast.server.logs.LogBuffer
import java.util.Base64
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class PasswordRequiredTest {
    @Test
    fun `the logs ask for the password once one is set, and health stays open`() = testApplication {
        val settings = Settings.fromEnvironment(mapOf("HOME" to "/nonexistent", "NZBCAST_PASSWORD" to "secret"))
        application {
            module(
                dependencies = org.koin.dsl.module {
                    single { LogBuffer(file = createTempDirectory().resolve("server.log")) }
                },
                settings = settings,
                access = Access(
                    password = settings.password,
                    secret = ByteArray(32),
                ),
            )
        }
        assertEquals(
            expected = HttpStatusCode.Unauthorized,
            actual = client.get("/logs.txt").status,
        )
        assertEquals(
            expected = HttpStatusCode.Unauthorized,
            actual = client.get("/logs.txt") { header(HttpHeaders.Authorization, basic("me:guess")) }.status,
        )
        assertEquals(
            expected = HttpStatusCode.OK,
            actual = client.get("/logs.txt") { header(HttpHeaders.Authorization, basic("me:secret")) }.status,
        )
        assertEquals(
            expected = HttpStatusCode.OK,
            actual = client.get("/health").status,
        )
    }

    private fun basic(credentials: String) = "Basic " + Base64.getEncoder().encodeToString(credentials.toByteArray())
}
