package com.boro.notes.tarot

/**
 * The 78-card Rider-Waite-Smith deck as reference facts: no readings. Attributions follow the
 * Golden Dawn system the deck was drawn under (Waite and Smith were members): planets and signs,
 * Hebrew letters and Tree of Life paths for the trumps, decans and sephiroth for the small cards.
 * Keywords lean on Waite's own divinatory meanings (The Pictorial Key to the Tarot, 1910).
 * Yes/no is a common reading convention, not part of the deck, and is labelled that way in the UI.
 *
 * Card ids: 0-21 the trumps in RWS order (Strength 8, Justice 11), then each suit Ace..King
 * (14 cards) in the order Wands 22, Cups 36, Swords 50, Pentacles 64.
 */
enum class Arcana { MAJOR, MINOR }

enum class Suit(val label: String, val element: String, val symbol: String, val also: String) {
    WANDS("Wands", "Fire", "🜂", "Rods, Staves, Batons"),
    CUPS("Cups", "Water", "🜄", "Chalices"),
    SWORDS("Swords", "Air", "🜁", "Blades"),
    PENTACLES("Pentacles", "Earth", "🜃", "Coins, Disks"),
}

enum class YesNo(val label: String) { YES("Yes"), NO("No"), MAYBE("Maybe") }

data class TarotCard(
    val id: Int,
    val name: String,
    val arcana: Arcana,
    val suit: Suit?,
    /** Trump number 0-21, or 1-14 in a suit (Ace 1 .. 10, Page 11, Knight 12, Queen 13, King 14). */
    val number: Int,
    /** The numeral as printed on the card (Roman for trumps, blank for courts). */
    val numeral: String,
    val element: String,
    /** Planet or sign (trumps), decan (2-10), zodiac span (Knights, Queens, Kings). */
    val astrology: String?,
    val hebrew: String?,
    /** Path on the Tree of Life (trumps, 11-32) or the sephira (small cards and courts). */
    val tree: String,
    val numerology: String?,
    val yesNo: YesNo,
    val upright: List<String>,
    val reversed: List<String>,
) {
    val isCourt get() = suit != null && number >= 11
    /** Asset path of the 1909 scan; missing art falls back to a drawn face. */
    val art get() = "tarot/%02d.jpg".format(id)
}

private val ROMAN = listOf("0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX", "XXI")

/** Reduces to one digit by adding digits (19 -> 10 -> 1), the usual tarot numerology. */
fun reduceDigits(n: Int): Int {
    var x = n
    while (x > 9) x = x.toString().sumOf { it - '0' }
    return x
}

private val NUMBER_THEMES = mapOf(
    0 to "Potential, the unformed",
    1 to "Beginnings, will, the seed",
    2 to "Duality, balance, choice",
    3 to "Growth, expression, creation",
    4 to "Structure, stability, foundation",
    5 to "Change, conflict, challenge",
    6 to "Harmony, exchange, responsibility",
    7 to "Reflection, assessment, mystery",
    8 to "Movement, power, mastery",
    9 to "Attainment, near completion",
    10 to "Completion, end of a cycle",
)

private fun numerology(n: Int): String {
    val r = reduceDigits(n)
    val theme = NUMBER_THEMES.getValue(if (n == 10) 10 else r)
    return if (r == n || n == 10) "$n: $theme" else "$n → $r: $theme"
}

private class Major(val name: String, val element: String, val astro: String, val hebrew: String, val yn: YesNo, val up: String, val rev: String)

