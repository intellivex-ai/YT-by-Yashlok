package com.yashlok.ytbyyashlok.innertube.models.body

import com.yashlok.ytbyyashlok.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class CreateCommentBody(
    val context: Context,
    val createCommentParams: String,
    val commentText: String,
)
