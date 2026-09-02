package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.innertube.models.YTItem

data class ArtistItemsContinuationPage(
    val items: List<YTItem>,
    val continuation: String?,
)
