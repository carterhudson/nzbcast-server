package nzbcast.server.playback

import nzbcast.api.MediaTrack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ProbedMediaTest {
    @Test
    fun `reads tracks and languages from ffprobe output, skipping cover art`() {
        val media = assertNotNull(parseProbedMedia(MKV_HEVC_EAC3))

        assertEquals("matroska,webm", media.container)
        assertEquals(MediaTrack(index = 1, codec = "hevc", language = "eng"), media.video)
        assertEquals(listOf("eac3" to "eng", "ac3" to "jpn"), media.audio.map { it.codec to it.language })
        assertEquals(7265.3, media.durationSeconds)
        assertEquals(listOf(4 to false, 5 to true), media.subtitles.map { it.index to it.forced })
        assertEquals("SDH", media.subtitles.first().title)
    }

    @Test
    fun `refuses output with no video stream`() {
        val audioOnly = """{"format":{"format_name":"mp3"},"streams":[{"index":0,"codec_type":"audio"}]}"""
        assertNull(parseProbedMedia(audioOnly))
        assertNull(parseProbedMedia("not json"))
    }
}

private val MKV_HEVC_EAC3 = """
{
  "streams": [
    {"index": 0, "codec_name": "mjpeg", "codec_type": "video", "disposition": {"attached_pic": 1}},
    {"index": 1, "codec_name": "hevc", "codec_type": "video", "pix_fmt": "yuv420p10le", "tags": {"language": "eng"}},
    {"index": 2, "codec_name": "eac3", "codec_type": "audio", "tags": {"language": "eng"}},
    {"index": 3, "codec_name": "ac3", "codec_type": "audio", "tags": {"language": "jpn"}},
    {"index": 4, "codec_name": "subrip", "codec_type": "subtitle", "tags": {"language": "eng", "title": "SDH"}},
    {"index": 5, "codec_name": "ass", "codec_type": "subtitle", "disposition": {"forced": 1},
     "tags": {"language": "eng"}}
  ],
  "format": {"format_name": "matroska,webm", "duration": "7265.300000"}
}
"""
