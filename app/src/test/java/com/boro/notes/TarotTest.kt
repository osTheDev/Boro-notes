package com.boro.notes

import com.boro.notes.tarot.Arcana
import com.boro.notes.tarot.BACK_INKS
import com.boro.notes.tarot.MAT_LOOKS
import com.boro.notes.tarot.MAT_TEXTURES
import com.boro.notes.tarot.Suit
import com.boro.notes.tarot.TAROT_DECK
import com.boro.notes.tarot.TarotJson
import com.boro.notes.tarot.TarotMat
import com.boro.notes.tarot.YesNo
import com.boro.notes.tarot.nextSlot
import com.boro.notes.tarot.reduceDigits
import com.boro.notes.tarot.snapTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Plain Kotlin: the deck's facts and the mat's moves (runs without the Android SDK). */
class TarotTest {
    @Test
    fun deckHas78CardsInOrder() {
        assertEquals(78, TAROT_DECK.size)
        assertEquals(TAROT_DECK.indices.toList(), TAROT_DECK.map { it.id })
        assertEquals(22, TAROT_DECK.count { it.arcana == Arcana.MAJOR })
        Suit.entries.forEach { s -> assertEquals(14, TAROT_DECK.count { it.suit == s }) }
        assertEquals(78, TAROT_DECK.map { it.name }.toSet().size)
        assertEquals("The Fool", TAROT_DECK[0].name)
        assertEquals("Strength", TAROT_DECK[8].name) // RWS order: Strength 8, Justice 11
        assertEquals("Justice", TAROT_DECK[11].name)
        assertEquals("Ace of Wands", TAROT_DECK[22].name)
        assertEquals("King of Pentacles", TAROT_DECK[77].name)
        assertEquals("tarot/05.jpg", TAROT_DECK[5].art)
    }

    @Test
    fun attributionsFollowTheGoldenDawn() {
        val byName = TAROT_DECK.associateBy { it.name }
        assertEquals("Mercury", byName.getValue("The Magician").astrology)
        assertEquals("Beth ב", byName.getValue("The Magician").hebrew)
        assertEquals("Path 11", byName.getValue("The Fool").tree)
        assertEquals("Path 32", byName.getValue("The World").tree)
        assertEquals("Leo", byName.getValue("Strength").astrology)
        assertEquals("Mars in Aries", byName.getValue("Two of Wands").astrology)
        assertEquals("Saturn in Libra", byName.getValue("Three of Swords").astrology)
        assertEquals("Mercury in Virgo", byName.getValue("Ten of Pentacles").astrology)
        assertEquals("Fire", byName.getValue("Five of Wands").element)
        assertEquals("Air of Water", byName.getValue("King of Cups").element)
        assertNull(byName.getValue("Page of Swords").astrology)
        assertNull(byName.getValue("Queen of Cups").numerology)
        assertEquals(YesNo.NO, byName.getValue("The Tower").yesNo)
        // Every card has keywords both ways up.
        TAROT_DECK.forEach { assertTrue(it.name, it.upright.size >= 3 && it.reversed.size >= 2) }
        // Trump Hebrew letters are all different.
        assertEquals(22, TAROT_DECK.mapNotNull { it.hebrew }.toSet().size)
    }

    @Test
    fun numerologyReducesDigits() {
        assertEquals(1, reduceDigits(19))
        assertEquals(3, reduceDigits(21))
        assertEquals(7, reduceDigits(7))
        assertEquals("19 → 1: Beginnings, will, the seed", TAROT_DECK[19].numerology)
    }

