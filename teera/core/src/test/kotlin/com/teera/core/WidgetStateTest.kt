package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Item 28: the widget's faces by the clock and by what the app heard, in Baghdad time. */
class WidgetStateTest {
    private val day = 20_000L
    private fun at(hour: Int, minute: Int = 0) = BaghdadTime.at(day, hour * 60 + minute)
    private val run = WidgetState(streak = 12, visitDay = day - 1, freezes = 0, nextDinars = 60)

    @Test
    fun `Baghdad days and minutes`() {
        val t = at(23, 30)
        assertEquals(day, BaghdadTime.day(t))
        assertEquals(23 * 60 + 30, BaghdadTime.minute(t))
        assertEquals(day + 1, BaghdadTime.day(at(23, 59) + 60_000))
        assertEquals("12-26", BaghdadTime.monthDay(BaghdadTime.at(20_813, 600)))
        assertEquals("01-01", BaghdadTime.monthDay(BaghdadTime.at(20_454, 0)))
    }

    @Test
    fun `the day goes gift, evening, last hour and then the run is lost`() {
        assertEquals(WidgetFace.GIFT, widgetMoment(run, at(9)).face)
        assertEquals(WidgetFace.READY, widgetMoment(run.copy(nextDinars = 0), at(9)).face)
        val evening = widgetMoment(run, at(19))
        assertEquals(WidgetFace.EVENING, evening.face)
        assertEquals(5, evening.hoursLeft)
        val last = widgetMoment(run, at(23, 20))
        assertEquals(WidgetFace.LAST_HOUR, last.face)
        assertEquals(40, last.minutesLeft)
        assertEquals(at(23, 21), last.nextChange)
        // The next day with no visit: more days missed than freezes left.
        assertEquals(WidgetFace.LOST, widgetMoment(run.copy(visitDay = day - 2), at(9)).face)
        assertEquals(0, widgetMoment(run.copy(visitDay = day - 2), at(9)).streak)
        // A freeze covers the missed day.
        assertEquals(WidgetFace.FROZEN, widgetMoment(run.copy(visitDay = day - 2, freezes = 1), at(9)).face)
    }

    @Test
    fun `a visit today keeps the run, a win or a cup for a few hours, friends online`() {
        val visited = run.copy(visitDay = day, streak = 13)
        assertEquals(WidgetFace.PLAYED, widgetMoment(visited, at(21)).face)
        assertEquals(WidgetFace.WON, widgetMoment(visited.copy(winAt = at(20)), at(21)).face)
        assertEquals(WidgetFace.PLAYED, widgetMoment(visited.copy(winAt = at(17)), at(21)).face)
        assertEquals(WidgetFace.CUP, widgetMoment(visited.copy(winAt = at(20), cupAt = at(20, 30)), at(21)).face)
        val friends = visited.copy(online = listOf(WidgetPal("a", "أحمد")), onlineAt = at(20, 55))
        assertEquals(WidgetFace.FRIENDS, widgetMoment(friends, at(21)).face)
        assertEquals(WidgetFace.PLAYED, widgetMoment(friends, at(21, 20)).face)
        assertEquals(listOf(true, true, true, true, true, true, true), widgetMoment(visited, at(21)).week)
    }

    @Test
    fun `the week ends today`() {
        val week = widgetMoment(run.copy(streak = 3), at(12)).week
        assertEquals(listOf(false, false, false, true, true, true, null), week)
    }

    @Test
    fun `the evening hour and last minutes come from the admin page`() {
        val rules = WidgetRules(eveningHour = 20, lastMinutes = 30)
        assertEquals(WidgetFace.GIFT, widgetMoment(run.copy(rules = rules), at(19)).face)
        assertEquals(WidgetFace.EVENING, widgetMoment(run.copy(rules = rules), at(23, 20)).face)
        assertEquals(WidgetFace.LAST_HOUR, widgetMoment(run.copy(rules = rules), at(23, 31)).face)
    }

    @Test
    fun `the icon's seasons`() {
        val seasons = DEFAULT_ICON_SEASONS
        assertEquals(SeasonIcons.WINTER, seasonIconOn("12-26", seasons))
        assertEquals(SeasonIcons.WINTER, seasonIconOn("01-15", seasons))
        assertEquals(SeasonIcons.RAMADAN, seasonIconOn("02-20", seasons))
        assertNull(seasonIconOn("07-01", seasons))
        val risky = run.copy(rules = WidgetRules(stateIcon = true))
        assertEquals("risk", widgetIconNow(risky, at(19), seasonOn = true, stateOn = true))
        assertTrue(widgetIconNow(run, at(19), seasonOn = false, stateOn = true) == null)
    }
}
