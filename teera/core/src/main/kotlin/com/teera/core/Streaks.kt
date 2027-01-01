package com.teera.core

/**
 * Coming back day after day (السلسلة), the way Duolingo keeps a streak: each run of days
 * reaches a mark, every mark has its title and its own badge, the marks close together
 * up to a month and further apart after it.
 */
object Streaks {

    /** A mark on the way: reached after [days] days running, called [title]. */
    data class Mark(val days: Int, val title: String)

    val MARKS = listOf(
        Mark(3, "زبون جديد"),
        Mark(7, "زبون دائم"),
        Mark(14, "ابن القهوة"),
        Mark(30, "صاحب التخت"),
        Mark(60, "شيخ الطاولة"),
        Mark(100, "أسطورة الطيرة"),
        Mark(180, "عميد القهوة"),
        Mark(365, "سلطان الطيرة"),
    )

    /** Before the first mark. */
    const val FIRST_TITLE = "ضيف"

    /** The highest mark [streak] days running has reached, or null before the first. */
    fun reached(streak: Int): Mark? = MARKS.lastOrNull { streak >= it.days }

    /** Where [streak] goes next, or null past the last mark. */
    fun next(streak: Int): Mark? = MARKS.firstOrNull { streak < it.days }

    fun titleOf(streak: Int): String = reached(streak)?.title ?: FIRST_TITLE

    /** The mark reached exactly today, on day [streak]. */
    fun reachedToday(streak: Int): Mark? = MARKS.firstOrNull { it.days == streak }

    /** Which badge: 0 before the first mark, then 1 for the first, up to [MARKS].size. */
    fun level(streak: Int): Int = MARKS.count { streak >= it.days }
}
