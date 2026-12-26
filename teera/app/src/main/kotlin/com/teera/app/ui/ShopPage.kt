@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.BoneStyle
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.FeltStyle
import com.teera.app.ui.theme.Looks
import com.teera.core.Domino
import com.teera.core.Emote
import com.teera.core.Frames
import com.teera.core.Store
import com.teera.core.StoreItem
import com.teera.core.StoreRules
import com.teera.core.StoreSection

/*
 * المتجر (Ali, 20 Dec 2026, review item 10): every section of things dinars open, the day's
 * deal, and the buy card that opens from wherever a locked thing is tapped (the sound tray,
 * the stickers, the pictures, the felt and the bones). The server decides what is whose; this
 * only draws it and asks.
 */

/** What this player has opened and what the store sells now, for every screen. */
object Shelf {
    /** The player's opened things, as the server last said (its wallet's list). */
    var opened by mutableStateOf<Set<String>>(emptySet())
    var rules by mutableStateOf(StoreRules())
    /** The frames this player owns, from their own profile. */
    var myFrames by mutableStateOf<Set<String>>(emptySet())
    /** This player's picture, for the frames' pictures. */
    var myAvatar by mutableStateOf("p:0")
    var myName by mutableStateOf("")

    /** The thing whose buy card is open, if any. */
    var offer by mutableStateOf<StoreItem?>(null)
    /** The section the store page opens on next. */
    var section by mutableStateOf("")

    var buy: (StoreItem) -> Unit = {}
    var earn: () -> Unit = {}
    var hear: (Emote) -> Unit = {}
    var useFelt: (FeltStyle) -> Unit = {}
    var useBones: (BoneStyle) -> Unit = {}
    var useAvatar: (Int) -> Unit = {}
    var useTheme: (String) -> Unit = {}
    /** Buy [StoreItem] for a friend (their id); and today's ticket for play with strangers. */
    var gift: (StoreItem, String) -> Unit = { _, _ -> }
    var ticket: () -> Unit = {}
    /** This player's friends (id to name), to give things to. */
    var friends by mutableStateOf<List<Pair<String, String>>>(emptyList())
    /** The thing being given: its list of friends is open. */
    var giftFor by mutableStateOf<StoreItem?>(null)

    fun hasTicket(): Boolean = Store.hasTicket(opened, today())

    fun now(): Long = com.teera.app.nowMillis()

    fun has(id: String): Boolean {
        val item = Store.item(id) ?: return true
        if (item.section == StoreSection.FRAMES) {
            val frame = id.removePrefix("frame:")
            // The free frames go by the locks (review item 12): a newcomer has the starters only.
            return frame in myFrames || (Frames.byId(frame)?.how == "free" && Store.owns(id, opened, rules))
        }
        if (item.section == StoreSection.THEMES) return id in opened || com.teera.app.ui.theme.Skin.entries.any { it.name == id && it in Looks.opened }
        return Store.owns(id, opened, rules)
    }

    fun hasVoice(emote: Emote) = has(Store.voiceId(emote))
    fun hasSticker(emote: Emote) = has(Store.stickerId(emote))
    fun hasAvatar(index: Int) = has(Store.avatarId(index))
    fun hasFelt(style: FeltStyle) = has(Store.feltId(style.name))
    fun hasBones(style: BoneStyle) = has(Store.boneId(style.name))

    /** Something locked was tapped: its buy card. */
    fun ask(id: String) {
        offer = Store.item(id)
    }

    fun today(): Long = Store.dayOf(com.teera.app.nowMillis())

    fun priceOf(item: StoreItem): Int = Store.priceToday(item, rules, today())

    /** Is [item] in use now (the felt laid, the bones, the picture, the frame worn). */
    fun inUse(item: StoreItem): Boolean = when (item.section) {
        StoreSection.FELTS -> Store.feltId(Looks.felt.name) == item.id
        StoreSection.BONES -> Store.boneId(Looks.bones.name) == item.id
        StoreSection.AVATARS -> "p:" + item.id.removePrefix("avatar:") == myAvatar
        StoreSection.FRAMES -> ProfileNow.myFrame == item.id.removePrefix("frame:")
        StoreSection.THEMES -> Looks.skin.name == item.id
        else -> false
    }
}

