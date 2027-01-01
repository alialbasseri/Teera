package com.teera.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt

/**
 * Who you are at the table: your name, and the picture your friends see on your seat -
 * one of the drawn ones, or a photo of your own.
 */
@Composable
fun ProfileScreen(
    name: String,
    avatar: String,
    photo: ImageBitmap?,
    onName: (String) -> Unit,
    onPreset: (Int) -> Unit,
    onPickPhoto: () -> Unit,
    onClose: () -> Unit,
    myCode: String = "",
    record: com.teera.core.PlayerRecord? = null,
    recordLoading: Boolean = false,
    recordKept: Boolean = true,
    onOpenMatch: (String, Int) -> Unit = { _, _ -> },
    onRanking: () -> Unit = {},
    onFelt: (com.teera.app.ui.theme.FeltStyle) -> Unit = {},
    onBones: (com.teera.app.ui.theme.BoneStyle) -> Unit = {},
    reminders: Boolean = true,
    onReminders: (Boolean) -> Unit = {},
    /** Which notifications come, in which hours, how many a day. */
    notify: com.teera.core.NotifyPrefs = com.teera.core.NotifyPrefs(),
    onNotify: (com.teera.core.NotifyPrefs) -> Unit = {},
    /** «جرّب إشعار»: only where this device can get notifications. */
    onTestPush: (() -> Unit)? = null,
    /** The email this player is kept under, if any; saving it, or signing in to another. */
    accountEmail: String? = null,
    accountBusy: Boolean = false,
    onSaveAccount: (email: String, password: String) -> Unit = { _, _ -> },
    onSignIn: (email: String, password: String) -> Unit = { _, _ -> },
    /** Signing in with Google or Facebook; null where this device cannot offer it. */
    onGoogle: (() -> Unit)? = null,
    onFacebook: (() -> Unit)? = null,
    /** Sign in with Apple: on the iPhone only. */
    onApple: (() -> Unit)? = null,
    /** «حذف الحساب»: null where there is no internet server to delete it from. */
    onDeleteAccount: (() -> Unit)? = null,
    deleting: Boolean = false,
    /** Google's ads consent form again; only where the law wants it. */
    onAdPrivacy: (() -> Unit)? = null,
) {
    var askDelete by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // «غيّر اسمك»: the new name is checked before it is kept (NameBox.kt).
    var renaming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(NameDesk.draft.isNotEmpty()) }
    if (renaming) RenameDialog(name, onClose = { renaming = false })
    if (askDelete) DeleteAccountDialog(onDelete = { onDeleteAccount?.invoke() }, onClose = { askDelete = false })
    WalnutRoom {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp)) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = Felt.Brass)
                }
            }
            // A short phone (Ali's Realme) gets a smaller title and picture, so «سجلّي» stays on the
            // first page with the name (item 20).
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val short = maxHeight < 700.dp
            PagedColumn(
                Modifier.fillMaxSize().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                blocks = listOf<@androidx.compose.runtime.Composable () -> Unit>(
                    {
                    Text("بروفايلك", color = Felt.Brass, fontSize = if (short) 36.sp else 44.sp, style = MaterialTheme.typography.displayLarge)
                    },
                    {
                    Spacer(Modifier.height(10.dp))
                    },
                    {
                    Box(
                        Modifier.size(if (short) 96.dp else 128.dp).clip(CircleShape).border(2.dp, Felt.Brass, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Avatar(avatar, name, if (short) 96.dp else 128.dp, photo) }
                    },
                    {
                    if (myCode.isNotEmpty()) {
                        Text("رمزك: $myCode", color = Felt.Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    }
                    },
                    {
                    // The public profile: what others see, the frames and the training cups (points 5, 10, 18).
                    // A card of its own, not a small line (review item 12: Ali could not find it).
                    if (myCode.isNotEmpty() && (HouseAdsNow.features.frames || HouseAdsNow.features.likes)) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Felt.Brass.copy(alpha = 0.14f))
                                .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .clickable { ProfileNow.show("") }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("open-public-profile"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("بروفايلك العام", color = Felt.GoldLit, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "مثل ما يشوفه الكل: أرقامك، كؤوسك، إطارك، ومشاركته بصورة",
                                    color = Felt.Muted, style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Text("افتح ‹", color = Felt.Brass, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    },
                    {
                    Spacer(Modifier.height(12.dp))
                    },
                    {
                    // Tapping the name opens «غيّر اسمك», where it is checked: one name, one player (NameBox.kt).
                    Box(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("اسمك") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Felt.Brass,
                                unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
                                focusedLabelColor = Felt.Brass,
                                unfocusedLabelColor = Felt.Muted,
                                focusedTextColor = Felt.Parchment,
                                unfocusedTextColor = Felt.Parchment,
                                cursorColor = Felt.Brass,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("profile-name"),
                        )
                        Box(Modifier.matchParentSize().clickable { renaming = true })
                    }
                    },
                    {
                    Spacer(Modifier.height(14.dp))
                    },
                    {
                    RecordCard(record, recordLoading, recordKept, onOpenMatch = onOpenMatch, onRanking = onRanking, withRecent = false)
                    },
                    {
                    // The latest matches in their own card, so «سجلّي» itself keeps its place on the first page.
                    RecentMatchesCard(record, onOpenMatch = onOpenMatch)
                    },
                    {
                    // «تحليل لعبك» (opened with dinars) and «شهرك بطيرة» (free), from the admin's switches.
                    if (myCode.isNotEmpty() && (HouseAdsNow.features.insight || HouseAdsNow.features.monthCard)) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .clickable { InsightNow.show() }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("open-insight"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(if (HouseAdsNow.features.insight) "تحليل لعبك" else "شهرك بطيرة", color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (HouseAdsNow.features.insight) if (HouseAdsNow.features.monthCard) "مهاراتك وأسلوبك، وبطاقة شهرك" else "مهاراتك، أسلوبك، وشلون تتحسن"
                                    else "بطاقة شهرك تشاركها",
                                    // Two lines at most, whole, rather than one cut with «…» (alignment round, Dec 27).
                                    color = Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 2,
                                )
                            }
                            Text("افتح ‹", color = Felt.Brass, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    },
                    {
                    Spacer(Modifier.height(18.dp))
                    },
                    {
                    Text("اختار صورتك", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
                    },
                    {
                    Spacer(Modifier.height(10.dp))
                    },
                    *avatarRows(avatar, onPreset),
                    {
                    BrassButton(
                        if (avatar == "photo") "غيّر صورتك من الاستوديو" else "حط صورتك من الاستوديو",
                        onPickPhoto,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    },
                    {
                    Text(
                        "صورتك تطلع لجماعتك على كرسيك بالطاولة",
                        color = Felt.Muted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    },
                    {
                    Spacer(Modifier.height(18.dp))
                    },
                    *looksBlocks(onFelt, onBones),
                    {
                    Spacer(Modifier.height(14.dp))
                    },
                    {
                    // Notifications: kinds, hours of the day and a day's cap, all the player's.
                    var notifyOpen by remember { mutableStateOf(false) }
                    // The player's own hours, or the admin page's default until they set theirs.
                    val hours = notify.withDefault(NotifyNow.adminDefault)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable { notifyOpen = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("reminders"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("الإشعارات 🔔", color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
                            Text(NotifySummary(hours), color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text("اضبطها ‹", color = Felt.Brass, style = MaterialTheme.typography.labelLarge)
                    }
                    if (notifyOpen) NotifyDialog(hours, onNotify, onClose = { notifyOpen = false }, onTest = onTestPush)
                    },
                    {
                    Spacer(Modifier.height(10.dp))
                    },
                    {
                    // The game's language (item 24): Arabic, Kurdish Sorani and Badini, English.
                    LanguageSettingRow()
                    },
                    {
                    Spacer(Modifier.height(14.dp))
                    },
                    {
                    // Item 17: full screen, on the computer, the browser and Android; kept for next time.
                    if (com.teera.app.FullScreen.supported) {
                        FullScreenSetting()
                        Spacer(Modifier.height(14.dp))
                    }
                    },
                    {
                    AccountBox(accountEmail, accountBusy, onSaveAccount, onSignIn, onGoogle, onFacebook, onApple)
                    },
                    {
                    // «تابع طيرة»: the game's own pages, set from the admin page (item 30); nothing while none is on.
                    if (SocialNow.social.shown().isNotEmpty()) SocialCard(Modifier.padding(top = 14.dp))
                    },
                    {
                    Spacer(Modifier.height(18.dp))
                    },
                    {
                    GoldButton("تمام", onClose)
                    },
                    {
                    onDeleteAccount?.let {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            if (deleting) "دا ينحذف…" else "حذف الحساب",
                            color = Color(0xFFFF8A75),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !deleting) { askDelete = true }
                                .padding(8.dp)
                                .testTag("ask-delete-account"),
                        )
                    }
                    onAdPrivacy?.let { open ->
                        Text(
                            "خيارات خصوصية الإعلانات",
                            color = Felt.Muted,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = open).padding(8.dp).testTag("ad-privacy"),
                        )
                    }
                    },
                    {
                    Spacer(Modifier.height(24.dp))
                    },
                ),
            )
            }
        }
    }
}

/**
 * The drawn pictures, four to a row, each row a block of the paged profile. One not opened
 * yet (item 10, the store) shows its lock; a tap opens its buy card instead of choosing it.
 */
private fun avatarRows(avatar: String, onPreset: (Int) -> Unit): Array<@Composable () -> Unit> =
    PRESET_AVATARS.indices.chunked(4).map { row ->
        @Composable {
            // Four to a row on every phone: the circles shrink on a narrow one rather than squeeze the last.
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val side = minOf(66.dp, (maxWidth - 36.dp) / 4)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                row.forEach { index ->
                    val chosen = avatar == "p:$index"
                    val mine = Shelf.hasAvatar(index)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(side)) {
                        Box(
                            Modifier
                                .size(side)
                                .clip(CircleShape)
                                .border(if (chosen) 3.dp else 1.dp, if (chosen) Felt.GoldLit else Felt.Brass.copy(alpha = 0.5f), CircleShape)
                                .clickable { if (mine) onPreset(index) else Shelf.ask(com.teera.core.Store.avatarId(index)) }
                                .testTag("avatar-$index"),
                        ) {
                            PresetAvatar(index, Modifier.size(side).alpha(if (mine) 1f else 0.5f))
                            if (!mine) LockMark(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), size = 18.dp)
                        }
                        Text(
                            PRESET_AVATARS[index],
                            color = if (chosen) Felt.GoldLit else Felt.Muted,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
            }
        }
    }.toTypedArray()

/**
 * The felt and the bones, as this phone likes them: a small table shows the pick, then the
 * felts and the bones in rows, each row its own block. Locked ones open their buy card.
 */
private fun looksBlocks(
    onFelt: (com.teera.app.ui.theme.FeltStyle) -> Unit,
    onBones: (com.teera.app.ui.theme.BoneStyle) -> Unit,
): Array<@Composable () -> Unit> {
    val looks = com.teera.app.ui.theme.Looks
    val head: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Text("شكل الطاولة", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            // The pick, as it will look: a patch of felt with three bones on it.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Felt.TableLight, Felt.Table, Felt.Deep)))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DominoTile(com.teera.core.Domino.of(6, 3), Modifier.size(64.dp, 32.dp), vertical = false)
                    DominoTile(com.teera.core.Domino.of(5, 5), Modifier.size(32.dp, 64.dp))
                    DominoTile(null, Modifier.size(32.dp, 64.dp), faceUp = false)
                }
            }
        }
    }
    val felts = com.teera.app.ui.theme.FeltStyle.entries.chunked(5).mapIndexed { i, row ->
        @Composable {
            Column(Modifier.fillMaxWidth()) {
                if (i == 0) Text("القماش", color = Felt.Muted, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    row.forEach { style ->
                        val chosen = looks.felt == style
                        val mine = Shelf.hasFelt(style)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(46.dp)) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(style.table)
                                    .border(if (chosen) 3.dp else 1.dp, if (chosen) Felt.GoldLit else Felt.Brass.copy(alpha = 0.5f), CircleShape)
                                    .clickable { if (mine) onFelt(style) else Shelf.ask(com.teera.core.Store.feltId(style.name)) }
                                    .testTag("felt-${style.name}"),
                                contentAlignment = Alignment.Center,
                            ) { if (!mine) LockMark(size = 18.dp) }
                            Text(style.label, color = if (chosen) Felt.GoldLit else Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    val bones = com.teera.app.ui.theme.BoneStyle.entries.chunked(4).mapIndexed { i, row ->
        @Composable {
            Column(Modifier.fillMaxWidth()) {
                if (i == 0) Text("البولات", color = Felt.Muted, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    row.forEach { style ->
                        val chosen = looks.bones == style
                        val mine = Shelf.hasBones(style)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
                            Box(
                                Modifier
                                    .size(width = 30.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(style.face)
                                    .border(if (chosen) 3.dp else 1.dp, if (chosen) Felt.GoldLit else style.edge, RoundedCornerShape(6.dp))
                                    .clickable { if (mine) onBones(style) else Shelf.ask(com.teera.core.Store.boneId(style.name)) }
                                    .testTag("bones-${style.name}"),
                                contentAlignment = Alignment.Center,
                            ) { if (!mine) LockMark(size = 18.dp) }
                            Text(style.label, color = if (chosen) Felt.GoldLit else Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    return (listOf(head) + felts + bones).toTypedArray()
}

/**
 * Keep this player under an email and a password, to find them again on any phone,
 * iPhone, computer or browser; or sign in to one kept already.
 */
@Composable
private fun AccountBox(
    email: String?,
    busy: Boolean,
    onSave: (String, String) -> Unit,
    onSignIn: (String, String) -> Unit,
    onGoogle: (() -> Unit)?,
    onFacebook: (() -> Unit)?,
    onApple: (() -> Unit)? = null,
) {
    var signingIn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var typedEmail by androidx.compose.runtime.remember(email) { androidx.compose.runtime.mutableStateOf(email.orEmpty()) }
    var password by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        Text(if (signingIn) "ادخل لحسابك" else "حسابك", color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
        Text(
            when {
                signingIn -> "يرجعلك اسمك وسجلّك وترتيبك وكؤوسك على هذا الجهاز"
                email != null -> "محفوظ على $email: ادخل بيه من أي جهاز"
                else -> "احفظ حسابك بإيميل ورمز، حتى إذا بدلت التليفون أو لعبت من الكمبيوتر يرجعلك كلشي"
            },
            color = Felt.Muted,
            style = MaterialTheme.typography.labelSmall,
        )
        onApple?.let { go ->
            SocialButton("ادخل بـ Apple", Color.Black, Color.White, "account-apple", busy, go, Modifier.fillMaxWidth())
        }
        if (onGoogle != null || onFacebook != null || onApple != null) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                onGoogle?.let { go ->
                    SocialButton("ادخل بـ Google", Color.White, Color(0xFF1F1F1F), "account-google", busy, go, Modifier.weight(1f))
                }
                onFacebook?.let { go ->
                    SocialButton("ادخل بـ Facebook", Color(0xFF1877F2), Color.White, "account-facebook", busy, go, Modifier.weight(1f))
                }
            }
            Text("أو بإيميل ورمز:", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        androidx.compose.material3.OutlinedTextField(
            value = typedEmail,
            onValueChange = { typedEmail = it.take(120) },
            label = { Text("الإيميل") },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email),
            modifier = Modifier.fillMaxWidth().testTag("account-email"),
        )
        androidx.compose.material3.OutlinedTextField(
            value = password,
            onValueChange = { password = it.take(64) },
            label = { Text("الرمز (6 حروف أو أكثر)") },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("account-password"),
        )
        val ready = !busy && typedEmail.contains('@') && password.length >= 6
        BrassButton(
            when {
                busy -> "لحظة…"
                signingIn -> "ادخل"
                email != null -> "غيّر الرمز"
                else -> "احفظ حسابي"
            },
            { if (ready) { if (signingIn) onSignIn(typedEmail, password) else onSave(typedEmail, password); password = "" } },
            modifier = Modifier.fillMaxWidth().testTag("account-go"),
        )
        Text(
            if (signingIn) "ما عندك حساب؟ احفظ هذا" else "عندك حساب من جهاز ثاني؟ ادخل بيه",
            color = Felt.Brass,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { signingIn = !signingIn }.padding(6.dp).testTag("account-switch"),
        )
    }
}

@Composable
private fun SocialButton(text: String, fill: Color, ink: Color, tag: String, busy: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(fill)
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
