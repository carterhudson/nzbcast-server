package nzbcast.shared

import kotlinx.serialization.Serializable

/**
 * A key or password in the server's settings. The server never sends one to the app, only whether it [isSet] and,
 * for a key, its last few characters as [ending] so the viewer can tell which key is saved. The app sends [newValue]
 * to change it, and null keeps the saved one.
 */
@Serializable
data class Secret(
    val isSet: Boolean = false,
    val ending: String? = null,
    val newValue: String? = null,
)