    @Test
    fun drawingMovingAndReturning() {
        var mat = TarotMat(dealFaceUp = false).shuffled(Random(3))
        val top = mat.deck.last()
        mat = mat.draw(0.3f, 0.4f)
        assertEquals(77, mat.deck.size)
        assertEquals(top, mat.placed.single().card)
        assertFalse(mat.placed.single().faceUp)
        assertEquals(top in mat.upsideDown, mat.placed.single().reversed)

        mat = mat.flip(top).reverse(top).turn(top)
        val c = mat.find(top)!!
        assertTrue(c.faceUp)
        assertTrue(c.turned)

        mat = mat.draw(0.6f, 0.4f)
        val second = mat.placed.last().card
        mat = mat.move(top, 2f, -1f) // clipped to the mat, raised to the top
        assertEquals(top, mat.placed.last().card)
        assertEquals(1f, mat.find(top)!!.x)
        assertEquals(0f, mat.find(top)!!.y)

        mat = mat.returnToDeck(second)
        assertEquals(second, mat.deck.last())
        assertEquals(1, mat.placed.size)

        mat = mat.layOut(5, 0.5f, 0.5f)
        assertTrue(5 !in mat.deck)
        assertTrue(mat.find(5)!!.faceUp)

        mat = mat.gather(Random(1))
        assertEquals(78, mat.deck.toSet().size)
        assertTrue(mat.placed.isEmpty())
    }

    @Test
    fun reversalsOnlyWhenAllowed() {
        assertTrue(TarotMat(reversals = false).shuffled(Random(2)).upsideDown.isEmpty())
        assertTrue(TarotMat(reversals = true).shuffled(Random(2)).upsideDown.isNotEmpty())
        val d = TarotMat().deck
        assertNotEquals(d, TarotMat().shuffled(Random(5)).deck)
    }

    @Test
    fun dealsIntoTheNextFreeSlot() {
        var mat = TarotMat()
        val first = nextSlot(mat.placed, 0.2f, 0.5f, startX = 0.2f)
        assertEquals(0.3f, first.first, 1e-4f)
        assertEquals(0.25f, first.second, 1e-4f)
        mat = mat.draw(first.first, first.second)
        val second = nextSlot(mat.placed, 0.2f, 0.5f, startX = 0.2f)
        assertEquals(0.5f, second.first, 1e-4f)
        assertEquals(0.25f, snapTo(0.27f, 0.125f), 1e-4f)
        assertEquals(1f, snapTo(1.3f, 0.25f), 1e-4f)
    }

    @Test
    fun savedMatRoundTripsAndSurvivesJunk() {
        val mat = TarotMat(cloth = 3, snap = false).shuffled(Random(9)).draw(0.2f, 0.3f).flip(TarotMat().shuffled(Random(9)).deck.last())
        assertEquals(mat, TarotJson.decode(TarotJson.encode(mat)))
        assertEquals(78, TarotJson.decode("not json").deck.size)
        assertEquals(78, TarotJson.decode(null).deck.size)
        val bad = TarotJson.decode("""{"deck":[1,1,200],"placed":[{"card":99,"x":0.1,"y":0.1}]}""")
        assertEquals(listOf(1), bad.deck)
        assertTrue(bad.placed.isEmpty())
    }

    @Test
    fun oldSavedMatsGetThe1909Back() {
        val old = TarotJson.decode("""{"deck":[0,1,2],"back":4}""")
        assertEquals(0, old.backArt)
        assertEquals(4, old.back)
        val dyed = TarotMat(backArt = -1)
        assertEquals(-1, TarotJson.decode(TarotJson.encode(dyed)).backArt)
        assertEquals(5, BACK_INKS.size)
    }

    @Test
    fun matLooksSaveAndOldMatsKeepTheirCloth() {
        val old = TarotJson.decode("""{"deck":[0,1],"cloth":3,"pattern":1}""")
        assertEquals(null, old.tone)
        assertEquals(1, old.pattern)
        assertEquals(0, old.edge)
        val look = MAT_LOOKS.first { it.name == "Oxblood twill" }.applyTo(old)
        assertEquals(look, TarotJson.decode(TarotJson.encode(look)))
        assertEquals(3, look.pattern)
        // Every texture value is listed once, and every look uses a listed texture.
        assertEquals(MAT_TEXTURES.map { it.second }.toSet().size, MAT_TEXTURES.size)
        assertTrue(MAT_LOOKS.all { l -> MAT_TEXTURES.any { it.second == l.pattern } })
    }
}