private val MAJORS = listOf(
    Major("The Fool", "Air", "Air (Uranus in modern use)", "Aleph א", YesNo.YES, "beginnings, innocence, spontaneity, a leap of faith, folly", "recklessness, hesitation, carelessness, poor judgement"),
    Major("The Magician", "Air", "Mercury", "Beth ב", YesNo.YES, "skill, will, resourcefulness, concentration, action", "manipulation, untapped talent, trickery, weakness of will"),
    Major("The High Priestess", "Water", "Moon", "Gimel ג", YesNo.MAYBE, "intuition, secrets, hidden knowledge, the subconscious, stillness", "surface knowledge, withdrawal, secrets revealed, conceit"),
    Major("The Empress", "Earth", "Venus", "Daleth ד", YesNo.YES, "fertility, abundance, nurture, nature, the senses", "dependence, smothering, creative block, lack"),
    Major("The Emperor", "Fire", "Aries", "Heh ה", YesNo.YES, "authority, structure, stability, leadership, protection", "domination, rigidity, immaturity, loss of control"),
    Major("The Hierophant", "Earth", "Taurus", "Vav ו", YesNo.YES, "tradition, convention, teaching, institutions, belief", "rebellion, unorthodoxy, new approaches, restriction"),
    Major("The Lovers", "Air", "Gemini", "Zayin ז", YesNo.YES, "love, union, harmony, values, a choice", "disharmony, imbalance, misaligned values, separation"),
    Major("The Chariot", "Water", "Cancer", "Cheth ח", YesNo.YES, "willpower, victory, control, determination, travel", "lack of direction, aggression, obstacles, defeat"),
    Major("Strength", "Fire", "Leo", "Teth ט", YesNo.YES, "courage, inner strength, patience, compassion, gentle control", "self-doubt, weakness, raw emotion, abuse of power"),
    Major("The Hermit", "Earth", "Virgo", "Yod י", YesNo.MAYBE, "solitude, introspection, guidance, inner light, prudence", "isolation, loneliness, withdrawal, rejecting help"),
    Major("Wheel of Fortune", "Fire", "Jupiter", "Kaph כ", YesNo.YES, "cycles, fate, turning point, luck, change", "bad luck, resisting change, breaking cycles, setbacks"),
    Major("Justice", "Air", "Libra", "Lamed ל", YesNo.MAYBE, "fairness, truth, law, cause and effect, balance", "unfairness, dishonesty, lack of accountability, bias"),
    Major("The Hanged Man", "Water", "Water (Neptune in modern use)", "Mem מ", YesNo.MAYBE, "surrender, suspension, a new perspective, sacrifice, pause", "delay, stalling, resistance, needless sacrifice"),
    Major("Death", "Water", "Scorpio", "Nun נ", YesNo.NO, "endings, transformation, transition, letting go, change", "resisting change, stagnation, fear of endings, decay"),
    Major("Temperance", "Fire", "Sagittarius", "Samekh ס", YesNo.YES, "balance, moderation, patience, blending, purpose", "imbalance, excess, discord, impatience"),
    Major("The Devil", "Earth", "Capricorn", "Ayin ע", YesNo.NO, "bondage, attachment, temptation, materialism, shadow", "release, breaking free, detachment, reclaiming power"),
    Major("The Tower", "Fire", "Mars", "Peh פ", YesNo.NO, "sudden upheaval, revelation, collapse, awakening, disruption", "averted disaster, fear of change, delayed collapse"),
    Major("The Star", "Air", "Aquarius", "Tzaddi צ", YesNo.YES, "hope, renewal, inspiration, serenity, faith", "despair, discouragement, lost faith, disconnection"),
    Major("The Moon", "Water", "Pisces", "Qoph ק", YesNo.NO, "illusion, intuition, dreams, uncertainty, the unconscious", "clarity returning, fear released, confusion lifting"),
    Major("The Sun", "Fire", "Sun", "Resh ר", YesNo.YES, "joy, success, vitality, warmth, clarity", "temporary gloom, dimmed enthusiasm, delays"),
    Major("Judgement", "Fire", "Fire (Pluto in modern use)", "Shin ש", YesNo.YES, "awakening, renewal, reckoning, a calling, absolution", "self-doubt, refusing the call, harsh self-judgement"),
    Major("The World", "Earth", "Saturn (and Earth)", "Tav ת", YesNo.YES, "completion, wholeness, accomplishment, integration, travel", "incompletion, lack of closure, delays, shortcuts"),
)

