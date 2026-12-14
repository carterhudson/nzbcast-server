package nzbcast.server

import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccessTest {
    private val access = Access("secret")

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
        val token = Access("old").signIn("old")
        assertFalse(Access("new").isSignedIn(token))
    }

    @Test
    fun `without a password everyone gets in`() {
        val open = Access(null)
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
        assertEquals(Access("secret").signIn("secret"), access.signIn("secret"))
    }

    private fun basic(credentials: String) = "Basic " + Base64.getEncoder().encodeToString(credentials.toByteArray())
}
