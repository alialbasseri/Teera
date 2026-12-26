package com.teera.core

/**
 * The words of the game's notifications, which the admin page can change without an update
 * (store item J). Each has a title and a body; the game's own words stand until the page sets
 * others. In the page's words, {name}, {n}, {tier}, {rank}, {season} and {waiting} are filled in.
 */
object Words {
    /** Key → (what it is, the game's own title, the game's own body). */
    val DEFAULTS: Map<String, Triple<String, String, String>> = linkedMapOf(
        "turn" to Triple("دورك والتطبيق مسكّر", "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب"),
        "room" to Triple("عزيمة على طاولة", "عزيمة على طيرة", "{name} يعزمك على طاولته"),
        "match" to Triple("ناس يدورون رابع", "تعال العب طيرة!", "اكو {waiting} ينتظرون رابع، تعال كمّل الطاولة"),
        "friend" to Triple("صديق صار أونلاين", "{name} هسه أونلاين 🟢", "تعال العبوا سوا"),
        "claim" to Triple("جوائز مهام ما انأخذت", "دنانيرك تنطرك 🪙", "خلصت {n} وما أخذت جائزتها"),
        "rest" to Triple("مهام باقية اليوم", "باقيلك {n}", "خلصتها اليوم وتقرب للصندوق 🎁"),
        "streak" to Triple("سلسلة الأيام بخطر", "سلسلتك ({n} يوم) بخطر 🔥", "ادخل قبل نص الليل حتى ما تنقطع"),
        "league" to Triple("نازل من الدوري", "راح تنزل من دوري {tier}", "مركزك {rank}، جيمين ويا ناس يصعدوك"),
        "prize" to Triple("جائزة وصلتلها", "وصلت لجائزة 🎁", "عندك {n} بانتظارك، تعال خذها"),
        "season" to Triple("الموسم يخلص", "موسم {season} يخلص قريب ⏳", "خذ جوائز التذكرة قبل ما تخلص"),
        "invitePaid" to Triple("صديقك لعب أول لعبة", "صديقك لعب طيرة!", "صديقك لعب أول لعبة! أخذت {n} دينار 🎉"),
        "gift" to Triple("هدية من لاعب", "{name} دزلك هدية 🎁", "وصلتك {n} دينار"),
        "like" to Triple("لايك على البروفايل", "{name} عجبه بروفايلك ❤️", "شوف منو زار بروفايلك"),
    )

    val KEYS: Set<String> = DEFAULTS.keys.flatMap { listOf("$it.title", "$it.body") }.toSet()

    /** [template] with {x} filled from [values] (missing ones left as they are). */
    fun fill(template: String, values: Map<String, String>): String =
        Regex("\\{([a-z]+)\\}").replace(template) { m -> values[m.groupValues[1]] ?: m.value }
}
