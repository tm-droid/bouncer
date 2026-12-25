package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.PartnershipStats
import com.tanush.bouncer.models.Scorecard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the Scorecard tab lays an innings out: its rows, its wickets, whose it is and who is in. */
class InningsSheetTest {

    private fun bat(name: String, dismissal: String = "b Webster", runs: String = "10", url: String = "") =
        BatsmanStats(name, dismissal, runs, "8", "1", "0", "125", profileUrl = url)

    private fun bowl(name: String, wickets: String = "1", runs: String = "20") = BowlerStats(name, "4", "0", runs, wickets, "0", "0", "5")

    private fun innings(
        team: String = "MLR",
        batters: List<BatsmanStats> = listOf(bat("Josh Brown"), bat("Harry Dixon", "batting")),
        bowlers: List<BowlerStats> = emptyList(),
        falls: List<FallOfWicket> = emptyList(),
        extras: String = "4 (b 1, lb 3)",
    ) = Innings(team, "58-2", "4.4", batters, bowlers, falls, extras = extras, total = "")

    private fun team(name: String, code: String) =
        CricketMatch.Team(name = name, score = "", status = "", isBatting = false, logoUrl = null, acronym = code)

    private val teams = listOf(team("Melbourne Renegades", "MLR"), team("Hobart Hurricanes", "HBH"))

    @Test
    fun `the innings being played comes first, has no heading and closes with its total`() {
        val card = Scorecard(innings = listOf(innings("HBH"), innings("MLR")))
        val (now, before) = inningsSheetsOf(card, ScorecardPlay(isLive = true, teams = teams, strikerName = "Dixon"))
        assertEquals("Renegades", now.side.name)
        assertTrue(now.isPlaying && !now.folds)
        assertEquals(
            listOf(BattingLine.Batter(0), BattingLine.Batter(1), BattingLine.Extras, BattingLine.Total),
            now.battingLines,
        )
        assertEquals("the live feed's surname finds the card's full name", 1, now.striker)
        assertTrue(before.folds)
        assertEquals(BattingLine.Heading, before.battingLines.first())
        assertFalse(BattingLine.Total in before.battingLines)
        assertEquals(-1, before.striker)
    }

    @Test
    fun `a striker the card already has out is not marked`() {
        val card = Scorecard(innings = listOf(innings()))
        assertEquals(-1, inningsSheetsOf(card, ScorecardPlay(isLive = true, strikerName = "Josh Brown")).single().striker)
    }

    @Test
    fun `two players with one surname are told apart by more than a letter`() {
        assertEquals(-1, indexOfPlayer(listOf("Kusal Mendis"), "Kamindu Mendis"))
        assertEquals(1, indexOfPlayer(listOf("Kusal Mendis", "Kamindu Mendis"), "Kamindu Mendis"))
        assertEquals(0, indexOfPlayer(listOf("Harry Dixon"), "H Dixon"))
        assertEquals(0, indexOfPlayer(listOf("Mitchell Marsh"), "MR Marsh"))
        assertEquals(0, indexOfPlayer(listOf("Mohammad Shami"), "Mohammed Shami"))
    }

    @Test
    fun `wickets read oldest first, and one the card cannot name is kept as it came`() {
        val falls = listOf(
            FallOfWicket("55-2", "4.1", "Harry Dixon", 2),
            FallOfWicket("90-3", "9.2", "Someone Else", 3),
            FallOfWicket("48-1", "3.4", "Josh Brown", 1),
        )
        val out = innings(batters = listOf(bat("Josh Brown", url = "/profiles/1/josh-brown"), bat("Harry Dixon")), falls = falls)
        assertEquals(
            listOf(
                InningsWicket("Josh Brown", "/profiles/1/josh-brown", "48/1", "3.4"),
                InningsWicket("Harry Dixon", "", "55/2", "4.1"),
                InningsWicket("Someone Else", "", "90/3", "9.2"),
            ),
            wicketsOf(out),
        )
    }

    @Test
    fun `a name is found in full, by surname or by initial, and never guessed between two`() {
        val names = listOf("Harry Dixon", "Mitchell Marsh", "Shaun Marsh")
        assertEquals(0, indexOfPlayer(names, "Harry Dixon"))
        assertEquals(0, indexOfPlayer(names, "Dixon"))
        assertEquals(1, indexOfPlayer(names, "M Marsh"))
        assertEquals(-1, indexOfPlayer(names, "Marsh"))
        assertEquals(-1, indexOfPlayer(names, null))
    }

    @Test
    fun `an innings is numbered only when its side batted twice`() {
        val once = inningsSidesOf(listOf(innings("HBH"), innings("MLR")), teams)
        assertEquals(listOf(null, null), once.map { it.number })
        val twice = inningsSidesOf(listOf(innings("HBH"), innings("MLR"), innings("HBH")), teams)
        assertEquals(listOf(1, null, 2), twice.map { it.number })
        assertEquals(teams[1], twice.last().team)
    }

    @Test
    fun `a folded innings names its best two of each`() {
        val best = bestOfInnings(
            innings(
                batters = listOf(bat("Shai Hope", runs = "74"), bat("Tim David", "not out", "30"), bat("Out First", runs = "0")),
                bowlers = listOf(bowl("Matthew Hennig", "3", "23")),
            ),
        )
        assertEquals(listOf("Shai Hope 74 (8)" to "Matthew Hennig 3-23", "Tim David 30* (8)" to ""), best)
    }

    @Test
    fun `extras are a figure and what made it up`() {
        assertEquals("14" to "b 1, lb 4", extrasParts("14 (b 1, lb 4)"))
        assertEquals("3" to "", extrasParts("3"))
        assertEquals("" to "b 1, lb 4", extrasParts("b 1, lb 4"))
        assertEquals("a nought is not worth saying", listOf("lb" to 1, "w" to 3), extrasScored("b 0, lb 1, w 3, nb 0, p 0"))
    }

    @Test
    fun `a stand is its batters and what each made of it`() {
        val stands = partnershipEntriesOf(
            listOf(PartnershipStats("Ben Duckett", "Zak Crawley", "61", "70", "30", "31"), PartnershipStats("Joe Root", "", "5", "0", "5")),
        )
        assertEquals(PartnershipEntry(1, "Ben Duckett 30, Zak Crawley 31", 61, 70), stands[0])
        assertEquals(PartnershipEntry(2, "Joe Root 5", 5, null), stands[1])
    }

    @Test
    fun `places are written as they are said`() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st"), listOf(1, 2, 3, 4, 11, 12, 13, 21).map(::ordinal))
    }
}
