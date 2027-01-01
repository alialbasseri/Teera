package com.teera.room

import kotlinx.serialization.Serializable

/** One device a player id was seen on: its name, the build it ran (platform folded in, see [IOS_BUILD_BASE]), and when. */
@Serializable
data class DeviceSeen(
    val playerId: String,
    val device: String,
    val appVersion: Int,
    val firstSeen: Long,
    val lastSeen: Long,
)

/** One device of a real person, as the developer's page lists it. */
@Serializable
data class PersonDevice(
    val device: String,
    val platform: String,
    val appVersion: Int,
    val lastSeen: Long,
)

/**
 * One real person: every player id that signed in to the same account (Google, Facebook or
 * email), with the guest ids their devices had before, counted once.
 */
@Serializable
data class PersonRow(
    /** The id that stands for them: the one their account is kept under, else the latest seen. */
    val id: String,
    val code: String,
    val name: String,
    val account: String,
    val ids: List<String>,
    val devices: List<PersonDevice>,
    val matches: Int,
    val firstSeen: Long,
    val lastSeen: Long,
    /** Marked as a test on the page, or looks like one ([testReason] says why). */
    val test: Boolean,
    val testReason: String = "",
    /** Marked by hand (true), unmarked by hand (false), or left to the guess (null). */
    val markedTest: Boolean? = null,
    /** A notification can reach at least one of their phones. */
    val reachable: Boolean,
    val banned: Boolean,
)

@Serializable
data class PeopleAnswer(val people: List<PersonRow>, val real: Int, val tests: Int, val ids: Int, val activeWeek: Int)

/** Players marked as tests on the page, or unmarked where the guess was wrong; kept in settings. */
object TestMarks {
    const val TEST_KEY = "testPlayers"
    const val NOT_TEST_KEY = "notTestPlayers"

    fun idsOf(saved: String?): Set<String> = saved.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

/** Platform from a booked build: 10000+ iOS, 20000+ Windows, 30000+ web, else Android. */
fun platformOfBuild(build: Int): String = when {
    build >= WEB_BUILD_BASE -> "web"
    build >= WINDOWS_BUILD_BASE -> "windows"
    build >= IOS_BUILD_BASE -> "ios"
    else -> "android"
}

private val TEST_NAME = Regex("""(?i)test|debug|\bqa\b|\bbot\b|probe|smoke|claude|github|\bci\b|playwright|dummy|تست|تجرب|تجريب|اختبار|فحص""")
private val TEST_ID = Regex("""(?i)^(test|probe|smoke|bot|ci|claude|check|fake|dummy)[-_]""")
private val DEFAULT_NAMES = setOf("player", "لاعب", "guest", "ضيف")
private val TEST_DEVICE = Regex("""(?i)sdk_gphone|emulator|generic_x86|android sdk built|headless|simulator|playwright""")

/**
 * Groups the books' player ids into real people. Ids are joined when they share an account
 * ([links]: player id to the account it signed in to, or is kept under). A test is one marked
 * on the page ([marked]), or, unless unmarked ([unmarked]), one whose name or devices look
 * like a test.
 */
fun groupPeople(
    players: List<PlayerRow>,
    links: List<Pair<String, String>>,
    devices: List<DeviceSeen>,
    marked: Set<String> = emptySet(),
    unmarked: Set<String> = emptySet(),
    now: Long = System.currentTimeMillis(),
): PeopleAnswer {
    // Union-find over player ids and accounts.
    val parent = HashMap<String, String>()
    fun find(x: String): String {
        var r = x
        while (true) { val p = parent.getOrPut(r) { r }; if (p == r) break; r = p }
        var c = x
        while (c != r) { val next = parent[c]!!; parent[c] = r; c = next }
        return r
    }
    fun union(a: String, b: String) { val ra = find(a); val rb = find(b); if (ra != rb) parent[ra] = rb }

    val byId = players.associateBy { it.id }
    players.forEach { find("p:" + it.id) }
    val accountOf = HashMap<String, String>()
    links.forEach { (id, account) ->
        val acc = account.trim().lowercase()
        if (id.isBlank() || acc.isEmpty() || id !in byId) return@forEach
        union("p:$id", "a:$acc")
        accountOf.putIfAbsent(id, account.trim())
    }
    players.filter { it.email.isNotBlank() }.forEach { union("p:" + it.id, "a:" + it.email.trim().lowercase()) }
    // Never signed in, but the same name on the same device: the app put back on that phone.
    players.forEach { p ->
        val name = p.name.trim().lowercase()
        if (p.device.isBlank() || name.length < 2 || name in DEFAULT_NAMES) return@forEach
        union("p:" + p.id, "d:$name|" + p.device.trim().lowercase())
    }

    val devicesOf = devices.groupBy { it.playerId }
    val groups = players.groupBy { find("p:" + it.id) }.values

    val people = groups.map { members ->
        val owner = members.firstOrNull { it.email.isNotBlank() } ?: members.maxBy { it.lastSeen }
        val ids = members.sortedByDescending { it.lastSeen }.map { it.id }
        // Each device once, at its latest; a player the device table never saw keeps its last one.
        val seen = members.flatMap { m ->
            devicesOf[m.id].orEmpty().map { PersonDevice(it.device, platformOfBuild(it.appVersion), it.appVersion, it.lastSeen) }
                .ifEmpty {
                    if (m.device.isBlank() && m.appVersion == 0) emptyList()
                    else listOf(PersonDevice(m.device, platformOfBuild(m.appVersion), m.appVersion, m.lastSeen))
                }
        }
        val devs = seen.groupBy { it.device.ifBlank { "?" } + "|" + it.platform }
            .map { (_, same) -> same.maxBy { it.lastSeen } }
            .sortedByDescending { it.lastSeen }
        val account = owner.email.ifBlank { ids.firstNotNullOfOrNull { accountOf[it] }.orEmpty() }
        val name = owner.name.ifBlank { members.maxBy { it.lastSeen }.name }

        val hand = when {
            ids.any { it in unmarked } -> false
            ids.any { it in marked } -> true
            else -> null
        }
        val played = members.sumOf { it.matches }
        val guess = when {
            members.any { TEST_NAME.containsMatchIn(it.name) || TEST_ID.containsMatchIn(it.id) } -> "الاسم"
            devs.isNotEmpty() && devs.all { TEST_DEVICE.containsMatchIn(it.device) } -> "محاكي"
            // The apps always say what device they run on; a script or a test run does not.
            account.isBlank() && played == 0 && devs.all { it.device.isBlank() } -> "سكربت"
            else -> ""
        }
        val test = hand ?: guess.isNotEmpty()
        PersonRow(
            id = owner.id,
            code = owner.code.ifEmpty { com.teera.core.shortCodeOf(owner.id) },
            name = name,
            account = account,
            ids = ids,
            devices = devs,
            matches = members.sumOf { it.matches },
            firstSeen = members.minOf { it.firstSeen },
            lastSeen = members.maxOf { it.lastSeen },
            test = test,
            testReason = when (hand) { true -> "إنت"; false -> ""; null -> guess },
            markedTest = hand,
            reachable = members.any { it.reachable },
            banned = members.any { it.banned },
        )
    }.sortedByDescending { it.lastSeen }

    val real = people.filter { !it.test }
    return PeopleAnswer(
        people = people,
        real = real.size,
        tests = people.size - real.size,
        ids = players.size,
        activeWeek = real.count { now - it.lastSeen < 7 * 86_400_000L },
    )
}
