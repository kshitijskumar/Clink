package org.example.clink.feature.link

import kotlinx.serialization.Serializable

@Serializable
data class LinkDetailRoute(val url: String, val focusNote: Boolean = false)
