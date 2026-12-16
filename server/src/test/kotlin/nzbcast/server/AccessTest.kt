package nzbcast.server

import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.Base64
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccessTest {
    private val secret = ByteArray(32) { it.toByte() }
    private val access = access("secret")

    @Test
    fun `the right password signs in and its token is accepted`() {
        val token = assertNotNull(access.signIn("secret"))
        assertTrue(access.isSignedIn(token))
    }

    @Test
    fun `a wrong password or token is refused`() {
        assertNull(access.signIn("guess"))
        assertFalse(access.isSignedIn("guess"))
        assertFalse(access.isSignedIn(null))
    }

    @Test
    fun `a new password signs out tokens from the old one`() {
        val token = access("old").signIn("old")
        assertFalse(access("new").isSignedIn(token))
    }

    @Test
    fun `without a password everyone gets in`() {
        val open = access(null)
        assertNotNull(open.signIn("anything"))
        assertTrue(open.isSignedIn(null))
        assertTrue(open.acceptsBasicLogin(null))
    }

    @Test
    fun `a basic login takes any user name with the password`() {
        assertTrue(access.acceptsBasicLogin(basic("anyone:secret")))
        assertTrue(access.acceptsBasicLogin(basic(":secret")))
        assertFalse(access.acceptsBasicLogin(basic("anyone:guess")))
        assertFalse(access.acceptsBasicLogin(basic("secret")))
        assertFalse(access.acceptsBasicLogin("Bearer secret"))
        assertFalse(access.acceptsBasicLogin(null))
    }

    @Test
    fun `tokens survive a restart`() {
        assertEquals(access("secret").signIn("secret"), access.signIn("secret"))
    }

    @Test
    fun `a token from another install with the same password is refused`() {
        val token = access.signIn("secret")
        val otherInstall = Access(
            password = "secret",
            secret = ByteArray(32) { 7 },
        )
        assertFalse(otherInstall.isSignedIn(token))
    }

    @Test
    fun `the secret is made readable by its owner only and read back after a restart`() {
        val file = createTempDirectory().resolve("data/secret.key")
        val first = readOrCreateSecret(file)
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        assertContentEquals(first, readOrCreateSecret(file))
    }

    private fun access(password: String?) = Access(
        password = password,
        secret = secret,
    )

    private fun basic(credentials: String) = "Basic " + Base64.getEncoder().encodeToString(credentials.toByteArray())
}
