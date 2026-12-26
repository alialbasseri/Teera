package com.teera.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt

/**
 * Over everything: the language picker, on the very first open (nothing saved yet) and
 * when opened again from the profile page. Drawn once in each app's root, by the profile layer.
 */
@Composable
fun LanguageLayer(modifier: Modifier = Modifier) {
    if (Lang.chosen && !Lang.picking) return
    Box(modifier.fillMaxSize()) { LanguagePicker(first = !Lang.chosen) }
}

/** The four languages, each written in itself; one tap picks it and the game changes at once. */
@Composable
fun LanguagePicker(first: Boolean) {
    // The picker reads the same in every language, so its own rows never move.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        WalnutRoom(Modifier.testTag("languagePicker").clickable(enabled = false) {}) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
                val short = maxHeight < 620.dp
                val tall = maxHeight
                Column(
                    Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (short) 8.dp else 12.dp),
                ) {
                    if (!short) RosetteMedallion(if (tall < 760.dp) 96.dp else 124.dp)
                    GoldLogo(if (short) 40.sp else 52.sp)
                    // "Choose your language" in all four, Arabic first: the player may read only one.
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = if (short) 2.dp else 6.dp)) {
                        androidx.compose.material3.Text("اختار لغتك  ·  زمانەکەت هەڵبژێرە", color = Home3.Cream, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        androidx.compose.material3.Text("Choose your language", color = Home3.Cream, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                    Language.entries.forEach { language ->
                        LanguageRow(language, selected = language == Lang.current, height = if (short) 52.dp else 58.dp) { Lang.set(language) }
                    }
                    if (!first) {
                        Spacer(Modifier.height(2.dp))
                        androidx.compose.material3.Text(
                            pick("رجوع", "گەڕانەوە", "زڤڕین", "Back"),
                            color = Felt.Brass,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { Lang.picking = false }.padding(horizontal = 18.dp, vertical = 8.dp).testTag("languageBack"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(language: Language, selected: Boolean, height: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val words = @Composable {
        androidx.compose.material3.Text(
            language.native,
            color = if (selected) Home3.GoldInk else Felt.Parchment,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
            textAlign = TextAlign.Center,
        )
    }
    if (selected) {
        GoldSlab(Modifier.fillMaxWidth().height(height).testTag("lang-${language.code}"), corner = 16.dp, onClick = onClick) { words() }
    } else {
        Box(
            Modifier.fillMaxWidth().height(height).padding(bottom = 5.dp)
                .goldCard(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .testTag("lang-${language.code}"),
            contentAlignment = Alignment.Center,
        ) { words() }
    }
}


/** The profile page's row: the language now, and the way to change it. */
@Composable
fun LanguageSettingRow(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable { Lang.picking = true }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("language"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("اللغة 🌐", color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
            androidx.compose.material3.Text(Lang.current.native, color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        Text("غيّرها ‹", color = Felt.Brass, style = MaterialTheme.typography.labelLarge)
    }
}

