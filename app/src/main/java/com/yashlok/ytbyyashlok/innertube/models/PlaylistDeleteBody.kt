package com.yashlok.ytbyyashlok.innertube.models.body

import com.yashlok.ytbyyashlok.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class PlaylistDeleteBody(
    val context: Context,
    val playlistId: String,
)
