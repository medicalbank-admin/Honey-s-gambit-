package com.honeysgambit.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun EmailAuthScreen(onAuthenticated: () -> Unit, onGuestMode: () -> Unit) {
    var registering by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var playerName by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var genderExpanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    val gold = Color(0xFFC8A96B)
    val ivory = Color(0xFFE9E0CE)
    val panel = Color(0xFF1B1C17)

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF24191B), Color(0xFF11120F), Color(0xFF0B0C0A))))
            .verticalScroll(rememberScrollState()).imePadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("♛", color = gold, fontSize = 66.sp)
        Text("HONEY'S GAMBIT", color = ivory, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text("LOVE AT FIRST CHECKMATE", color = gold, fontSize = 10.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(30.dp))
        Text(if (registering) "CREATE YOUR ACCOUNT" else "WELCOME BACK", color = ivory, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = email, onValueChange = { email = it.trim() }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Email address") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = gold, unfocusedBorderColor = Color.Gray, focusedLabelColor = gold, cursorColor = gold))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Password (at least 6 characters)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = gold, unfocusedBorderColor = Color.Gray, focusedLabelColor = gold, cursorColor = gold))
        if (registering) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = playerName, onValueChange = { playerName = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Your display name") }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = gold, unfocusedBorderColor = Color.Gray, focusedLabelColor = gold, cursorColor = gold))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth()) {
                OutlinedTextField(value = gender, onValueChange = {}, readOnly = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Gender") }, placeholder = { Text("Select gender") },
                    trailingIcon = { Text("▾", color = gold) },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = gold, unfocusedBorderColor = Color.Gray, focusedLabelColor = gold))
                Box(Modifier.matchParentSize().clickable { genderExpanded = true })
                DropdownMenu(expanded = genderExpanded, onDismissRequest = { genderExpanded = false }) {
                    listOf("Male", "Female", "Prefer not to say").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { gender = option; genderExpanded = false })
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = country, onValueChange = { country = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Country") }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = gold, unfocusedBorderColor = Color.Gray, focusedLabelColor = gold, cursorColor = gold))
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            error = ""; info = ""; busy = true
            val callback: (Result<Unit>) -> Unit = { result ->
                busy = false
                result.fold(
                    onSuccess = {
                        if (registering) info = "Account created. A verification email has been sent."
                        onAuthenticated()
                    },
                    onFailure = { error = it.localizedMessage ?: "Authentication failed. Please try again." }
                )
            }
            if (registering) LoveMatchRepository.register(email, password, LoveMatchRepository.PlayerProfile(playerName, gender, country), callback)
            else LoveMatchRepository.signIn(email, password, callback)
        }, enabled = !busy && email.contains("@") && password.length >= 6 && (!registering || (playerName.trim().length >= 2 && gender.isNotBlank() && country.trim().length >= 2)),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF11120F))) {
            Text(if (busy) "PLEASE WAIT…" else if (registering) "CREATE ACCOUNT" else "SIGN IN", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = { registering = !registering; error = ""; info = "" }) {
            Text(if (registering) "Already registered? Sign in" else "New to Honey's Gambit? Create an account", color = gold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onGuestMode,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, gold),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ivory)
        ) {
            Text("CONTINUE AS GUEST", fontWeight = FontWeight.Bold)
        }
        if (info.isNotBlank()) Text(info, color = Color(0xFF9FD6A4), fontSize = 12.sp, textAlign = TextAlign.Center)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF8F8F), fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Text("Your email account keeps your private chess invitations connected to you.", color = Color(0xFFAAA69A), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}
