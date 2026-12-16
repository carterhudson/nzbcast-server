package nzbcast.server.sources

import nzbcast.server.catalog.TmdbDetail
import nzbcast.server.catalog.TmdbEpisodeGroup

private const val PRODUCTION_GROUP = 6
private const val TV_GROUP = 7

/** S01E08, and S22E1100 where the episode is already absolute. */
private val SEASON_EPISODE = Regex("""(?i)\bS(\d{1,2})E(\d{1,4})\b""")

/** A fansub's " - 1100" or "-1100", ahead of a space, bracket, version or the end ("- 08v2 [1080p]"). */
private val DASH_NUMBER = Regex("""-\s?(\d{2,4})(?:v\d)?(?=[\s\[(]|$)""")

/** Several episodes in one release, which plays as one video: "Batch", "01-12", "01 ~ 12". */
private val EPISODE_RANGE = Regex("""(?i)\bbatch\b|\b\d{2,4}\s?[-~]\s?\d{2,4}\b""")

/** The episode's number counted from the first, across TMDB's regular seasons. */
internal fun TmdbDetail.absoluteEpisode(
    season: Int,
    episode: Int,
): Int = seasons
    .filter { it.seasonNumber in 1 until season }
    .sumOf { it.episodeCount } + episode

/** Whether a release title names this one episode, by season and episode or by its absolute number. */
internal fun namesEpisode(
    title: String,
    season: Int,
    episode: Int,
    absolute: Int,
): Boolean {
    if (EPISODE_RANGE.containsMatchIn(title)) return false

    val seasonal = SEASON_EPISODE.findAll(title).any { match ->
        val [releaseSeason, releaseEpisode] = match.destructured
        val number = releaseEpisode.toInt()
        // An absolute number in any season ("S22E1100"), unless it is also the episode's number in its season: then
        // S02E18 is another season's 18th episode, not this one.
        (number == absolute && absolute != episode) || (releaseSeason.toInt() == season && number == episode)
    }
    return seasonal || DASH_NUMBER.findAll(title).any { it.groupValues[1].toInt() == absolute }
}

/** The ordering releases number seasons by: a TV group, else a production group called seasons. */
internal fun List<TmdbEpisodeGroup>.releaseOrdering(): TmdbEpisodeGroup? = firstOrNull { it.type == TV_GROUP }
    ?: firstOrNull { it.type == PRODUCTION_GROUP && it.name.contains("season", ignoreCase = true) }

/**
 * Where TMDB's [season] and [episode] fall in this ordering, as (season, episode): Tokyo Revengers' S01E25 is S02E01.
 * Null when the ordering leaves the episode out or numbers it the same.
 */
internal fun TmdbEpisodeGroup.releaseNumber(
    season: Int,
    episode: Int,
): Pair<Int, Int>? = groups.firstNotNullOfOrNull { group ->
    val position = group.episodes
        .sortedBy { it.order }
        .indexOfFirst { it.seasonNumber == season && it.episodeNumber == episode }
    (group.order to position + 1).takeIf { position >= 0 }
}?.takeIf { it != (season to episode) }