private val shopBack = Brush.verticalGradient(listOf(Color(0xFF3A2616), Color(0xFF1E1309)))
private val green = Color(0xFF5FD07A)

/** The felt's colours by its key, the bones' by theirs: the store's pictures draw from them. */
private fun feltOf(item: StoreItem): FeltStyle? = FeltStyle.entries.firstOrNull { Store.feltId(it.name) == item.id }
private fun bonesOf(item: StoreItem): BoneStyle? = BoneStyle.entries.firstOrNull { Store.boneId(it.name) == item.id }
private fun emoteOf(item: StoreItem): Emote? = Emote.entries.firstOrNull { Store.voiceId(it) == item.id || (it.isSticker && Store.stickerId(it) == item.id) }

/** A thing of the store as it looks: its felt, its bones, its picture, its sticker or its frame. */
@Composable
internal fun StoreThumb(item: StoreItem, size: Dp) {
    when (item.section) {
        StoreSection.FELTS -> {
            val style = feltOf(item) ?: FeltStyle.GREEN
            Box(
                Modifier.size(size).clip(RoundedCornerShape(size * 0.2f))
                    .background(Brush.radialGradient(listOf(style.light, style.table, style.deep)))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(size * 0.2f)),
                contentAlignment = Alignment.Center,
            ) { DominoTile(Domino.of(6, 3), Modifier.size(size * 0.3f, size * 0.6f)) }
        }
        StoreSection.BONES -> {
            // On a patch of the green felt, so a dark back still shows.
            val style = bonesOf(item) ?: BoneStyle.IVORY
            val felt = FeltStyle.GREEN
            Row(
                Modifier.size(size).clip(RoundedCornerShape(size * 0.2f))
                    .background(Brush.radialGradient(listOf(felt.light, felt.table, felt.deep)))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(size * 0.2f)),
                horizontalArrangement = Arrangement.spacedBy(size * 0.06f, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                DominoTile(Domino.of(5, 2), Modifier.size(size * 0.3f, size * 0.6f), style = style)
                DominoTile(null, Modifier.size(size * 0.3f, size * 0.6f), faceUp = false, style = style)
            }
        }
        StoreSection.AVATARS -> Box(Modifier.size(size).clip(CircleShape)) {
            PresetAvatar(item.id.removePrefix("avatar:").toIntOrNull() ?: 0, Modifier.size(size))
        }
        StoreSection.FRAMES -> FramedPicture(item.id.removePrefix("frame:"), size) { inner ->
            val mine = Shelf.myAvatar.takeIf { it.startsWith("p:") } ?: "p:0"
            Avatar(mine, Shelf.myName, inner)
        }
        StoreSection.STICKERS -> Box(
            Modifier.size(size).clip(RoundedCornerShape(size * 0.24f))
                .background(Brush.radialGradient(listOf(Color(0xFF5A3A1E), Color(0xFF2A1A0E))))
                .border(1.dp, Felt.Brass.copy(alpha = 0.55f), RoundedCornerShape(size * 0.24f)),
            contentAlignment = Alignment.Center,
        ) { emoteOf(item)?.let { StickerArt(it, Modifier.size(size * 0.84f)) } }
        StoreSection.VOICES -> Box(
            Modifier.size(size).clip(CircleShape).background(Home3.disc).border(1.dp, Home3.GoldDeep, CircleShape),
            contentAlignment = Alignment.Center,
        ) { SpeakerMark(Modifier.size(size * 0.52f)) }
        else -> Box(
            Modifier.size(size).clip(RoundedCornerShape(size * 0.24f))
                .background(Brush.verticalGradient(listOf(com.teera.app.ui.theme.Winter.Navy, com.teera.app.ui.theme.Winter.Night)))
                .border(1.dp, com.teera.app.ui.theme.Winter.Ice.copy(alpha = 0.6f), RoundedCornerShape(size * 0.24f)),
            contentAlignment = Alignment.Center,
        ) { Text("⛄", fontSize = (size.value * 0.5f).sp) }
    }
}

