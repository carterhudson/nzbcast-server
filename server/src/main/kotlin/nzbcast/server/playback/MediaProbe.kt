package nzbcast.server.playback

import io.github.carterhudson.usenet.ktor.StreamRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import nzbcast.api.ProbedMedia
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

/** Longer than ffprobe takes to read a release's header over Usenet, short enough to give up on a dead one. */
private val PROBE_TIMEOUT = 60.seconds

/** Reads what a registered stream holds with ffprobe, once per stream. */
class MediaProbe(
    private val streams: StreamRegistry,
    private val streamBaseUrl: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    /** One probe per stream, shared by every request for it: a seek must not wait for ffprobe again. */
    private val probes = ConcurrentHashMap<String, Deferred<ProbedMedia?>>()

    /** Null for an id the server never handed out, or a release ffprobe finds no video in. */
    suspend fun media(id: String): ProbedMedia? {
        if (streams.get(id) == null) return null
        val url = "$streamBaseUrl/stream/$id"
        val probing = probes.computeIfAbsent(id) { scope.async { probe(url) } }
        val media = probing.await()
        if (media == null) {
            val _ = probes.remove(id, probing) // let a later request try again
        }
        return media
    }

    private suspend fun probe(url: String): ProbedMedia? = withContext(ioDispatcher) {
        val process = ProcessBuilder("ffprobe", "-v", "error", "-show_format", "-show_streams", "-of", "json", url)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        // Killing ffprobe is what ends the blocking read below; interrupting the thread would not.
        val deadline = launch {
            delay(PROBE_TIMEOUT)
            process.destroyForcibly()
        }
        try {
            parseProbedMedia(runInterruptible(ioDispatcher) { process.inputStream.bufferedReader().readText() })
        } finally {
            deadline.cancel()
            process.destroyForcibly()
        }
    }
}
