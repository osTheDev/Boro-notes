package com.boro.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.ui.HomeScreen
import com.boro.notes.ui.HomeStats
import com.boro.notes.ui.PUNCH_COLORS
import com.boro.notes.ui.PUNCH_COLOR_NAMES
import com.boro.notes.ui.TAG_HOME_CUSTOMIZE
import com.boro.notes.ui.theme.HomePattern
import com.boro.notes.ui.theme.LookPrefs
import com.boro.notes.ui.theme.LookSettings
import com.boro.notes.ui.theme.TileCorners
import com.boro.notes.ui.theme.TileStitch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Taps through semantics: the sheet sits in its own window, where Robolectric touch offsets can miss. */
private fun SemanticsNodeInteraction.tap() = performScrollTo().performSemanticsAction(SemanticsActions.OnClick)

/** Home tile customisation on the cover screen: deep dyes, texture, edge stitch and corners. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class HomeTilesTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun customisesOneTileThenAll() {
        var look by mutableStateOf(LookSettings())
        rule.setContent { HomeScreen(HomeStats(), look, onLookChange = { look = it }, onOpen = {}) }

        rule.onNodeWithTag(TAG_HOME_CUSTOMIZE).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tilepick-tasks").tap()
        rule.waitForIdle()
        rule.onNodeWithTag("tilecolor-tasks-10").tap() // Kuro, a deep dye
        rule.onNodeWithTag("tiletex-juji").tap()
        rule.onNodeWithTag("tilestitch-double").tap()
        rule.onNodeWithTag("tilecorners-square").tap()
        rule.waitForIdle()

        assertEquals(10, look.tileColors["TASKS"])
        assertEquals(HomePattern.JUJI, look.tileTextures["TASKS"])
        assertEquals(TileStitch.DOUBLE, look.tileStitches["TASKS"])
        assertEquals(TileCorners.SQUARE, look.tileCorners)
        assertEquals(null, look.tileTextures["NOTES"])

        rule.onNodeWithTag("tile-style-all").tap()
        rule.waitForIdle()
        assertEquals(HomePattern.JUJI, look.tileTextures["NOTES"])
        assertEquals(TileStitch.DOUBLE, look.tileStitches["JOURNAL"])
        // Colours stay per tile.
        assertEquals(null, look.tileColors["NOTES"])
    }

    @Test
    fun paletteKeepsOldDyesAndNamesEverySwatch() {
        assertEquals(18, PUNCH_COLORS.size)
        assertEquals(PUNCH_COLORS.size, PUNCH_COLOR_NAMES.size)
        // Saved indices 0-7 must still be the original dyes.
        assertEquals(0xFF2E4A7D.toInt(), PUNCH_COLORS[0].toArgb())
        assertEquals(0xFF4F5B66.toInt(), PUNCH_COLORS[7].toArgb())
    }

    @Test
    fun tileStyleSurvivesRestart() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        LookPrefs(ctx).update(
            LookSettings(
                tileColors = mapOf("NOTES" to 12),
                tileTextures = mapOf("NOTES" to HomePattern.SEIGAIHA),
                tileStitches = mapOf("DESIGNS" to TileStitch.NONE),
                tileCorners = TileCorners.SOFT,
            )
        )
        val back = LookPrefs(ctx).settings.value
        assertEquals(mapOf("NOTES" to 12), back.tileColors)
        assertEquals(mapOf("NOTES" to HomePattern.SEIGAIHA), back.tileTextures)
        assertEquals(mapOf("DESIGNS" to TileStitch.NONE), back.tileStitches)
        assertEquals(TileCorners.SOFT, back.tileCorners)
    }
}
