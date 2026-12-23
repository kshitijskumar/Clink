package org.example.clink.feature.share

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.GroupColour
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import org.example.clink.data.links.observeVisibleLibraryOf

private data class SaveCall(
    val url: String,
    val title: String,
    val domain: String,
    val senderApp: String?,
    val groupId: String?,
    val note: String?,
    val privateAsNew: Boolean = true,
)

private class FakeSavedLinkStore : SavedLinkStore {
    val links = mutableMapOf<String, SavedLink>()
    val saveCalls = mutableListOf<SaveCall>()
    var failOnSave = false
    var failOnFind = false
    var saveGate: CompletableDeferred<Unit>? = null
    var findGate: CompletableDeferred<Unit>? = null

    override fun watchAll(): Flow<List<SavedLink>> = flowOf(emptyList())

    override suspend fun setRead(url: String, read: Boolean) = error("not used")

    override suspend fun move(url: String, groupId: String?) = error("not used")

    override suspend fun delete(url: String) = error("not used")

    override suspend fun findByUrl(url: String): SavedLink? {
        findGate?.await()
        if (failOnFind) throw IllegalStateException("find failed")
        return links[url]
    }

    override suspend fun setNote(url: String, note: String?) = error("not used")

    override suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
        privateAsNew: Boolean,
    ) {
        saveCalls += SaveCall(url, title, domain, senderApp, groupId, note, privateAsNew)
        saveGate?.await()
        if (failOnSave) throw IllegalStateException("save failed")
    }

    fun put(url: String, groupId: String?) {
        links[url] = SavedLink(url, "t", "d", null, groupId, null, Instant.fromEpochSeconds(0), isRead = false)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShareSheetViewModelTest {
    private val store = FakeSavedLinkStore()
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        text: String? = "https://example.com/page",
        subject: String? = null,
        sender: String? = null,
    ) = ShareSheetViewModel(SharedContent(text, subject, sender), store, observeVisibleLibraryOf(store, groupStore, lock))

    private fun TestScope.effectsOf(vm: ShareSheetViewModel): List<ShareSheetEffect> {
        advanceUntilIdle()
        val received = mutableListOf<ShareSheetEffect>()
        val job = launch { vm.effects.collect { received += it } }
        advanceUntilIdle()
        job.cancel()
        return received
    }

    @Test
    fun plainUrlIsFound() = runTest {
        assertEquals(
            LinkPreview("https://example.com/page", "example.com", "example.com", 'E'),
            viewModel().state.value.link,
        )
    }

    @Test
    fun urlInsideTextIsFound() = runTest {
        val link = viewModel(text = "Look at this: https://example.com/a great read").state.value.link
        assertEquals("https://example.com/a", link?.url)
    }

    @Test
    fun noLinkDisablesBothSaves() = runTest {
        listOf("just words", null).forEach { text ->
            val state = viewModel(text = text).state.value
            assertNull(state.link)
            assertFalse(state.canSaveToInbox)
            assertFalse(state.canSaveToGroup)
        }
    }

    @Test
    fun titleComesFromSubject() = runTest {
        assertEquals("My Title", viewModel(subject = "  My Title ").state.value.link?.title)
    }

    @Test
    fun titleFallsBackToDomainWithoutOrWithBlankSubject() = runTest {
        assertEquals("example.com", viewModel(subject = null).state.value.link?.title)
        assertEquals("example.com", viewModel(subject = "   ").state.value.link?.title)
    }

    @Test
    fun domainDropsWwwAndLetterIsUppercased() = runTest {
        val link = viewModel(text = "https://www.example.com/p").state.value.link
        assertEquals("example.com", link?.domain)
        assertEquals('E', link?.letter)
    }

    @Test
    fun senderIsPassedThrough() = runTest {
        assertEquals("Chrome", viewModel(sender = "Chrome").state.value.senderAppName)
        assertNull(viewModel().state.value.senderAppName)
    }

    @Test
    fun newLinkHasNoSelectionOrNudge() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertNull(vm.state.value.selectedGroupId)
        assertNull(vm.state.value.alreadySavedIn)
        assertEquals("", vm.state.value.note)
    }

    @Test
    fun resaveWithoutNoteSendsEmptyNote() = runTest {
        store.put("https://example.com/page", "recipes")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("", vm.state.value.note)

        vm.onIntent(ShareSheetIntent.SaveToGroup)
        advanceUntilIdle()

        assertEquals(1, store.saveCalls.size)
        assertEquals("recipes", store.saveCalls.single().groupId)
        assertEquals("", store.saveCalls.single().note)
    }

    @Test
    fun primaryButtonFollowsSelection() = runTest {
        val vm = viewModel()
        assertFalse(vm.state.value.canSaveToGroup)
        assertEquals("Save to group", vm.state.value.primaryButtonLabel)

        vm.onIntent(ShareSheetIntent.SelectGroup("recipes"))
        advanceUntilIdle()

        assertTrue(vm.state.value.canSaveToGroup)
        assertEquals("Save to Recipes", vm.state.value.primaryButtonLabel)
    }

    @Test
    fun selectingSecondGroupSwitchesSelection() = runTest {
        val vm = viewModel()
        vm.onIntent(ShareSheetIntent.SelectGroup("recipes"))
        vm.onIntent(ShareSheetIntent.SelectGroup("games"))
        advanceUntilIdle()
        assertEquals("games", vm.state.value.selectedGroupId)
    }

    @Test
    fun saveToInboxPassesNoGroupAndNote() = runTest {
        val vm = viewModel(subject = "T", sender = "Chrome")
        vm.onIntent(ShareSheetIntent.NoteChanged("try Sunday"))
        vm.onIntent(ShareSheetIntent.SaveToInbox)
        advanceUntilIdle()

        assertEquals(
            listOf(SaveCall("https://example.com/page", "T", "example.com", "Chrome", null, "try Sunday")),
            store.saveCalls,
        )
        val effects = effectsOf(vm)
        assertEquals(listOf(ShareSheetEffect.Saved("Inbox"), ShareSheetEffect.Close), effects)
        assertEquals("Saved to Inbox", (effects[0] as ShareSheetEffect.Saved).message)
    }

    @Test
    fun saveToGroupPassesGroupAndNote() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onIntent(ShareSheetIntent.SelectGroup("recipes"))
        vm.onIntent(ShareSheetIntent.NoteChanged("n"))
        vm.onIntent(ShareSheetIntent.SaveToGroup)
        advanceUntilIdle()

        assertEquals("recipes", store.saveCalls.single().groupId)
        assertEquals("n", store.saveCalls.single().note)
        val effects = effectsOf(vm)
        assertEquals(listOf(ShareSheetEffect.Saved("Recipes"), ShareSheetEffect.Close), effects)
        assertEquals("Saved to Recipes", (effects[0] as ShareSheetEffect.Saved).message)
    }

    @Test
    fun alreadySavedInGroupShowsNudgeAndPreselects() = runTest {
        store.put("https://example.com/page", "recipes")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Recipes", vm.state.value.alreadySavedIn)
        assertEquals("recipes", vm.state.value.selectedGroupId)
    }

    @Test
    fun alreadySavedInInboxShowsNudgeWithoutSelection() = runTest {
        store.put("https://example.com/page", null)
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Inbox", vm.state.value.alreadySavedIn)
        assertNull(vm.state.value.selectedGroupId)
    }

    @Test
    fun preselectionDoesNotOverrideUserChoice() = runTest {
        store.put("https://example.com/page", "recipes")
        store.findGate = CompletableDeferred()
        val vm = viewModel()
        vm.onIntent(ShareSheetIntent.SelectGroup("games"))
        advanceUntilIdle()
        assertEquals("games", vm.state.value.selectedGroupId)
        assertNull(vm.state.value.alreadySavedIn)

        store.findGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals("games", vm.state.value.selectedGroupId)
        assertEquals("Recipes", vm.state.value.alreadySavedIn)
    }

    @Test
    fun failedLookupIsTreatedAsNewLink() = runTest {
        store.failOnFind = true
        val vm = viewModel()
        advanceUntilIdle()
        assertNull(vm.state.value.alreadySavedIn)
        assertNull(vm.state.value.selectedGroupId)

        vm.onIntent(ShareSheetIntent.SaveToInbox)
        advanceUntilIdle()
        assertEquals(1, store.saveCalls.size)
        val effects = effectsOf(vm)
        assertEquals(listOf(ShareSheetEffect.Saved("Inbox"), ShareSheetEffect.Close), effects)
    }

    @Test
    fun failedSaveShowsErrorAndReenablesButtons() = runTest {
        store.failOnSave = true
        val vm = viewModel()
        vm.onIntent(ShareSheetIntent.SaveToInbox)
        advanceUntilIdle()

        assertTrue(vm.state.value.saveError)
        assertFalse(vm.state.value.isSaving)
        assertTrue(vm.state.value.canSaveToInbox)
        val effects = effectsOf(vm)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun saveInFlightDisablesButtonsAndIgnoresSecondTap() = runTest {
        store.saveGate = CompletableDeferred()
        val vm = viewModel()

        vm.onIntent(ShareSheetIntent.SaveToInbox)
        advanceUntilIdle()
        assertTrue(vm.state.value.isSaving)
        assertFalse(vm.state.value.canSaveToInbox)
        assertFalse(vm.state.value.canSaveToGroup)

        vm.onIntent(ShareSheetIntent.SaveToInbox)
        advanceUntilIdle()
        assertEquals(1, store.saveCalls.size)

        store.saveGate!!.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun dismissClosesWithoutSaving() = runTest {
        val vm = viewModel()
        vm.onIntent(ShareSheetIntent.Dismiss)
        advanceUntilIdle()

        val effects = effectsOf(vm)
        assertEquals(listOf<ShareSheetEffect>(ShareSheetEffect.Close), effects)
        assertTrue(store.saveCalls.isEmpty())
    }

    @Test
    fun saveToGroupWithoutSelectionDoesNothing() = runTest {
        val vm = viewModel()
        vm.onIntent(ShareSheetIntent.SaveToGroup)
        advanceUntilIdle()

        assertTrue(store.saveCalls.isEmpty())
        assertTrue(effectsOf(vm).isEmpty())
    }

    @Test
    fun groupAddedAfterOpeningAppearsInState() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        groupStore.create("Books", GroupColour.Rose)
        advanceUntilIdle()
        assertEquals(true, vm.state.value.groups.any { it.name == "Books" })
    }

    @Test
    fun noGroupsMeansEmptyListAndNoGroupSave() = runTest {
        groupStore.groups.value = emptyList()
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(emptyList<LinkGroup>(), vm.state.value.groups)
        assertFalse(vm.state.value.canSaveToGroup)
    }

    private val pageUrl = "https://example.com/page"

    private suspend fun savedInPrivateRecipes() {
        groupStore.setPrivate("recipes", true)
        store.put(pageUrl, "recipes")
    }

    private fun TestScope.saveToInbox(vm: ShareSheetViewModel): SaveCall {
        vm.onIntent(ShareSheetIntent.SaveToInbox)
        advanceUntilIdle()
        return store.saveCalls.single()
    }

    @Test
    fun privateLinkLooksNewWhileLocked() = runTest {
        savedInPrivateRecipes()
        val vm = viewModel()
        advanceUntilIdle()
        assertNull(vm.state.value.alreadySavedIn)
        assertNull(vm.state.value.selectedGroupId)
        assertEquals(listOf("dev-reads", "games"), vm.state.value.groups.map { it.id })
        assertTrue(saveToInbox(vm).privateAsNew)
    }

    @Test
    fun privateLinkIsRecognisedWhileUnlocked() = runTest {
        savedInPrivateRecipes()
        lock.unlock()
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Recipes", vm.state.value.alreadySavedIn)
        assertEquals("recipes", vm.state.value.selectedGroupId)
        assertFalse(saveToInbox(vm).privateAsNew)
    }

    @Test
    fun lockingWhileOpenDropsTheMessageAndSelectionAndKeepsTheNote() = runTest {
        savedInPrivateRecipes()
        lock.unlock()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onIntent(ShareSheetIntent.NoteChanged("typed"))
        advanceUntilIdle()
        lock.lock()
        advanceUntilIdle()
        assertNull(vm.state.value.alreadySavedIn)
        assertNull(vm.state.value.selectedGroupId)
        assertEquals("typed", vm.state.value.note)
        assertTrue(saveToInbox(vm).privateAsNew)
    }

    @Test
    fun lockingDropsAHandPickedPrivateGroup() = runTest {
        groupStore.setPrivate("games", true)
        lock.unlock()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onIntent(ShareSheetIntent.SelectGroup("games"))
        advanceUntilIdle()
        lock.lock()
        advanceUntilIdle()
        assertNull(vm.state.value.selectedGroupId)
        assertFalse(vm.state.value.canSaveToGroup)
    }

    @Test
    fun lookupFinishingAfterTheLibraryStillHidesAPrivateLink() = runTest {
        savedInPrivateRecipes()
        store.findGate = CompletableDeferred()
        val vm = viewModel()
        advanceUntilIdle()
        store.findGate!!.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.state.value.alreadySavedIn)
        assertNull(vm.state.value.selectedGroupId)
    }

    @Test
    fun lookupFinishingBeforeTheLibraryIsStillShown() = runTest {
        store.put(pageUrl, "recipes")
        val groups = MutableSharedFlow<List<LinkGroup>>(replay = 1)
        val late = object : GroupStore by groupStore {
            override fun watchAll() = groups
        }
        val vm = ShareSheetViewModel(
            SharedContent(pageUrl, null, null), store, observeVisibleLibraryOf(store, late, lock),
        )
        advanceUntilIdle()
        assertNull(vm.state.value.alreadySavedIn)
        groups.emit(groupStore.groups.value)
        advanceUntilIdle()
        assertEquals("Recipes", vm.state.value.alreadySavedIn)
        assertEquals("recipes", vm.state.value.selectedGroupId)
    }

    @Test
    fun failedLookupStillSavesAsNewWhileLocked() = runTest {
        store.failOnFind = true
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(saveToInbox(vm).privateAsNew)
    }
}