/** A loudspeaker in the game's walnut ink, for the voices. */
@Composable
private fun SpeakerMark(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val ink = Home3.GoldInk
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.08f, w * 0.36f); lineTo(w * 0.3f, w * 0.36f); lineTo(w * 0.56f, w * 0.12f)
            lineTo(w * 0.56f, w * 0.88f); lineTo(w * 0.3f, w * 0.64f); lineTo(w * 0.08f, w * 0.64f); close()
        }
        drawPath(body, ink)
        listOf(0.18f, 0.32f).forEach { r ->
            drawArc(
                ink, -45f, 90f, false, Offset(w * (0.62f - r), w * (0.5f - r)), androidx.compose.ui.geometry.Size(w * r * 2, w * r * 2),
                style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.07f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
    }
}

/** How a tile of the store ends: its price, owned, in use, or how it is won. */
private sealed interface Tag {
    data class Price(val now: Int, val was: Int) : Tag
    data object Owned : Tag
    data object Using : Tag
    data class Earned(val how: String) : Tag
}

private fun tagOf(item: StoreItem): Tag {
    if (Shelf.inUse(item)) return Tag.Using
    if (Shelf.has(item.id)) return Tag.Owned
    if (!Store.forSale(item, Shelf.rules, Shelf.now())) {
        val frame = Frames.byId(item.id.removePrefix("frame:"))
        return Tag.Earned(Store.howToGet(item, Shelf.rules, Shelf.now()).ifEmpty { frame?.hint.orEmpty() }.ifEmpty { "مو متوفر هسه" })
    }
    return Tag.Price(Shelf.priceOf(item), Store.priceOf(item, Shelf.rules))
}

