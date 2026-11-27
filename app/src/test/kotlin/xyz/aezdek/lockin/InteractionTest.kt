package xyz.aezdek.lockin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import xyz.aezdek.lockin.data.StudyRepository
import xyz.aezdek.lockin.data.TimeSource
import xyz.aezdek.lockin.data.store.DocStore
import xyz.aezdek.lockin.designsystem.LockInTheme
import xyz.aezdek.lockin.feature.todo.TodoRoute
import xyz.aezdek.lockin.feature.topics.TopicsRoute
import xyz.aezdek.lockin.model.Concepts
import xyz.aezdek.lockin.model.CS_CHAPTERS
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.sync.StudyDoc

@RunWith(RobolectricTestRunner::class)
class InteractionTest {
    @get:Rule val rule = createComposeRule()

    private val store = object : DocStore {
        val doc = MutableStateFlow(StudyDoc(deviceId = "android-test"))
        override val data: Flow<StudyDoc> = doc
        override suspend fun update(transform: (StudyDoc) -> StudyDoc) = transform(doc.value).also { doc.value = it }
    }
    private var syncRequests = 0
    private val repo = StudyRepository(store, TimeSource(), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)) { syncRequests++ }

    @Test fun addingAndTickingATodoQueuesItForSync() {
        rule.setContent { LockInTheme { TodoRoute(repo) } }
        rule.onNodeWithContentDescription("New to-do").performTextInput("Print Physics paper 21")
        rule.onNodeWithText("Physics").performClick()
        rule.onNodeWithText("Add").performClick()
        rule.waitUntil(3_000) { store.doc.value.outbox.size == 1 }
        rule.onNodeWithText("Print Physics paper 21").assertIsDisplayed()

        rule.onNodeWithContentDescription("Mark done: Print Physics paper 21").performClick()
        rule.waitUntil(3_000) { StudyState(store.doc.value).todos.single().done }
        rule.onNodeWithText("Clear 1 done").assertIsDisplayed()
        assertEquals("Physics", StudyState(store.doc.value).todos.single().subject?.label)
        assertEquals(1, store.doc.value.outbox.size) // one record, two versions: only the latest is sent
        assertTrue(syncRequests >= 2)
    }

    @Test fun csTrackerCyclesConcepts() {
        rule.setContent { LockInTheme { TopicsRoute(repo) } }
        rule.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("cs-2")
        rule.onNodeWithText("Ch 2. Communication").performClick()
        rule.onAllNodesWithContentDescriptionFirst("Concepts: Not started").performClick()
        rule.waitUntil(3_000) { store.doc.value.outbox.isNotEmpty() }
        assertEquals(Concepts.REVISING, StudyState(store.doc.value).concepts(CS_CHAPTERS[1].subtopics[0]))
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionFirst(d: String) =
    onAllNodes(androidx.compose.ui.test.hasContentDescription(d))[0]
