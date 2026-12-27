package org.example.clink.core.di

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.example.clink.core.auth.IdentityVerifier
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.url.AutoLockLinkActions
import org.example.clink.core.url.LinkActions
import org.example.clink.data.db.ClinkDatabase
import org.example.clink.data.links.AutoLock
import org.example.clink.data.links.DeletedGroupHolder
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.SqlDelightGroupStore
import org.example.clink.data.links.SqlDelightSavedLinkStore
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.TimeSource

class AppDispatchers(
    val default: CoroutineDispatcher = Dispatchers.Default,
    val io: CoroutineDispatcher = Dispatchers.IO,
)

class AppContainer(
    driver: SqlDriver,
    linkActions: LinkActions,
    val identityVerifier: IdentityVerifier,
    val dispatchers: AppDispatchers = AppDispatchers(),
    val clock: Clock = Clock.System,
    awayTime: TimeSource = TimeSource.Monotonic,
) {
    private val database = ClinkDatabase(driver)
    val savedLinkStore: SavedLinkStore = SqlDelightSavedLinkStore(database, clock, dispatchers.io)
    val groupStore: GroupStore = SqlDelightGroupStore(database, clock, dispatchers.io)
    val privacyLock = PrivacyLock()
    val unlockPrivateGroups = UnlockPrivateGroups(privacyLock, identityVerifier)
    val autoLock = AutoLock(privacyLock, CoroutineScope(SupervisorJob() + Dispatchers.Main), awayTime)
    val linkActions: LinkActions = AutoLockLinkActions(linkActions, autoLock)
    val observeVisibleLibrary = ObserveVisibleLibrary(savedLinkStore, groupStore, privacyLock)
    val random: Random = Random.Default
    val deletedGroups = DeletedGroupHolder(privacyLock)
}
