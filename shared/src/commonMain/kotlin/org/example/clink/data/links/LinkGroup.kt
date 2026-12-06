package org.example.clink.data.links

enum class GroupColour { Blue, Peach, Mint, Lilac, Rose, Stone }

data class LinkGroup(val id: String, val name: String, val colour: GroupColour)

fun List<LinkGroup>.byId(id: String): LinkGroup? = firstOrNull { it.id == id }
