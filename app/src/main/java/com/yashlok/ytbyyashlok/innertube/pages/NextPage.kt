package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.innertube.models.Album
import com.yashlok.ytbyyashlok.innertube.models.Artist
import com.yashlok.ytbyyashlok.innertube.models.BrowseEndpoint
import com.yashlok.ytbyyashlok.innertube.models.PlaylistPanelVideoRenderer
import com.yashlok.ytbyyashlok.innertube.models.SongItem
import com.yashlok.ytbyyashlok.innertube.models.WatchEndpoint
import com.yashlok.ytbyyashlok.innertube.models.oddElements
import com.yashlok.ytbyyashlok.innertube.models.splitBySeparator
import com.yashlok.ytbyyashlok.innertube.utils.parseTime

data class NextResult(
    val title: String? = null,
    val items: List<SongItem>,
    val currentIndex: Int? = null,
    val lyricsEndpoint: BrowseEndpoint? = null,
    val relatedEndpoint: BrowseEndpoint? = null,
    val continuation: String?,
    val endpoint: WatchEndpoint, // current or continuation next endpoint
)

object NextPage {
    fun fromPlaylistPanelVideoRenderer(renderer: PlaylistPanelVideoRenderer): SongItem? {
        val longByLineRuns = renderer.longBylineText?.runs?.splitBySeparator() ?: return null
        return SongItem(
            id = renderer.videoId ?: return null,
            title =
                renderer.title
                    ?.runs
                    ?.firstOrNull()
                    ?.text ?: return null,
            artists =
                longByLineRuns.firstOrNull()?.oddElements()?.map {
                    Artist(
                        name = it.text,
                        id = it.navigationEndpoint?.browseEndpoint?.browseId,
                    )
                } ?: return null,
            album =
                longByLineRuns
                    .getOrNull(1)
                    ?.firstOrNull()
                    ?.takeIf {
                        it.navigationEndpoint?.browseEndpoint != null
                    }?.let {
                        Album(
                            name = it.text,
                            id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
                        )
                    },
            duration =
                renderer.lengthText
                    ?.runs
                    ?.firstOrNull()
                    ?.text
                    ?.parseTime() ?: return null,
            musicVideoType = renderer.navigationEndpoint.musicVideoType,
            thumbnail =
                renderer.thumbnail.thumbnails
                    .lastOrNull()
                    ?.url ?: return null,
            explicit =
                renderer.badges?.find {
                    it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                } != null,
            libraryAddToken =
                PageHelper.extractFeedbackToken(
                    renderer.menu
                        ?.menuRenderer
                        ?.items
                        ?.find {
                            it.toggleMenuServiceItemRenderer
                                ?.defaultIcon
                                ?.iconType
                                ?.startsWith("LIBRARY_") == true
                        }?.toggleMenuServiceItemRenderer,
                    "LIBRARY_ADD",
                ),
            libraryRemoveToken =
                PageHelper.extractFeedbackToken(
                    renderer.menu
                        ?.menuRenderer
                        ?.items
                        ?.find {
                            it.toggleMenuServiceItemRenderer
                                ?.defaultIcon
                                ?.iconType
                                ?.startsWith("LIBRARY_") == true
                        }?.toggleMenuServiceItemRenderer,
                    "LIBRARY_SAVED",
                ),
        )
    }
}
