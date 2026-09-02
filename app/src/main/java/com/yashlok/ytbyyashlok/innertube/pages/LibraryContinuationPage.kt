package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.innertube.models.YTItem

data class LibraryContinuationPage(
    val items: List<YTItem>,
    val continuation: String?,
)
