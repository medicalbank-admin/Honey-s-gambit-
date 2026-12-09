package com.honeysgambit.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Chess.com-inspired player strip. Captured-piece glyphs are display placeholders;
 * connect them to the captured-piece list from the chess engine when available.
 */
@Composable
fun PlayerCard(
    name: String,
    initials: String,
    clock: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
    rating: Int? = null,
    countryFlag: String = "🇵🇰",
    capturedPieces: String = "♟ ♞ ♝",
    materialAdvantage: Int = 0
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFE8A34A), Color(0xFFC79A96)))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                initials.take(2).uppercase(),
                color = Color(0xFF2C1E16),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(Modifier.width(9.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (rating != null) "$name ($rating)" else name,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(countryFlag, fontSize = 12.sp, lineHeight = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    capturedPieces,
                    color = Color.White.copy(alpha = .94f),
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                )
                if (materialAdvantage > 0) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "+$materialAdvantage",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) Color(0xFF292929) else Color(0xFF1E1E1E))
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = "Chess clock",
                tint = Color.White.copy(alpha = .8f),
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "%d:%02d".format(clock / 60, clock % 60),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
            )
        }
    }
}
