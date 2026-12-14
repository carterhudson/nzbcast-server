package nzbcast.server

import java.net.URLClassLoader
import java.nio.file.Path
import java.util.ServiceLoader
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import nzbcast.api.NzbWrapper

/**
 * Every wrapper on the server's classpath and in the jar files in [folder]; a missing folder adds none. The jars'
 * loader asks the server's first, so a wrapper found in both places loads once, and its jar needs only its own
 * classes.
 */
fun loadWrappers(folder: Path): List<NzbWrapper> {
    val jars = folder.takeIf { it.isDirectory() }?.listDirectoryEntries("*.jar").orEmpty()
    val loader = URLClassLoader(
        jars.map { it.toUri().toURL() }.toTypedArray(),
        NzbWrapper::class.java.classLoader,
    )
    return ServiceLoader.load(NzbWrapper::class.java, loader).toList()
}
