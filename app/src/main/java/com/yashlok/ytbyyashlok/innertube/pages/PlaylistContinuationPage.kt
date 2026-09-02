package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.innertube.models.SongItem

data class PlaylistContinuationPage(
    val songs: List<SongItem>,
    val continuation: String?,
)
