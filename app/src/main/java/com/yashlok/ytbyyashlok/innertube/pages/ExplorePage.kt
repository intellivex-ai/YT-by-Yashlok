package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.innertube.models.AlbumItem

data class ExplorePage(
    val newReleaseAlbums: List<AlbumItem>,
    val moodAndGenres: List<MoodAndGenres.Item>,
)
