package org.example.clink.data.links

data class LinkGroup(val id: String, val name: String)

val FixedGroups: List<LinkGroup> = listOf(
    LinkGroup("recipes", "Recipes"),
    LinkGroup("dev-reads", "Dev reads"),
    LinkGroup("games", "Games"),
)

fun List<LinkGroup>.byId(id: String): LinkGroup? = firstOrNull { it.id == id }
