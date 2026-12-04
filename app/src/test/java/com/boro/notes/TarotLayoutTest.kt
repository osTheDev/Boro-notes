package com.boro.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.ui.InMemoryTarotStore
import com.boro.notes.ui.TAG_TAROT_DECK
import com.boro.notes.ui.TAG_TAROT_DETAIL
import com.boro.notes.ui.TAG_TAROT_GRID
import com.boro.notes.ui.TAG_TAROT_LAY
import com.boro.notes.ui.TAG_TAROT_MAT
import com.boro.notes.ui.TAG_TAROT_MODE_CARDS
import com.boro.notes.ui.TarotScreen
import com.boro.notes.ui.TarotViewModel
import com.boro.notes.tarot.TarotJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tarot on the cover screen: opens on the deck; a card's facts can be laid on the mat. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class CoverTarotLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun browsesTheDeckThenLaysACardOnTheMat() {
        val store = InMemoryTarotStore()
        val vm = TarotViewModel(store)
        rule.setContent { TarotScreen(vm, wide = false) }

        rule.onNodeWithTag(TAG_TAROT_GRID).assertIsDisplayed()
        rule.onNodeWithTag("tarotFilter-1").performClick() // Major Arcana
        rule.onNodeWithTag(TAG_TAROT_GRID).performScrollToNode(hasTestTag("tarotCard-17"))
        rule.onNodeWithTag("tarotCard-17").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_TAROT_DETAIL).assertIsDisplayed()

        rule.onNodeWithTag(TAG_TAROT_LAY).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_TAROT_MAT).assertIsDisplayed()
        assertEquals(17, vm.mat.value.placed.single().card)
        assertTrue(vm.mat.value.placed.single().faceUp)
        rule.onNodeWithTag("matCard-17").assertIsDisplayed()
        // Saved as it changes.
        assertEquals(vm.mat.value, TarotJson.decode(store.saved))

        rule.onNodeWithTag(TAG_TAROT_MODE_CARDS).performClick()
        rule.onNodeWithTag(TAG_TAROT_GRID).assertIsDisplayed()
    }
}

/** Tarot on the inner screen: opens on the mat; tapping the deck deals, tapping a card turns it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w840dp-h900dp")
class InnerTarotLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun dealsAndTurnsCards() {
        val vm = TarotViewModel(InMemoryTarotStore())
        rule.setContent { TarotScreen(vm, wide = true) }

        rule.onNodeWithTag(TAG_TAROT_MAT).assertIsDisplayed()
        rule.onNodeWithTag(TAG_TAROT_DECK).performClick()
        rule.waitForIdle()
        val a = vm.mat.value.placed.size
        rule.onNodeWithTag(TAG_TAROT_DECK).performTouchInput { down(center); advanceEventTime(80); up() }
        rule.waitForIdle()
        val b = vm.mat.value.placed.size
        rule.onNodeWithTag(TAG_TAROT_DECK).performTouchInput { down(Offset(10f, 10f)); advanceEventTime(80); up() }
        rule.waitForIdle()
        val c = vm.mat.value.placed.size
        rule.onNodeWithTag("tarotCardsTool").performClick()
        rule.waitForIdle()
        val popup = runCatching { rule.onNodeWithTag("tarotCardsTool-popup").assertExists() }.isSuccess
        val probe = "click=$a slowTap=$b cornerTap=$c toolPopupByTouch=$popup"
        rule.waitForIdle()
        while (vm.mat.value.placed.size < 2) {
            rule.onNodeWithTag(TAG_TAROT_DECK).performSemanticsAction(SemanticsActions.OnClick)
            rule.waitForIdle()
        }
        val placed = vm.mat.value.placed.take(2)
        assertEquals(probe, 1, a)
        // The second card went beside the first, not on top of it.
        assertTrue(placed[1].x > placed[0].x)
        assertTrue(placed.none { it.faceUp })

        val first = placed[0].card
        rule.onNodeWithTag("matCard-$first").performClick()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        assertTrue(vm.mat.value.find(first)!!.faceUp)
    }
}
