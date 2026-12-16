package nzbcast.server.sources

import nzbcast.server.catalog.TmdbDetail
import nzbcast.server.catalog.TmdbSeason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimeEpisodesTest {
    private fun names(title: String) = namesEpisode(
        title = title,
        season = 21,
        episode = 208,
        absolute = 1100,
    )

    @Test
    fun `an absolute number that is also the season's episode number names no other season`() {
        fun namesFirstSeasonEighteen(title: String) = namesEpisode(
            title = title,
            season = 1,
            episode = 18,
            absolute = 18,
        )

        assertTrue(namesFirstSeasonEighteen("Tokyo.Revengers.S01E18.1080p.CR.WEB-DL.AAC2.0.H.264.DUAL-BiOMA"))
        assertTrue(namesFirstSeasonEighteen("[NotYears] Tokyo Revengers - 18 (WEB 1080p x264 10-bit AAC-EAC3)"))
        assertFalse(namesFirstSeasonEighteen("Tokyo.Revengers.S02E18.A.Bad.Hunch.1080p.DSNP.WEB-DL.AAC2.0.H.264-OldT"))
        assertFalse(namesFirstSeasonEighteen("[ToonsHub] Tokyo Revengers: Tenjiku-hen - 05 (S02E18) (Japanese 1080p)"))
    }

    @Test
    fun `matches the absolute number in any season or after a dash`() {
        assertTrue(names("One.Piece.S22E1100.1080p.CR.WEB-DL.Dual.Audio.AAC2.0.H.264-OldT"))
        assertTrue(names("One.Piece.S14E1100.720p.WEB.H264-SKYANiME"))
        assertTrue(names("[SubsPlease] One Piece - 1100 (1080p) [ABCD1234]"))
        assertTrue(names("[ASW] One Piece-1100v2 [1080p HEVC]"))
        assertTrue(names("One Piece S21E208 1080p"))
    }

    @Test
    fun `rejects other episodes and batches`() {
        assertFalse(names("[ASW] One Piece-1155 [1080p HEVC][21100A06]"))
        assertFalse(names("One.Piece.S21E1101.1080p"))
        assertFalse(names("One Piece 1100 1080p H.264"))
        assertFalse(names("[Group] One Piece - 1090-1100 [Batch]"))
    }

    @Test
    fun `absolute number counts regular seasons only`() {
        val show = TmdbDetail(
            id = 1,
            seasons = listOf(
                TmdbSeason(seasonNumber = 0, name = "Specials", episodeCount = 30),
                TmdbSeason(seasonNumber = 1, name = "Season 1", episodeCount = 24),
                TmdbSeason(seasonNumber = 2, name = "Season 2", episodeCount = 23),
            ),
        )
        assertEquals(25, show.absoluteEpisode(season = 2, episode = 1))
    }
}
