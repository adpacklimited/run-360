package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.SessionBlock
import com.example.data.SessionTemplate
import com.example.domain.SessionBuilder
import com.example.domain.SessionDraftReducer
import com.example.domain.SessionDraftState
import com.example.ui.MainSetBuilderScreen
import com.example.ui.theme.CoachDonTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainSetBuilderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun preset(category: String, label: String): SessionBuilder.BlockPreset =
        SessionBuilder.BLOCK_PRESETS.first { it.category == category && it.label == label }

    @Test
    fun `tapping same distance twice keeps one block with more reps`() {
        val p400 = preset(SessionBlock.CATEGORY_SHORT, "400 m")
        var state = SessionDraftState(initialized = true)

        state = SessionDraftReducer.tapPreset(state, p400)
        assertEquals(1, state.blocks.size)
        assertEquals(2L, state.blocks.first().reps) // default reps for 400 m

        state = SessionDraftReducer.tapPreset(state, p400)
        assertEquals(1, state.blocks.size)
        assertEquals(3L, state.blocks.first().reps)

        state = SessionDraftReducer.tapPreset(state, p400)
        assertEquals(1, state.blocks.size)
        assertEquals(4L, state.blocks.first().reps)
    }

    @Test
    fun `decrementing from 1 removes block and sets undo`() {
        val p600 = preset(SessionBlock.CATEGORY_SHORT, "600 m") // default reps = 1
        var state = SessionDraftState(initialized = true)

        state = SessionDraftReducer.tapPreset(state, p600)
        assertEquals(1, state.blocks.size)
        assertEquals(1L, state.blocks.first().reps)

        state = SessionDraftReducer.decrementPreset(state, p600)
        assertTrue(state.blocks.isEmpty())
        assertNotNull(state.pendingUndo)

        state = SessionDraftReducer.undoLastBlockChange(state)
        assertEquals(1, state.blocks.size)
        assertEquals("600 m", state.blocks.first().label)
        assertNull(state.pendingUndo)
    }

    @Test
    fun `clear all removes every block and undo restores exact list and overrides`() {
        val p120 = preset(SessionBlock.CATEGORY_SPRINTS, "120 m")
        val p400 = preset(SessionBlock.CATEGORY_SHORT, "400 m")
        var state = SessionDraftState(initialized = true, defaultRecovery = "Full")

        state = SessionDraftReducer.tapPreset(state, p120)
        state = SessionDraftReducer.tapPreset(state, p400)
        val firstId = state.blocks[0].id
        state = SessionDraftReducer.updateBlock(
            state,
            state.blocks[0].copy(recovery = "90 s"),
            overrideRecovery = true,
        )
        assertEquals(2, state.blocks.size)
        assertTrue(firstId in state.overriddenRecoveryBlockIds)

        state = SessionDraftReducer.clearAllBlocks(state)
        assertTrue(state.blocks.isEmpty())
        assertTrue(state.overriddenRecoveryBlockIds.isEmpty())
        assertNotNull(state.pendingUndo)

        state = SessionDraftReducer.undoLastBlockChange(state)
        assertEquals(2, state.blocks.size)
        assertEquals("120 m", state.blocks[0].label)
        assertEquals("90 s", state.blocks[0].recovery)
        assertEquals("400 m", state.blocks[1].label)
        assertTrue(firstId in state.overriddenRecoveryBlockIds)
    }

    @Test
    fun `default recovery updates non-overridden blocks and leaves overrides alone`() {
        val p120 = preset(SessionBlock.CATEGORY_SPRINTS, "120 m")
        val p100 = preset(SessionBlock.CATEGORY_SPRINTS, "100 m")
        var state = SessionDraftState(initialized = true, defaultRecovery = "Full")

        state = SessionDraftReducer.tapPreset(state, p120)
        state = SessionDraftReducer.tapPreset(state, p100)
        state = SessionDraftReducer.updateBlock(
            state,
            state.blocks[0].copy(recovery = "2 min"),
            overrideRecovery = true,
        )

        state = SessionDraftReducer.setDefaultRecovery(state, "60 s")
        assertEquals("60 s", state.defaultRecovery)
        assertEquals("2 min", state.blocks[0].recovery)
        assertEquals("60 s", state.blocks[1].recovery)
    }

    @Test
    fun `derive session label returns specific type or Mixed`() {
        val p120 = preset(SessionBlock.CATEGORY_SPRINTS, "120 m")
        val p400 = preset(SessionBlock.CATEGORY_SHORT, "400 m")
        val p2km = preset(SessionBlock.CATEGORY_LONG, "2 km")
        val pBike = preset(SessionBlock.CATEGORY_BIKE, "Laps")

        var state = SessionDraftState(initialized = true)
        state = SessionDraftReducer.tapPreset(state, p120)
        assertEquals(SessionTemplate.TYPE_SPRINTS, state.effectiveSessionLabel)

        state = SessionDraftReducer.tapPreset(state, p400)
        assertEquals(SessionDraftReducer.LABEL_MIXED, state.effectiveSessionLabel)

        val longOnly = SessionDraftReducer.tapPreset(SessionDraftState(), p2km)
        assertEquals(SessionTemplate.TYPE_LONG_DISTANCE, longOnly.effectiveSessionLabel)

        val bikeOnly = SessionDraftReducer.tapPreset(SessionDraftState(), pBike)
        assertEquals(SessionTemplate.TYPE_BIKE, bikeOnly.effectiveSessionLabel)
    }

    @Test
    fun `duplicate as separate creates second block and tapping preset does not add a third`() {
        val p400 = preset(SessionBlock.CATEGORY_SHORT, "400 m")
        var state = SessionDraftState(initialized = true)

        state = SessionDraftReducer.tapPreset(state, p400)
        state = SessionDraftReducer.duplicateBlockAsSeparate(state, 0)
        assertEquals(2, state.blocks.size)

        // When 2+ blocks match, tapPreset leaves count unchanged (UI opens sheet instead)
        state = SessionDraftReducer.tapPreset(state, p400)
        assertEquals(2, state.blocks.size)
    }

    @Test
    fun `toggle routine turns item on and tapping again removes it`() {
        var items = SessionDraftReducer.toggleRoutine(emptyList(), "Mobility drills", "min")
        assertEquals(1, items.size)
        assertEquals("Mobility drills", items.first().name)

        items = SessionDraftReducer.toggleRoutine(items, "Mobility drills", "min")
        assertTrue(items.isEmpty())
    }

    @Test
    fun `ui tapping 400 m twice gives one block with more reps, clear all and undo work`() {
        composeTestRule.setContent {
            var draft by remember { mutableStateOf(SessionDraftState(initialized = true)) }
            CoachDonTheme {
                MainSetBuilderScreen(
                    draft = draft,
                    onUpdateDraft = { reducer -> draft = reducer(draft) },
                    onDone = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Short tab
        composeTestRule.onNodeWithTag("builder_tab_short").performClick()
        composeTestRule.waitForIdle()

        // Tap 400 m once -> 1 block with default 2 reps
        composeTestRule.onNodeWithTag("preset_tile_short_400_m").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("your_session_row_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("your_session_row_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("builder_summary_stats").assertTextContains("1 block", substring = true)
        composeTestRule.onNodeWithText("2 × 400 m, Full rest").assertIsDisplayed()

        // Tap 400 m a second time (center label of the stepper button) -> STILL 1 block, now 3 reps
        composeTestRule.onNodeWithText("400 m").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("your_session_row_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("your_session_row_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("builder_summary_stats").assertTextContains("1 block", substring = true)
        composeTestRule.onNodeWithText("3 × 400 m, Full rest").assertIsDisplayed()

        // Tap + as well -> STILL 1 block, now 4 reps
        composeTestRule.onNodeWithTag("preset_plus_short_400_m").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("your_session_row_1").assertDoesNotExist()
        composeTestRule.onNodeWithText("4 × 400 m, Full rest").assertIsDisplayed()

        // Tap Clear all -> 0 blocks
        composeTestRule.onNodeWithTag("builder_clear_all_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("builder_summary_stats").assertTextContains("0 blocks", substring = true)
        composeTestRule.onNodeWithTag("your_session_row_0").assertDoesNotExist()

        // Wait for Undo snackbar and tap Undo -> restores the 1 block with 4 reps
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("builder_summary_stats").assertTextContains("1 block", substring = true)
        composeTestRule.onNodeWithTag("your_session_row_0").assertIsDisplayed()
        composeTestRule.onNodeWithText("4 × 400 m, Full rest").assertIsDisplayed()
    }
}
