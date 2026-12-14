package nzbcast.server

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Who may use the server: anyone when [password] is null, as before passwords existed; otherwise whoever knows it.
 * A signed-in app gets a token derived from the password, so nothing is stored: a restart keeps apps signed in, and a
 * new password signs them all out.
 */
class Access(private val password: String?) {
    /** A token for an app that gave the right password; null when it is wrong. Any password works when none is set. */
    fun signIn(password: String): String? = when {
        this.password == null -> tokenFor("")
        password.matches(this.password) -> tokenFor(this.password)
        else -> null
    }

    /** True when no password is set, or [token] came from [signIn] with the current password. */
    fun isSignedIn(token: String?): Boolean = password == null || token?.matches(tokenFor(password)) == true

    /** True when no password is set, or an `Authorization: Basic ...` header [header] carries it; any user name. */
    fun acceptsBasicLogin(header: String?): Boolean {
        if (password == null) return true
        val encoded = header?.removePrefix("Basic ")?.takeIf { it != header } ?: return false
        val credentials = runCatching { Base64.getDecoder().decode(encoded.trim()).decodeToString() }.getOrNull()
        return credentials?.substringAfter(':', missingDelimiterValue = "")?.matches(password) == true
    }

    private fun tokenFor(password: String): String {
        val mac = Mac.getInstance(TOKEN_ALGORITHM)
        mac.init(SecretKeySpec("nzbcast-token:$password".toByteArray(), TOKEN_ALGORITHM))
        return mac.doFinal("nzbcast".toByteArray()).toHexString()
    }

    /** Compared in constant time, so the time a wrong guess takes says nothing about how close it was. */
    private fun String.matches(other: String): Boolean =
        MessageDigest.isEqual(toByteArray(), other.toByteArray())

    private companion object {
        const val TOKEN_ALGORITHM = "HmacSHA256"
    }
}
