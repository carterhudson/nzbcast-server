package nzbcast.api

import io.ktor.server.routing.Route

/**
 * A frontend the server hosts, such as Jellyfin's API for Jellyfin apps. The server finds each one with
 * java.util.ServiceLoader (list the class in META-INF/services/nzbcast.api.NzbWrapper), on its classpath or in a jar
 * in the `wrappers` folder beside its library database, and mounts it at startup.
 *
 * A wrapper's jar holds only its own classes: the server provides this api, Ktor (with WebSockets) and
 * kotlinx.serialization. It has already installed JSON content negotiation and WebSockets.
 */
interface NzbWrapper {
    /** Shown in the server's log when it mounts the wrapper. */
    val name: String

    /** Adds the wrapper's routes, under a path of its own, at the server's root. */
    fun Route.install(core: NzbCore)
}
