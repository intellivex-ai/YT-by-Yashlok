package com.yashlok.ytbyyashlok.innertube.models.body

import com.yashlok.ytbyyashlok.innertube.models.Context
import com.yashlok.ytbyyashlok.innertube.models.Continuation
import kotlinx.serialization.Serializable

@Serializable
data class BrowseBody(
    val context: Context,
    val browseId: String?,
    val params: String?,
    val continuation: String?,
    val query: String? = null,
    val canonicalBaseUrl: String? = null,
)
