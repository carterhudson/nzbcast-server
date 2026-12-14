package nzbcast.shared

import kotlinx.serialization.Serializable

/**
 * A Usenet server in the server's settings: the provider, or a block account. A block account's [number] is the one
 * it is saved under (USENET_BLOCK_1_HOST and so on), null until saved; the provider's is always null. A null [port]
 * or [connections] means the default.
 */
@Serializable
data class UsenetAccount(
    val number: Int?,
    val host: String,
    val port: Int?,
    val user: String,
    val password: Secret,
    val connections: Int?,
)
