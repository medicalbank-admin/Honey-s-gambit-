package com.honeysgambit.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GameOverDialog(
    heading: String,
    result: String,
    onRematch: () -> Unit,
    onReturnToDashboard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    heading,
                    color = Color(0xFFC79A96),
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(result, color = Color(0xFF2C1E16), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Text(
                "A beautiful game. Ready for another?",
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF8A7A70),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        },
        confirmButton = {
            Button(
                onClick = onRematch,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8A34A), contentColor = Color(0xFF2C1E16)),
                shape = RoundedCornerShape(50)
            ) { Text("Rematch", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onReturnToDashboard) {
                Text("Return to Dashboard", color = Color(0xFF8A7A70), fontSize = 12.sp)
            }
        },
        containerColor = Color(0xFFFCF8F2),
        shape = RoundedCornerShape(24.dp)
    )
}