@Composable
private fun TagLine(tag: Tag, compact: Boolean) {
    when (tag) {
        is Tag.Price -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (tag.was > tag.now) Text("${tag.was}", color = Felt.Muted, fontSize = 11.sp, textDecoration = TextDecoration.LineThrough)
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Home3.gold).padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 2.dp),
            ) { CoinText("${tag.now} 🪙", color = Home3.GoldInk, fontSize = if (compact) 12.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
        Tag.Owned -> Text("✓ عندك", color = green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Tag.Using -> Text("تستخدمه هسه", color = Felt.GoldLit, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        is Tag.Earned -> Text(tag.how, color = Home3.Cream, fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 13.sp, maxLines = 2)
    }
}

/** One thing in a section's grid: its picture, its name, and its price or state. */
@Composable
private fun ItemTile(item: StoreItem, width: Dp, height: Dp) {
    val shape = RoundedCornerShape(16.dp)
    val tag = tagOf(item)
    Box(Modifier.size(width, height)) {
        Column(
            Modifier.fillMaxSize().goldCard(shape)
                .then(if (tag == Tag.Using) Modifier.border(2.dp, Felt.GoldLit, shape) else Modifier)
                .clickable { Shelf.offer = item }
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .testTag("store-${item.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            StoreThumb(item, (width * 0.6f).coerceAtMost(64.dp))
            Text(
                item.name, color = Felt.Parchment, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, lineHeight = 14.sp, maxLines = 2,
            )
            TagLine(tag, compact = true)
        }
        val left = Store.seasonDaysLeft(item, Shelf.rules, Shelf.now())
        if (left != null && tag !is Tag.Owned && tag != Tag.Using) {
            CornerChip(if (left == 1) "آخر يوم" else "باقي $left يوم", Modifier.align(Alignment.TopStart), Color(0xFFC0392B))
        } else if (item.fresh && tag !is Tag.Owned && tag != Tag.Using) {
            CornerChip("جديد", Modifier.align(Alignment.TopStart), Color(0xFFC0392B))
        }
        RarityChip(Store.rarityOf(item, Shelf.rules), Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp))
    }
}

/**
 * Item 31: «ثيمات المدن · قريباً» as a tile of the store's themes, drawn like every tile (the gold
 * card, the picture, the name, the line where a price goes), with the theme picker's lock on
 * the classic's walnut for its picture. Nothing to tap yet.
 */
@Composable
private fun CitiesSoonTile(soon: com.teera.core.ComingSoon, width: Dp, height: Dp) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.size(width, height).goldCard(shape)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag("store-cities-soon"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val size = (width * 0.6f).coerceAtMost(64.dp)
        Box(
            Modifier.size(size).clip(RoundedCornerShape(size * 0.24f))
                .background(Brush.verticalGradient(listOf(Color(0xFF4A2E16), Color(0xFF1E1309))))
                .border(1.dp, Felt.Brass.copy(alpha = 0.55f), RoundedCornerShape(size * 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                Icons.Rounded.Lock, contentDescription = null,
                tint = com.teera.app.ui.theme.Winter.Corner, modifier = Modifier.size(size * 0.44f),
            )
        }
        Text(
            soon.titleIn(Lang.current.code), color = Felt.Parchment, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, lineHeight = 14.sp, maxLines = 2,
        )
        Text(com.teera.core.ComingSoon.SOON, color = Home3.Cream, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** A small mark in a tile's corner: «جديد», or the days left in a season. */
@Composable
private fun CornerChip(text: String, modifier: Modifier, color: Color) {
    Box(
        modifier.offset(x = 6.dp, y = 6.dp).clip(RoundedCornerShape(50)).background(color).padding(horizontal = 6.dp, vertical = 1.dp),
    ) { Text(text, color = Felt.Parchment, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

/** «نادر» in lapis, «أسطوري» in gold; an ordinary thing carries no mark. */
@Composable
private fun RarityChip(rarity: Int, modifier: Modifier) {
    if (rarity <= 0) return
    val legendary = rarity >= 2
    Box(
        modifier.clip(RoundedCornerShape(50))
            .background(if (legendary) Home3.gold else Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F))))
            .border(1.dp, if (legendary) Color(0x80FFF8DD) else Color(0x804F86D6), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) { Text(Store.RARITY_NAMES[rarity.coerceIn(0, 2)], color = if (legendary) Home3.GoldInk else Felt.Parchment, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

/** «تذكرة اليوم»: play with strangers without limit until midnight, for the dinars the admin set. */
@Composable
private fun TicketCard(price: Int) {
    val shape = RoundedCornerShape(16.dp)
    val held = Shelf.hasTicket()
    Row(
        Modifier.fillMaxWidth().goldCard(shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag("store-ticket"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("🎟️", fontSize = 28.sp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("تذكرة اليوم", color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (held) Text("تذكرتك فعّالة لنص الليل", color = Felt.Muted, fontSize = 12.sp)
            else BoxWithConstraints {
                // A small phone leaves no room for the first line, so it splits in two whole parts.
                val lines = if (maxWidth < 150.dp) listOf("العب ويا ناس", "بلا حدود", "لحد نص الليل")
                else listOf("العب ويا ناس بلا حدود", "لحد نص الليل")
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    lines.forEach { Text(it, color = Felt.Muted, fontSize = 12.sp, maxLines = 1) }
                }
            }
        }
        if (held) Text("✓", color = green, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        else GoldSlab(Modifier.width(88.dp).height(42.dp).testTag("store-ticket-buy"), corner = 12.dp, onClick = { Shelf.ticket() }) {
            CoinText("$price\u00A0🪙", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** One set: its things, how many are here, and the prize for the last one. */
@Composable
private fun SetCard(set: com.teera.core.StoreSet) {
    val shape = RoundedCornerShape(16.dp)
    val items = set.items.mapNotNull { Store.item(it) }
    val have = items.count { Shelf.has(it.id) }
    val paid = Store.setDone(set.id) in Shelf.opened
    Column(
        Modifier.fillMaxWidth().goldCard(shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag("store-set-${set.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(set.name, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (paid) Text("✓ خذيت الجائزة", color = green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            else CoinText("الجائزة ${set.prize}\u00A0🪙", color = Felt.GoldLit, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { item ->
                val mine = Shelf.has(item.id)
                Box(Modifier.clickable { Shelf.offer = item }) {
                    Box(Modifier.alpha(if (mine) 1f else 0.45f)) { StoreThumb(item, 40.dp) }
                    if (mine) Text("✓", color = green, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd))
                }
            }
        }
        // On its own line, so the count never breaks on a narrow phone.
        Text("عندك $have من ${items.size}", color = Felt.Muted, fontSize = 12.sp, maxLines = 1)
    }
}

/** The day's deal: one thing at a lower price, the same for everybody today. */
@Composable
private fun DealCard(item: StoreItem) {
    val shape = RoundedCornerShape(18.dp)
    val tag = tagOf(item)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 96.dp).goldCard(shape).clickable { Shelf.offer = item }.padding(12.dp).testTag("store-deal"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StoreThumb(item, 64.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("عرض اليوم · ${StoreSection.nameOf(item.section)}", color = Felt.GoldLit, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(item.name, color = Felt.Parchment, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("خصم ${Shelf.rules.dealPercent}٪ لحد نص الليل", color = Felt.Muted, fontSize = 12.sp)
            TagLine(tag, compact = false)
        }
    }
}

/** «العب ويا ناس» as the store tells it: the free ones a day, then an ad or dinars. */
@Composable
private fun StrangersCard(free: Int, price: Int) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().goldCard(shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag("store-strangers")) {
        Text("العب ويا ناس 🌍", color = Felt.Parchment, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            when {
                price <= 0 -> "ببلاش دايماً"
                free == 1 -> "لعبة وحدة ببلاش كل يوم"
                else -> "$free لعبات ببلاش كل يوم"
            },
            color = Home3.Cream, fontSize = 13.sp,
        )
        if (price > 0) CoinText("وبعدها كل لعبة بإعلان أو بـ\u00A0$price\u00A0🪙", color = Home3.Cream, fontSize = 13.sp)
        Text("ويا الأصدقاء والبوتات ببلاش دايماً", color = Felt.Muted, fontSize = 12.sp)
    }
}

private const val FEATURED = "featured"
private const val SETS = "sets"

/** The section chips under the wallet line, sliding sideways where they do not fit. */
@Composable
private fun SectionChips(sections: List<String>, chosen: String, onPick: (String) -> Unit) {
    val scroll = rememberScrollState()
    val all = listOf(FEATURED) + (if (Store.setsOf(Shelf.rules).isNotEmpty()) listOf(SETS) else emptyList()) + sections
    // The chosen chip is brought into view (also when the store opens on a section from elsewhere).
    val seen = remember(all) { all.associateWith { androidx.compose.foundation.relocation.BringIntoViewRequester() } }
    androidx.compose.runtime.LaunchedEffect(chosen) { seen[chosen]?.bringIntoView() }
    Row(
        Modifier.fillMaxWidth()
            // The chips that do not fit fade at the edge, so the row reads as one that slides.
            .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val fade = 28.dp.toPx()
                if (scroll.value < scroll.maxValue) drawRect(
                    Brush.horizontalGradient(0f to Color.Transparent, fade / size.width to Color.Black),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
                if (scroll.value > 0) drawRect(
                    Brush.horizontalGradient(1f - fade / size.width to Color.Black, 1f to Color.Transparent),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            }
            .horizontalScroll(scroll).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        all.forEach { s ->
            val on = s == chosen
            Box(
                Modifier.then(seen[s]?.let { Modifier.bringIntoViewRequester(it) } ?: Modifier)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Home3.gold else Brush.verticalGradient(listOf(Color(0xFF4A2E16), Color(0xFF2E1C0C))))
                    .border(1.dp, if (on) Color(0x80FFF8DD) else Home3.GoldDeep, RoundedCornerShape(50))
                    .clickable { onPick(s) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
                    .testTag("store-section-$s"),
            ) {
                Text(
                    when (s) { FEATURED -> "المميز"; SETS -> "المجموعات"; else -> StoreSection.nameOf(s) },
                    color = if (on) Home3.GoldInk else Felt.Parchment, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                )
            }
        }
    }
}

/**
 * المتجر: the dinars, the sections, and in each one everything there is (bought, to buy, or
 * how it is won), paged sideways like every page of the game.
 */
@Composable
internal fun ShopPage(money: Money, quests: Quests, onLooks: () -> Unit, modifier: Modifier) {
    val rules = Shelf.rules
    val sections = StoreSection.ALL.filter { it !in rules.sectionsOff }
    var chosen by remember { mutableStateOf(Shelf.section.takeIf { it in sections || it == SETS } ?: FEATURED) }
    androidx.compose.runtime.LaunchedEffect(Unit) { Shelf.section = "" }
    val v = quests.view
    Column(modifier) {
        CoinText("دنانيرك: ${money.dinars ?: 0} 🪙", color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        SectionChips(sections, chosen) { chosen = it }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
            // Full width like every page of the game (title and chips line up); tiles a little larger on wide screens.
            val wide = maxWidth >= 600.dp
            val width = maxWidth
            val gap = 10.dp
            val cols = ((width + gap) / ((if (wide) 120.dp else 104.dp) + gap)).toInt().coerceIn(3, 7)
            val tileW = (width - gap * (cols - 1)) / cols
            val tileH = 150.dp
            val blocks = buildList<@Composable () -> Unit> {
                if (chosen == FEATURED) {
                    Store.dealOf(Shelf.today(), rules)?.let { deal -> add { DealCard(deal) } }
                    add { EarnCard(v = v, dinars = null, onEarn = quests.onEarn) }
                    add { StrangersCard(money.config.economy.freeMatchesPerDay, money.config.economy.matchPrice) }
                    if (rules.dayTicketPrice > 0 && money.config.economy.matchPrice > 0) add { TicketCard(rules.dayTicketPrice) }
                    if (v != null) add { FreezeCard(v, quests.onFreeze) }
                    if (money.config.purchasesOn) {
                        add { ShopHeading("بفلوس حقيقية", "من خلال Google Play أو App Store") }
                        add { ShopRow("1,000 دينار", "تفتح بيها كل شي بالمتجر", money.prices[com.teera.core.Products.DINARS_SMALL], "buy-small") { money.onBuy(com.teera.core.Products.DINARS_SMALL) } }
                        add { ShopRow("5,000 دينار", "الأوفر", money.prices[com.teera.core.Products.DINARS_BIG], "buy-big") { money.onBuy(com.teera.core.Products.DINARS_BIG) } }
                        add {
                            if (money.noAds) Text("✓ اشتريت «بلا إعلانات»", color = green, fontSize = 15.sp)
                            else ShopRow("بلا إعلانات", "ماكو إعلانات بين الگيمات، للأبد", money.prices[com.teera.core.Products.NO_ADS], "buy-noads") { money.onBuy(com.teera.core.Products.NO_ADS) }
                        }
                    }
                } else if (chosen == SETS) {
                    add { ShopHeading("المجموعات", "كمّل المجموعة وخذ جائزتها مرة وحدة") }
                    Store.setsOf(rules).forEach { set -> add { SetCard(set) } }
                } else {
                    val items = Store.CATALOG.filter { it.section == chosen && it.id !in rules.off }
                        .filter { it.section != StoreSection.FRAMES || HouseAdsNow.features.frames }
                        .filter { it.section != StoreSection.STICKERS || HouseAdsNow.features.stickers }
                    add { ShopHeading(StoreSection.nameOf(chosen), sectionLine(chosen, items)) }
                    val tiles = items.map<StoreItem, @Composable () -> Unit> { item -> { ItemTile(item, tileW, tileH) } }.toMutableList()
                    // Item 31: the city themes on their way, as the themes' last tile.
                    val soon = money.config.cityThemes
                    if (chosen == StoreSection.THEMES && soon.on) tiles.add { CitiesSoonTile(soon, tileW, tileH) }
                    tiles.chunked(cols).forEach { row ->
                        add {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { it() }
                            }
                        }
                    }
                }
            }
            // A new page of blocks for each section, starting at its first.
            androidx.compose.runtime.key(chosen) { PagedColumn(Modifier.width(width).fillMaxHeight(), blocks, gap = gap) }
        }
    }
}

private fun sectionLine(section: String, items: List<StoreItem>): String {
    val have = items.count { Shelf.has(it.id) }
    val words = when (section) {
        StoreSection.FRAMES -> "حول صورتك، يشوفوه الكل على كرسيك"
        StoreSection.FELTS -> "لون قماش طاولتك"
        StoreSection.BONES -> "شكل بولاتك"
        StoreSection.AVATARS -> "صورتك على كرسيك وبالترتيب"
        StoreSection.VOICES -> "أصوات تسمعها الطاولة كلها"
        StoreSection.STICKERS -> "ستيكرات تطلع فوق كرسيك"
        else -> "شكل اللعبة كلها"
    }
    return "$words · عندك $have من ${items.size}"
}

@Composable
private fun ShopHeading(title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(title, color = Felt.Parchment, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(sub, color = Felt.Muted, fontSize = 12.sp)
    }
}

/**
 * The buy card, over whatever screen is showing: the thing big, what it is, and buy (or use,
 * or listen); too few dinars offers an ad to earn them. Opened from the store or from a locked
 * voice, sticker, picture, felt or bones wherever they are tapped.
 */
@Composable
fun StoreOffer() {
    val item = Shelf.offer ?: return
    com.teera.app.BackPress(true) { Shelf.offer = null }
    val tag = tagOf(item)
    val dinars = ProfileNow.dinars ?: 0
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) { Shelf.offer = null }
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 380.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(shopBack)
                .border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp)
                .testTag("store-offer"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StoreThumb(item, 112.dp)
            Text(item.name, color = Felt.GoldLit, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            val rarity = Store.rarityOf(item, Shelf.rules)
            Text(StoreSection.nameOf(item.section) + if (rarity > 0) " · " + Store.RARITY_NAMES[rarity] else "", color = Felt.Muted, fontSize = 13.sp)
            Store.seasonDaysLeft(item, Shelf.rules, Shelf.now())?.let { left ->
                Text(if (left == 1) "آخر يوم بموسم ${Store.seasonOf(item, Shelf.rules)?.name.orEmpty()}" else "يتباع بموسم ${Store.seasonOf(item, Shelf.rules)?.name.orEmpty()} بس، باقي $left يوم", color = Home3.Cream, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            val emote = emoteOf(item)
            if (emote != null && item.section == StoreSection.VOICES) {
                OfferButton("🔊 اسمعه", primary = false, tag = "store-hear") { Shelf.hear(emote) }
            }
            when (tag) {
                is Tag.Price -> {
                    if (tag.was > tag.now) Text("عرض اليوم: بدل ${tag.was}", color = Felt.Muted, fontSize = 12.sp)
                    if (dinars >= tag.now) {
                        OfferButton("اشتريه بـ ${tag.now} 🪙", primary = true, tag = "store-buy") { Shelf.buy(item); Shelf.offer = null }
                    } else {
                        CoinText("عندك $dinars 🪙 ويحتاج ${tag.now}", color = Felt.Parchment, fontSize = 14.sp, textAlign = TextAlign.Center)
                        OfferButton("🎬 اتفرج إعلان واربح دنانير", primary = true, tag = "store-earn") { Shelf.offer = null; Shelf.earn() }
                    }
                }
                Tag.Owned -> {
                    Text("✓ عندك", color = green, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    useOf(item)?.let { use -> OfferButton("استخدمه", primary = true, tag = "store-use") { use(); Shelf.offer = null } }
                }
                Tag.Using -> Text("تستخدمه هسه", color = Felt.GoldLit, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                is Tag.Earned -> Text("تنفتح من: ${tag.how}", color = Home3.Cream, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
            if (Shelf.rules.giftsOn && item.section != StoreSection.FRAMES && Store.forSale(item, Shelf.rules, Shelf.now()) && Shelf.friends.isNotEmpty()) {
                OfferButton("🎁 هدّيه لصديق", primary = false, tag = "store-gift") { Shelf.giftFor = item; Shelf.offer = null }
            }
            Text("سكّر", color = Felt.Muted, fontSize = 13.sp, modifier = Modifier.clickable { Shelf.offer = null }.padding(4.dp).testTag("store-close"))
        }
    }
}

/** «هدّيه لصديق»: the friends to give [Shelf.giftFor] to, paid from this player's dinars. */
@Composable
fun GiftPicker() {
    val item = Shelf.giftFor ?: return
    com.teera.app.BackPress(true) { Shelf.giftFor = null }
    val price = Shelf.priceOf(item)
    val dinars = ProfileNow.dinars ?: 0
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) { Shelf.giftFor = null }
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 380.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(shopBack)
                .border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp)
                .testTag("store-gift-picker"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StoreThumb(item, 64.dp)
            Text("تهدي «${item.name}» لمنو؟", color = Felt.GoldLit, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            CoinText("من دنانيرك: ${price}\u00A0🪙 · عندك ${dinars}\u00A0🪙", color = Felt.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            // A few friends at a time, sideways like every list of the game.
            PagedList(Shelf.friends, rowHeight = 48.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) { (id, name) ->
                Row(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                    if (dinars >= price) {
                        GoldSlab(Modifier.width(72.dp).height(34.dp).testTag("store-gift-$id"), corner = 10.dp, onClick = { Shelf.gift(item, id); Shelf.giftFor = null }) {
                            Text("دزّها", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (dinars < price) OfferButton("🎬 اتفرج إعلان واربح دنانير", primary = true, tag = "store-gift-earn") { Shelf.giftFor = null; Shelf.earn() }
            Text("سكّر", color = Felt.Muted, fontSize = 13.sp, modifier = Modifier.clickable { Shelf.giftFor = null }.padding(4.dp))
        }
    }
}

/** What «استخدمه» does for a thing one owns: lay the felt, take the bones, the picture, the frame. */
private fun useOf(item: StoreItem): (() -> Unit)? = when (item.section) {
    StoreSection.FELTS -> feltOf(item)?.let { { Shelf.useFelt(it) } }
    StoreSection.BONES -> bonesOf(item)?.let { { Shelf.useBones(it) } }
    StoreSection.AVATARS -> item.id.removePrefix("avatar:").toIntOrNull()?.let { { Shelf.useAvatar(it) } }
    StoreSection.FRAMES -> { { ProfileNow.wear(item.id.removePrefix("frame:")) } }
    StoreSection.THEMES -> { { Shelf.useTheme(item.id) } }
    else -> null
}

@Composable
private fun OfferButton(text: String, primary: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .background(if (primary) Brush.verticalGradient(listOf(Color(0xFFF0D79A), Color(0xFFD9B166), Color(0xFFA67C2E))) else Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x22FFFFFF))))
            .clickable(onClick = onClick).padding(vertical = 12.dp).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { CoinText(text, color = if (primary) Felt.Ink else Felt.Parchment, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

/** A small lock over something not opened yet (a voice, a sticker, a picture, a felt). */
@Composable
internal fun LockMark(modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color(0xE6120B05)).border(1.dp, Felt.Brass, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.62f)) {
            val w = size.toPx() * 0.62f
            drawRoundRect(Felt.Brass, Offset(w * 0.18f, w * 0.44f), androidx.compose.ui.geometry.Size(w * 0.64f, w * 0.5f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f))
            drawArc(
                Felt.Brass, 180f, 180f, false, Offset(w * 0.3f, w * 0.12f), androidx.compose.ui.geometry.Size(w * 0.4f, w * 0.64f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.12f),
            )
        }
    }
}
