package com.honeysgambit.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val ChessGreen = Color(0xFF81B64C)
private val DialogInk = Color(0xFF202020)
private val DialogMuted = Color(0xFF777777)

@Composable
fun GameOverDialog(
    heading: String,
    result: String,
    onRematch: () -> Unit,
    onNewFiveMinute: () -> Unit,
    onReturnToDashboard: () -> Unit,
    moveHistory: List<String>
) {
    val showReview = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val showPremiumInfo = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Dialog(
        onDismissRequest = onReturnToDashboard,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 690.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp)) {
                    IconButton(
                        onClick = onReturnToDashboard,
                        modifier = Modifier.align(Alignment.TopEnd).size(34.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = DialogMuted)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 22.dp, end = 28.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            heading,
                            color = DialogInk,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            result,
                            color = DialogMuted,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE8E8E8))

                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("New Blitz Rating", color = DialogMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(3.dp))
                    Text("650", color = DialogInk, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Button(
                        onClick = { showReview.value = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChessGreen, contentColor = Color.White)
                    ) {
                        Text("Game Review", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(
                            onClick = onRematch,
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEAEAEA), contentColor = DialogInk)
                        ) { Text("Rematch", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = onNewFiveMinute,
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEAEAEA), contentColor = DialogInk)
                        ) { Text("New 5 min", fontWeight = FontWeight.Bold) }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF2196F3)).padding(17.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        "Go Premium. Get Better.",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "Premium features are in development. Secure subscription options will appear here once Google Play Billing is configured.",
                        color = Color.White,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showPremiumInfo.value = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEAF5FF),
                            contentColor = Color(0xFF15558A)
                        )
                    ) {
                        Text("Explore Premium", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (showReview.value) GameReviewDialog(moveHistory) { showReview.value = false }
    if (showPremiumInfo.value) PremiumSetupNotice { showPremiumInfo.value = false }
}

@Composable
private fun GameReviewDialog(moves: List<String>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Game Review", fontWeight = FontWeight.Bold, color = DialogInk) },
        text = {
            Column(Modifier.heightIn(max = 360.dp)) {
                if (moves.isEmpty()) Text("No moves were recorded in this game.", color = DialogMuted)
                else Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    moves.forEachIndexed { index, move ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text("${index + 1}.", color = DialogMuted, modifier = Modifier.width(30.dp))
                            Text(move, color = DialogInk, fontSize = 14.sp)
                        }
                        HorizontalDivider(color = Color(0xFFEDEDED))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close", color = ChessGreen) } },
        containerColor = Color.White
    )
}

@Composable
private fun PremiumSetupNotice(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Honey's Gambit Premium", color = DialogInk, fontWeight = FontWeight.Bold) },
        text = { Text("Premium subscriptions require a Google Play Billing product and merchant configuration in the Play Console. No payment will be taken until that is configured.", color = DialogMuted) },
        confirmButton = { TextButton(onClick = onClose) { Text("Got it", color = ChessGreen) } },
        containerColor = Color.White
    )
}