private val RANKS = listOf("Ace", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Page", "Knight", "Queen", "King")
private val SEPHIROTH = listOf("Kether (Crown)", "Chokmah (Wisdom)", "Binah (Understanding)", "Chesed (Mercy)", "Geburah (Severity)", "Tiphareth (Beauty)", "Netzach (Victory)", "Hod (Splendour)", "Yesod (Foundation)", "Malkuth (Kingdom)")

/** Golden Dawn decans for the Twos to Tens, per suit. */
private val DECANS = mapOf(
    Suit.WANDS to listOf("Mars in Aries", "Sun in Aries", "Venus in Aries", "Saturn in Leo", "Jupiter in Leo", "Mars in Leo", "Mercury in Sagittarius", "Moon in Sagittarius", "Saturn in Sagittarius"),
    Suit.CUPS to listOf("Venus in Cancer", "Mercury in Cancer", "Moon in Cancer", "Mars in Scorpio", "Sun in Scorpio", "Venus in Scorpio", "Saturn in Pisces", "Jupiter in Pisces", "Mars in Pisces"),
    Suit.SWORDS to listOf("Moon in Libra", "Saturn in Libra", "Jupiter in Libra", "Venus in Aquarius", "Mercury in Aquarius", "Moon in Aquarius", "Jupiter in Gemini", "Mars in Gemini", "Sun in Gemini"),
    Suit.PENTACLES to listOf("Jupiter in Capricorn", "Mars in Capricorn", "Sun in Capricorn", "Mercury in Taurus", "Moon in Taurus", "Saturn in Taurus", "Sun in Virgo", "Venus in Virgo", "Mercury in Virgo"),
)

/** Golden Dawn zodiac spans for the courts that carry one: Knight, Queen, King (Pages have none). */
private val COURT_SPANS = mapOf(
    Suit.WANDS to listOf("21° Scorpio – 20° Sagittarius", "21° Pisces – 20° Aries", "21° Cancer – 20° Leo"),
    Suit.CUPS to listOf("21° Aquarius – 20° Pisces", "21° Gemini – 20° Cancer", "21° Libra – 20° Scorpio"),
    Suit.SWORDS to listOf("21° Taurus – 20° Gemini", "21° Virgo – 20° Libra", "21° Capricorn – 20° Aquarius"),
    Suit.PENTACLES to listOf("21° Leo – 20° Virgo", "21° Sagittarius – 20° Capricorn", "21° Aries – 20° Taurus"),
)

/** Court elements in the Golden Dawn scheme as usually mapped to RWS names. */
private val COURT_ELEMENT = listOf("Earth", "Fire", "Water", "Air") // Page, Knight, Queen, King
private val COURT_SEPHIRA = listOf("Malkuth (Kingdom)", "Chokmah (Wisdom)", "Binah (Understanding)", "Tiphareth (Beauty)")

private class Minor(val yn: YesNo, val up: String, val rev: String)

private val MINORS: Map<Suit, List<Minor>> = mapOf(
    Suit.WANDS to listOf(
        Minor(YesNo.YES, "creation, inspiration, a new venture, potential, birth", "delays, false starts, lack of direction"),
        Minor(YesNo.YES, "planning, future vision, decisions, dominion", "fear of the unknown, poor planning, restlessness"),
        Minor(YesNo.YES, "expansion, foresight, enterprise, progress", "obstacles, delays, frustration, limited vision"),
        Minor(YesNo.YES, "celebration, harmony, homecoming, rest after labour", "lack of support, transition, unsettled home"),
        Minor(YesNo.MAYBE, "competition, strife, rivalry, disagreement", "avoiding conflict, inner conflict, resolution"),
        Minor(YesNo.YES, "victory, recognition, public success, progress", "ego, fall from grace, lack of recognition"),
        Minor(YesNo.YES, "defence, perseverance, standing ground, challenge", "exhaustion, giving up, overwhelm"),
        Minor(YesNo.YES, "speed, movement, swift action, news, travel", "delays, frustration, haste, waiting"),
        Minor(YesNo.MAYBE, "resilience, persistence, guardedness, last stand", "fatigue, paranoia, stubbornness"),
        Minor(YesNo.NO, "burden, responsibility, overload, hard work", "release, delegating, collapse under strain"),
        Minor(YesNo.YES, "enthusiasm, exploration, discovery, messages", "lack of direction, procrastination, hasty news"),
        Minor(YesNo.YES, "energy, action, adventure, impulsiveness, departure", "recklessness, haste, scattered energy"),
        Minor(YesNo.YES, "confidence, warmth, determination, courage", "jealousy, insecurity, demanding"),
        Minor(YesNo.YES, "vision, leadership, entrepreneurship, honour", "impulsiveness, overbearing, high expectations"),
    ),
    Suit.CUPS to listOf(
        Minor(YesNo.YES, "new feelings, love, compassion, intuition, abundance", "blocked emotion, emptiness, repressed feeling"),
        Minor(YesNo.YES, "partnership, mutual attraction, union, connection", "imbalance, broken bond, tension"),
        Minor(YesNo.YES, "friendship, celebration, community, abundance", "overindulgence, gossip, isolation"),
        Minor(YesNo.MAYBE, "apathy, contemplation, reevaluation, discontent", "new awareness, acceptance, motivation"),
        Minor(YesNo.NO, "loss, grief, regret, disappointment", "acceptance, moving on, forgiveness"),
        Minor(YesNo.YES, "nostalgia, memories, innocence, childhood, kindness", "stuck in the past, unrealistic memories"),
        Minor(YesNo.MAYBE, "choices, illusion, imagination, wishful thinking", "clarity, decision, alignment"),
        Minor(YesNo.NO, "walking away, withdrawal, disillusionment, search", "fear of change, aimless drifting, staying"),
        Minor(YesNo.YES, "contentment, satisfaction, a wish fulfilled", "smugness, dissatisfaction, materialism"),
        Minor(YesNo.YES, "harmony, family, emotional fulfilment, happiness", "disconnection, broken home, misalignment"),
        Minor(YesNo.YES, "creative opportunity, intuitive message, curiosity", "emotional immaturity, blocked creativity"),
        Minor(YesNo.YES, "romance, charm, an offer, imagination, following the heart", "moodiness, unrealistic, jealousy"),
        Minor(YesNo.YES, "compassion, care, emotional security, intuition", "insecurity, codependence, martyrdom"),
        Minor(YesNo.YES, "emotional balance, diplomacy, generosity, calm", "manipulation, moodiness, volatility"),
    ),
    Suit.SWORDS to listOf(
        Minor(YesNo.YES, "clarity, breakthrough, truth, a new idea, triumph", "confusion, chaos, misused force"),
        Minor(YesNo.MAYBE, "stalemate, difficult choice, avoidance, truce", "indecision, information overload, release"),
        Minor(YesNo.NO, "heartbreak, sorrow, grief, painful truth", "recovery, forgiveness, releasing pain"),
        Minor(YesNo.MAYBE, "rest, retreat, recuperation, contemplation", "restlessness, burnout, reawakening"),
        Minor(YesNo.NO, "conflict, defeat, winning at all costs, tension", "reconciliation, making amends, regret"),
        Minor(YesNo.MAYBE, "transition, moving on, passage, leaving behind", "resistance to change, unfinished business"),
        Minor(YesNo.NO, "deception, strategy, stealth, getting away with it", "confession, conscience, coming clean"),
        Minor(YesNo.NO, "restriction, feeling trapped, self-limiting belief", "release, new perspective, freedom"),
        Minor(YesNo.NO, "anxiety, worry, nightmares, despair", "hope, reaching out, easing fears"),
        Minor(YesNo.NO, "painful ending, defeat, collapse, rock bottom", "recovery, regeneration, surviving the worst"),
        Minor(YesNo.MAYBE, "curiosity, new ideas, vigilance, communication", "deception, all talk, haste"),
        Minor(YesNo.YES, "ambition, swift action, drive, directness", "impulsiveness, aggression, burnout"),
        Minor(YesNo.MAYBE, "clear thinking, independence, honesty, boundaries", "coldness, bitterness, cruelty"),
        Minor(YesNo.MAYBE, "intellect, authority, truth, judgement", "manipulation, tyranny, abuse of power"),
    ),
    Suit.PENTACLES to listOf(
        Minor(YesNo.YES, "opportunity, prosperity, a new venture, manifestation", "missed chance, poor planning, scarcity"),
        Minor(YesNo.MAYBE, "balance, juggling priorities, adaptability", "overcommitment, disorganisation, imbalance"),
        Minor(YesNo.YES, "teamwork, craftsmanship, skill, building", "poor teamwork, mediocrity, lack of effort"),
        Minor(YesNo.MAYBE, "saving, security, control, holding on", "greed, possessiveness, letting go"),
        Minor(YesNo.NO, "hardship, poverty, isolation, worry", "recovery, help arriving, spiritual renewal"),
        Minor(YesNo.YES, "generosity, giving and receiving, charity, sharing", "debt, strings attached, one-sided"),
        Minor(YesNo.MAYBE, "patience, long-term view, assessment, investment", "impatience, limited reward, poor return"),
        Minor(YesNo.YES, "diligence, apprenticeship, skill, mastery through practice", "perfectionism, lack of focus, shortcuts"),
        Minor(YesNo.YES, "independence, luxury, self-sufficiency, refinement", "overwork, superficiality, setbacks"),
        Minor(YesNo.YES, "wealth, family, legacy, long-term success", "financial failure, loss, family dispute"),
        Minor(YesNo.YES, "study, ambition, diligence, new skills", "lack of progress, procrastination, laziness"),
        Minor(YesNo.YES, "hard work, routine, reliability, steady progress", "stagnation, boredom, perfectionism"),
        Minor(YesNo.YES, "nurture, practicality, comfort, security", "self-neglect, smothering, imbalance"),
        Minor(YesNo.YES, "wealth, discipline, abundance, security, business", "greed, stubbornness, indulgence"),
    ),
)

private fun words(s: String) = s.split(", ").map { it.trim() }

/** The whole deck in card-id order. */
val TAROT_DECK: List<TarotCard> = buildList {
    MAJORS.forEachIndexed { n, m ->
        add(
            TarotCard(
                id = n, name = m.name, arcana = Arcana.MAJOR, suit = null, number = n, numeral = ROMAN[n],
                element = m.element, astrology = m.astro, hebrew = m.hebrew,
                tree = "Path ${n + 11}", numerology = numerology(n), yesNo = m.yn,
                upright = words(m.up), reversed = words(m.rev),
            )
        )
    }
    Suit.entries.forEach { suit ->
        RANKS.forEachIndexed { i, rank ->
            val number = i + 1
            val court = number >= 11
            val m = MINORS.getValue(suit)[i]
            add(
                TarotCard(
                    id = size, name = "$rank of ${suit.label}", arcana = Arcana.MINOR, suit = suit, number = number,
                    numeral = if (court) "" else if (number == 1) "Ace" else ROMAN[number],
                    element = if (court) "${COURT_ELEMENT[number - 11]} of ${suit.element}" else suit.element,
                    astrology = when {
                        number == 1 -> "Root of ${suit.element}"
                        number <= 10 -> DECANS.getValue(suit)[number - 2]
                        number == 11 -> null
                        else -> COURT_SPANS.getValue(suit)[number - 12]
                    },
                    hebrew = null,
                    tree = if (court) COURT_SEPHIRA[number - 11] else SEPHIROTH[number - 1],
                    numerology = if (court) null else numerology(number),
                    yesNo = m.yn, upright = words(m.up), reversed = words(m.rev),
                )
            )
        }
    }
}

fun tarotCard(id: Int): TarotCard = TAROT_DECK[id.coerceIn(0, TAROT_DECK.lastIndex)]

// ---- The card mat: a deck to draw from and cards laid down anywhere, like solitaire. ----

/**
 * A card lying on the mat. [x], [y] are its centre as fractions of the mat's width and height, so a
 * spread keeps its shape when the phone folds or unfolds. [turned] lays it sideways (a crossing card).
 */
@kotlinx.serialization.Serializable
data class MatCard(
    val card: Int,
    val x: Float,
    val y: Float,
    val faceUp: Boolean = false,
    val reversed: Boolean = false,
    val turned: Boolean = false,
)

/** Card sizes on the mat, as the card's width in dp. */
val MAT_CARD_SIZES = listOf("Small" to 72f, "Medium" to 100f, "Large" to 140f)

/** Height over width of a Rider-Waite card. */
const val CARD_RATIO = 1.72f

/**
 * The whole mat. [deck] is the draw pile, top card last; ids in [upsideDown] come out reversed
 * (set by shuffling with reversals on). [placed] is in stacking order, top card last.
 */
@kotlinx.serialization.Serializable
data class TarotMat(
    val deck: List<Int> = TAROT_DECK.map { it.id },
    val upsideDown: Set<Int> = emptySet(),
    val placed: List<MatCard> = emptyList(),
    /** Index into the shared dye palette for the cloth. */
    val cloth: Int = 8,
    /** Cloth texture, see [MAT_TEXTURES]: 0 soft felt, 1 sashiko crosses, 2 plain, 3 soft twill, 4 soft paper, 5 velvet. */
    val pattern: Int = 0,
    /** A mat tone (ARGB, from [MAT_TONES]) that overrides the dye in [cloth]; null uses the dye. */
    val tone: Long? = null,
    /** A second tone the cloth fades into from the edges; null keeps one colour. */
    val tone2: Long? = null,
    /** The edge: 0 running stitch, 1 gold cord, 2 double stitch, 3 none. */
    val edge: Int = 0,
    /** Lighting: 0 a lamp over the middle, 1 warm candlelight, 2 even. */
    val light: Int = 0,
    /** Index into the dye palette for the card backs. */
    val back: Int = 6,
    /** Which 1909 rose-and-lily back ([BACK_INKS]); -1 uses the dyed sashiko back in [back]. */
    val backArt: Int = 0,
    val cardWidth: Float = 100f,
    /** Shuffling turns some cards upside down. */
    val reversals: Boolean = true,
    /** Cards come off the deck face up. */
    val dealFaceUp: Boolean = false,
    /** Dropped cards line up on a quarter-card grid (easier to make tidy spreads with a finger). */
    val snap: Boolean = true,
) {
    fun find(card: Int) = placed.firstOrNull { it.card == card }

    /** Shuffles the draw pile; with [reversals] about half the cards will come out reversed. */
    fun shuffled(random: kotlin.random.Random = kotlin.random.Random.Default): TarotMat = copy(
        deck = deck.shuffled(random),
        upsideDown = if (reversals) deck.filter { random.nextBoolean() }.toSet() else emptySet(),
    )

    /** Takes the top card off the deck and lays it at [x], [y]. */
    fun draw(x: Float, y: Float): TarotMat {
        val top = deck.lastOrNull() ?: return this
        return copy(
            deck = deck.dropLast(1),
            placed = placed + MatCard(top, x.clip(), y.clip(), faceUp = dealFaceUp, reversed = top in upsideDown),
        )
    }

    /** Lays a chosen card (picked from the deck browser) face up, taking it from the pile or the mat. */
    fun layOut(card: Int, x: Float, y: Float): TarotMat = copy(
        deck = deck - card,
        placed = placed.filter { it.card != card } + MatCard(card, x.clip(), y.clip(), faceUp = true),
    )

    /** Moves a card and brings it to the top of the pile it lands in. */
    fun move(card: Int, x: Float, y: Float): TarotMat = update(card, toTop = true) { it.copy(x = x.clip(), y = y.clip()) }

    fun raise(card: Int): TarotMat = update(card, toTop = true) { it }
    fun flip(card: Int): TarotMat = update(card) { it.copy(faceUp = !it.faceUp) }
    fun reverse(card: Int): TarotMat = update(card) { it.copy(reversed = !it.reversed) }
    fun turn(card: Int): TarotMat = update(card) { it.copy(turned = !it.turned) }

    /** Puts a card back on top of the deck, keeping which way up it was. */
    fun returnToDeck(card: Int): TarotMat {
        val c = find(card) ?: return this
        return copy(
            placed = placed - c,
            deck = deck + card,
            upsideDown = if (c.reversed) upsideDown + card else upsideDown - card,
        )
    }

    fun flipAll(faceUp: Boolean): TarotMat = copy(placed = placed.map { it.copy(faceUp = faceUp) })

    /** Picks every card up into one deck (in card order) and shuffles it. */
    fun gather(random: kotlin.random.Random = kotlin.random.Random.Default): TarotMat =
        copy(deck = TAROT_DECK.map { it.id }, upsideDown = emptySet(), placed = emptyList()).shuffled(random)

    private fun update(card: Int, toTop: Boolean = false, f: (MatCard) -> MatCard): TarotMat {
        val c = find(card) ?: return this
        val changed = f(c)
        return copy(placed = if (toTop) placed.filter { it.card != card } + changed else placed.map { if (it.card == card) changed else it })
    }

    private fun Float.clip() = coerceIn(0f, 1f)
}

/** Rounds [v] to the nearest multiple of [step] (a fraction of the mat), staying inside [lo]..[hi]. */
fun snapTo(v: Float, step: Float, lo: Float = 0f, hi: Float = 1f): Float {
    if (step <= 0f) return v.coerceIn(lo, hi)
    return (kotlin.math.round(v / step) * step).coerceIn(lo, hi)
}

/**
 * Where tapping the deck deals the next card: the first spot, left to right then top to bottom,
 * on a grid of card-sized cells ([cellW], [cellH] as fractions of the mat) with no card already in
 * it. [startX] leaves room for the deck on the left; [startY] lines the top row up with the deck.
 */
fun nextSlot(placed: List<MatCard>, cellW: Float, cellH: Float, startX: Float = 0f, startY: Float = 0f): Pair<Float, Float> {
    val cols = ((1f - startX) / cellW).toInt().coerceAtLeast(1)
    val rows = ((1f - startY) / cellH).toInt().coerceAtLeast(1)
    for (r in 0 until rows) for (c in 0 until cols) {
        val x = startX + cellW * (c + 0.5f)
        val y = startY + cellH * (r + 0.5f)
        val taken = placed.any { kotlin.math.abs(it.x - x) < cellW / 2 && kotlin.math.abs(it.y - y) < cellH / 2 }
        if (!taken) return x to y
    }
    // Full: pile up in the middle, slightly offset so the new card shows.
    return (0.5f + 0.01f * (placed.size % 10)) to 0.5f
}

/** Cloth textures in menu order, as (label, [TarotMat.pattern] value); saved values never change. */
val MAT_TEXTURES = listOf("Soft felt" to 0, "Soft twill" to 3, "Soft paper" to 4, "Velvet" to 5, "Sashiko" to 1, "Plain" to 2)

/** Mat colours: deep, saturated tones that read well under cards, plus a few lights. */
val MAT_TONES: List<Long> = listOf(
    0xFF1F4D36, 0xFF0F5E4F, 0xFF16504F, 0xFF173A5E, 0xFF22265A, 0xFF2E1F5E,
    0xFF4A1F57, 0xFF5E1A3A, 0xFF6B1622, 0xFF7A2E1A, 0xFF8A5A14, 0xFF3D3A1E,
    0xFF2A2724, 0xFF3A4048, 0xFF14161C, 0xFF6E6252, 0xFFCDBF9F, 0xFFE8DCC2,
)

/** Ready-made mat looks: texture, tone, fade tone, edge and light in one tap. */
data class MatLook(val name: String, val pattern: Int, val tone: Long, val tone2: Long?, val edge: Int, val light: Int) {
    fun applyTo(m: TarotMat) = m.copy(pattern = pattern, tone = tone, tone2 = tone2, edge = edge, light = light)
}

val MAT_LOOKS = listOf(
    MatLook("Green baize", 0, 0xFF1F4D36, 0xFF0E2A1D, 0, 0),
    MatLook("Midnight velvet", 5, 0xFF22265A, 0xFF0B0C1E, 1, 1),
    MatLook("Oxblood twill", 3, 0xFF6B1622, 0xFF2A070C, 1, 1),
    MatLook("Indigo boro", 1, 0xFF173A5E, 0xFF0C1C30, 2, 0),
    MatLook("Parchment", 4, 0xFFE8DCC2, 0xFFB9A37A, 3, 2),
    MatLook("Plum felt", 0, 0xFF4A1F57, 0xFF1E0B25, 0, 1),
    MatLook("Ink & gold", 3, 0xFF14161C, null, 1, 0),
    MatLook("Teal paper", 4, 0xFF16504F, 0xFF0A2827, 2, 2),
)

/** The 1909 back scan (index 0, the original blue) and recolourings of it; assets tarot/backN.jpg. */
val BACK_INKS = listOf("1909 blue", "Charcoal", "Burgundy", "Hunter green", "Indigo")

object TarotJson {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(mat: TarotMat): String = json.encodeToString(TarotMat.serializer(), mat)
    /** Reads a saved mat; anything unreadable gives a fresh shuffled one. Unknown card ids are dropped. */
    fun decode(text: String?): TarotMat {
        val mat = text?.let { runCatching { json.decodeFromString(TarotMat.serializer(), it) }.getOrNull() } ?: return TarotMat().shuffled()
        val ok = TAROT_DECK.indices
        return mat.copy(deck = mat.deck.filter { it in ok }.distinct(), placed = mat.placed.filter { it.card in ok }.distinctBy { it.card })
    }
}
