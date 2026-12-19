package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Looks

/**
 * The colours of the 3.0 table (design3/WinterTable.dc.html): a metal rail round the
 * scores, the table and the tray, a dark panel inside each, and gold on top. Winter keeps
 * the mockup's silver and ice; the classic café has brass over walnut in their place.
 */
internal class TableLook(
    val screen: List<Color>,
    val rail: List<Color>,
    val railShade: Color,
    val inner: List<Color>,
    val ledge: List<Color>,
    val button: List<Color>,
) {
    companion object {
        private val WINTER = TableLook(
            screen = listOf(Color(0xFF1A2C4A), Color(0xFF0B1830)),
            rail = listOf(Color(0xFFF4F8FF), Color(0xFFB9CCE6), Color(0xFF6F8DB8), Color(0xFF3A557F), Color(0xFF22385A)),
            railShade = Color(0xFF162842),
            inner = listOf(Color(0xFF0F2747), Color(0xFF081831)),
            ledge = listOf(Color(0xFFE8F0FB), Color(0xFF9DB4D4), Color(0xFF4E6B96)),
            button = listOf(Color(0xFF1E4A86), Color(0xFF0A1E3C)),
        )
        private val CLASSIC = TableLook(
            screen = listOf(Color(0xFF3A2414), Color(0xFF140B05)),
            rail = listOf(Color(0xFFFFF0C2), Color(0xFFE2BE72), Color(0xFFA67C2E), Color(0xFF6B4518), Color(0xFF3E2610)),
            railShade = Color(0xFF2A1808),
            inner = listOf(Color(0xFF3A2414), Color(0xFF1C1009)),
            ledge = listOf(Color(0xFFFFF0C2), Color(0xFFC99A45), Color(0xFF7A5320)),
            button = listOf(Color(0xFF4A2E18), Color(0xFF22140A)),
        )

        fun current(): TableLook = if (Looks.winter) WINTER else CLASSIC
    }
}

/** Gold of the medallion and the hairlines, the same in both looks. */
internal val TableGold = Color(0xFFC9A24E)
private val GoldRing = listOf(Color(0xFFFFF0C2), Color(0xFFC99A45), Color(0xFFFFF8DD), Color(0xFFA67C2E), Color(0xFFFFF0C2))

/** The metal rail: shadow under it, light along its top edge, darker at the foot. */
internal fun Modifier.railed(look: TableLook, shape: Shape): Modifier = this
    .shadow(14.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
    .clip(shape)
    .background(Brush.verticalGradient(look.rail))
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.Transparent, look.railShade.copy(alpha = 0.6f))), shape)

/** A railed panel: [rail] thick, with the dark panel and its gold hairline inside. */
@Composable
internal fun RailedPanel(
    look: TableLook,
    radius: Dp,
    rail: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val outer = RoundedCornerShape(radius)
    val inner = RoundedCornerShape((radius - rail).coerceAtLeast(4.dp))
    Box(modifier.railed(look, outer).padding(rail)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(inner)
                .background(Brush.verticalGradient(look.inner))
                .border(1.dp, TableGold, inner),
            content = content,
        )
    }
}

/** What the match is played to, in gold and lapis, centred over the scoreboard. */
@Composable
internal fun TableMedallion(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(72.dp)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.sweepGradient(GoldRing))
            .padding(4.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF1E4A86), Color(0xFF0A1E3C)))),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, color = Color(0xFFE8D3A0), fontSize = 10.sp, lineHeight = 11.sp)
            Text(value, color = Color(0xFFFFE9A8), fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** «گيم N», the gold pill hanging under the medallion. */
@Composable
internal fun GamePill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .widthIn(min = 64.dp)
            .shadow(3.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFC99A45))))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color(0xFF2E1C0C), fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** The turn pill at the head of the tray: gold when it is this player's move. */
@Composable
internal fun TurnPill(text: String, lit: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .shadow(if (lit) 6.dp else 0.dp, shape)
            .clip(shape)
            .background(
                if (lit) Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE2BE72), Color(0xFFC99A45)))
                else Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.35f))),
            )
            .border(1.dp, if (lit) Color(0xFFA67C2E) else TableGold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
            if (lit) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF8E2A2A)))
                androidx.compose.foundation.layout.Spacer(Modifier.size(7.dp))
            }
            Text(
                text,
                color = if (lit) Color(0xFF2E1C0C) else Color(0xFFE8D3A0),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}
