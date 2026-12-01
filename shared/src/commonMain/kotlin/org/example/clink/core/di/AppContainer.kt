package org.example.clink.core.di

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.example.clink.core.url.LinkActions
import org.example.clink.data.db.ClinkDatabase
import org.example.clink.data.links.FixedGroups
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.SqlDelightSavedLinkStore
import kotlin.time.Clock

class AppDispatchers(
    val default: CoroutineDispatcher = Dispatchers.Default,
    val io: CoroutineDispatcher = Dispatchers.IO,
)

class AppContainer(
    driver: SqlDriver,
    val linkActions: LinkActions,
    val dispatchers: AppDispatchers = AppDispatchers(),
    val clock: Clock = Clock.System,
) {
    val groups: List<LinkGroup> = FixedGroups
    val savedLinkStore: SavedLinkStore =
        SqlDelightSavedLinkStore(ClinkDatabase(driver), clock, dispatchers.io)
}
