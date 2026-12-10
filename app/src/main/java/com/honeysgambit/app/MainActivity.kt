package com.honeysgambit.app

import android.os.Bundle
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Menu
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square

private val Night = HoneyIvory
private val Panel = HoneyWhite
private val Gold = HoneyGold
private val Ivory = HoneyEspresso
private val LightSquare = HoneyCreamSquare
private val DarkSquare = HoneySageSquare

private fun squareAt(index: Int): Square {
    val row = index / 8
    val col = index % 8
    return Square.valueOf("${('A'.code + col).toChar()}${8 - row}")
}

private fun clockLabel(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)

private fun playChessFeedback(context: Context, event: String) {
    val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 75)
    when (event) {
        "check" -> tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
        "checkmate" -> tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700)
        "capture" -> tone.startTone(ToneGenerator.TONE_PROP_NACK, 130)
        else -> tone.startTone(ToneGenerator.TONE_PROP_ACK, 90)
    }
    val vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator?.hasVibrator() == true) {
        val pattern = when (event) {
            "checkmate" -> longArrayOf(0, 180, 90, 260, 90, 420)
            "check" -> longArrayOf(0, 110, 70, 110)
            "capture" -> longArrayOf(0, 80)
            else -> longArrayOf(0, 35)
        }
        if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 900)
}

@Composable
internal fun ChessPieceArt(piece: Piece, modifier: Modifier = Modifier, fontSizeSp: Int = 34) {
    // Every piece is drawn inside its own Compose grid cell. No independent
    // world coordinates, perspective projection, or mesh scaling are involved.
    val isWhite = piece.name.startsWith("WHITE")
    val glyph = pieceGlyph(piece)
    val pieceColor = if (isWhite) Color(0xFFFFF3D9) else Color(0xFF24211D)
    val outline = if (isWhite) Color(0xFF5C4529) else Color(0xFFE0C28A)
    Box(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            color = pieceColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 2).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(
                shadow = Shadow(
                    color = outline.copy(alpha = if (isWhite) .78f else .62f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 2.5f
                )
            ),
            maxLines = 1
        )
    }
}

internal fun pieceGlyph(piece: Piece): String = when (piece.name) {
    "WHITE_KING" -> "♔"
    "WHITE_QUEEN" -> "♕"
    "WHITE_ROOK" -> "♖"
    "WHITE_BISHOP" -> "♗"
    "WHITE_KNIGHT" -> "♘"
    "WHITE_PAWN" -> "♙"
    "BLACK_KING" -> "♚"
    "BLACK_QUEEN" -> "♛"
    "BLACK_ROOK" -> "♜"
    "BLACK_BISHOP" -> "♝"
    "BLACK_KNIGHT" -> "♞"
    "BLACK_PAWN" -> "♟"
    else -> ""
}

private fun materialValue(piece: Piece): Int = when {
    piece.name.endsWith("PAWN") -> 1
    piece.name.endsWith("KNIGHT") || piece.name.endsWith("BISHOP") -> 3
    piece.name.endsWith("ROOK") -> 5
    piece.name.endsWith("QUEEN") -> 9
    else -> 0
}

private fun evaluateForBlack(board: Board): Int {
    var score = 0
    Square.values().forEach { square ->
        val piece = board.getPiece(square)
        if (piece == Piece.NONE) return@forEach
        val value = when {
            piece.name.endsWith("PAWN") -> 100
            piece.name.endsWith("KNIGHT") -> 320
            piece.name.endsWith("BISHOP") -> 335
            piece.name.endsWith("ROOK") -> 500
            piece.name.endsWith("QUEEN") -> 900
            piece.name.endsWith("KING") -> 20000
            else -> 0
        }
        score += if (piece.name.startsWith("BLACK")) value else -value
    }
    if (board.isKingAttacked) score += if (board.sideToMove.name == "WHITE") 35 else -35
    return score
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(252, 248, 242)
        window.navigationBarColor = android.graphics.Color.rgb(252, 248, 242)
        val inviteCode = if (intent?.data?.scheme == "honeysgambit" && intent?.data?.host == "invite") {
            intent?.data?.lastPathSegment.orEmpty().uppercase()
        } else ""
        LoveMatchRepository.startClockSync()
        setContent { HoneyGambitApp(inviteCode) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }
}


@Composable
private fun ProfileCompletionScreen(onSaved: (LoveMatchRepository.PlayerProfile) -> Unit) {
    var name by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF24191B), Night, Color(0xFF0B0C0A))))
        .verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text("♛", color = Gold, fontSize = 54.sp)
        Text("COMPLETE YOUR PLAYER PROFILE", color = Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Your name and country will appear beside your pieces during matches.", color = Color.LightGray, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth()) {
            OutlinedTextField(gender, {}, modifier = Modifier.fillMaxWidth(), readOnly = true, label = { Text("Gender") }, trailingIcon = { Text("▾", color = Gold) })
            Box(Modifier.matchParentSize().clickable { expanded = true })
            DropdownMenu(expanded, { expanded = false }) {
                listOf("Male", "Female", "Prefer not to say").forEach { item ->
                    DropdownMenuItem(text = { Text(item) }, onClick = { gender = item; expanded = false })
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(country, { country = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Country") }, singleLine = true)
        Spacer(Modifier.height(18.dp))
        Button(onClick = {
            busy = true; error = ""
            val profile = LoveMatchRepository.PlayerProfile(name.trim(), gender, country.trim())
            LoveMatchRepository.saveProfile(profile) { result ->
                busy = false
                result.fold(onSuccess = { onSaved(profile) }, onFailure = { error = it.localizedMessage ?: "Could not save your profile." })
            }
        }, enabled = !busy && name.trim().length >= 2 && gender.isNotBlank() && country.trim().length >= 2,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
            Text(if (busy) "SAVING…" else "SAVE PROFILE", fontWeight = FontWeight.Bold)
        }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF9292), fontSize = 12.sp)
    }
}

@Composable
private fun DashboardScreen(
 onPlay:()->Unit,onLove:()->Unit,onComputer:()->Unit,onPuzzles:()->Unit,onLearn:()->Unit,onSettings:()->Unit,
 onOurStory:()->Unit,notice:String,onDismissNotice:()->Unit,accountEmail:String,
 profile:LoveMatchRepository.PlayerProfile,onProfileUpdate:(LoveMatchRepository.PlayerProfile)->Unit,onSignOut:()->Unit
){
 val drawer=rememberDrawerState(DrawerValue.Closed); val scope=rememberCoroutineScope()
 var page by remember{mutableStateOf("")}; var darkMode by remember{mutableStateOf(true)}
 val bg=if(darkMode) Color(0xFF17120F) else Color(0xFFF7F1E8)
 val panel=if(darkMode) Color(0xFF29201B) else Color(0xFFFFFCF7)
 val tile=if(darkMode) Color(0xFF33271F) else Color(0xFFF1E8DC)
 val ink=if(darkMode) Color(0xFFF8F0E4) else Color(0xFF34251B)
 val muted=if(darkMode) Color(0xFFB9A99A) else Color(0xFF89796B)
 val gold=if(darkMode) Color(0xFFE8B956) else Color(0xFFB98532)
 val line=if(darkMode) Color(0xFF685338) else Color(0xFFD8C39F)
 ModalNavigationDrawer(drawerState=drawer,drawerContent={
  ModalDrawerSheet(drawerContainerColor=panel){
   Column(Modifier.fillMaxWidth().padding(22.dp)){
    PlayerAvatar(profile.initials,Modifier.size(58.dp)); Spacer(Modifier.height(12.dp))
    Text(profile.name,color=ink,fontSize=22.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif)
    Text(profile.country,color=muted,fontSize=13.sp); Text(accountEmail,color=muted,fontSize=11.sp)
   }
   HorizontalDivider(color=line.copy(alpha=.55f))
   val items=listOf(
    Triple(Icons.Default.Home,"Dashboard","home"),Triple(Icons.Default.SportsEsports,"Play chess","play"),
    Triple(Icons.Default.FavoriteBorder,"Play with my Love","love"),Triple(Icons.Default.Computer,"Vs computer","computer"),
    Triple(Icons.Default.Extension,"Puzzles","puzzles"),Triple(Icons.Default.School,"Learn","learn"),
    Triple(Icons.Default.AutoStories,"Our story","story"),Triple(Icons.Default.BarChart,"Analytics","analytics"),
    Triple(Icons.Default.Person,"Profile","profile"),Triple(Icons.Default.Settings,"Settings","settings"))
   items.forEach{(icon,label,key)->NavigationDrawerItem(
    icon={Icon(icon,null,tint=gold)},label={Text(label,color=ink)},selected=false,
    onClick={scope.launch{drawer.close()};when(key){"play"->onPlay();"love"->onLove();"story"->onOurStory();"computer"->onComputer();"puzzles"->onPuzzles();"learn"->onLearn();"settings"->onSettings();"profile","analytics"->page=key;else->Unit}},
    modifier=Modifier.padding(horizontal=10.dp,vertical=2.dp),shape=RoundedCornerShape(14.dp),
    colors=NavigationDrawerItemDefaults.colors(unselectedContainerColor=Color.Transparent,selectedContainerColor=gold.copy(alpha=.14f),unselectedTextColor=ink,unselectedIconColor=gold)
   )}
   Spacer(Modifier.weight(1f))
   NavigationDrawerItem(icon={Icon(Icons.Default.Logout,null,tint=muted)},label={Text("Log out",color=ink)},selected=false,onClick=onSignOut,modifier=Modifier.padding(12.dp))
  }
 }){
  Box(Modifier.fillMaxSize().background(bg)){
   if(darkMode) Canvas(Modifier.fillMaxSize()){
    val r=32.dp.toPx(); val dx=r*1.72f; val dy=r*1.5f; val stroke=Color(0xFFB68A43).copy(alpha=.075f)
    var row=0; var y=-r
    while(y<size.height+r){var x=-r+if(row%2==0)0f else dx/2f
     while(x<size.width+r){val p=androidx.compose.ui.graphics.Path()
      for(i in 0..5){val a=Math.PI/3.0*i-Math.PI/6.0;val px=x+r*kotlin.math.cos(a).toFloat();val py=y+r*kotlin.math.sin(a).toFloat();if(i==0)p.moveTo(px,py)else p.lineTo(px,py)}
      p.close();drawPath(p,stroke,style=androidx.compose.ui.graphics.drawscope.Stroke(width=1.dp.toPx()));x+=dx
     };y+=dy;row++
    }
   }
   Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=22.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     IconButton(onClick={scope.launch{drawer.open()}}){Icon(Icons.Default.Menu,"Open navigation",tint=gold)}
     Text("Honey's Gambit",fontSize=25.sp,color=ink,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif,modifier=Modifier.weight(1f))
     PlayerAvatar(profile.initials,Modifier.size(42.dp))
    }
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth().border(1.dp,line.copy(alpha=.65f),RoundedCornerShape(50)).background(panel.copy(alpha=.9f),RoundedCornerShape(50)).padding(4.dp)){
     Box(Modifier.weight(1f).background(if(darkMode)gold else Color.Transparent,RoundedCornerShape(50)).clickable{darkMode=true}.padding(vertical=10.dp),contentAlignment=Alignment.Center){
      Text("Dark Espresso",color=if(darkMode)Color(0xFF251A12) else muted,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
     }
     Box(Modifier.weight(1f).background(if(!darkMode)gold else Color.Transparent,RoundedCornerShape(50)).clickable{darkMode=false}.padding(vertical=10.dp),contentAlignment=Alignment.Center){
      Text("Cream Marble",color=if(!darkMode)Color(0xFF251A12) else muted,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
     }
    }
    Spacer(Modifier.height(22.dp))
    Text("A little strategy. A lifetime of memories.",color=muted,fontSize=14.sp,textAlign=TextAlign.Center)
    Spacer(Modifier.height(24.dp))
    Box(Modifier.fillMaxWidth().height(62.dp).background(Brush.horizontalGradient(listOf(Color(0xFFF2D27E),Color(0xFFD49A37))),RoundedCornerShape(50)).clickable(onClick=onPlay),contentAlignment=Alignment.Center){
     Row(verticalAlignment=Alignment.CenterVertically){Text("♛",color=Color(0xFF302014),fontSize=25.sp);Spacer(Modifier.width(12.dp));Text("Play Chess",color=Color(0xFF302014),fontSize=19.sp,fontWeight=FontWeight.Bold)}
    }
    Spacer(Modifier.height(16.dp))
    Card(onClick=onLove,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),border=BorderStroke(1.dp,line),colors=CardDefaults.cardColors(containerColor=panel),elevation=CardDefaults.cardElevation(0.dp)){
     Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=20.dp),verticalAlignment=Alignment.CenterVertically){
      Box(Modifier.size(62.dp).border(1.dp,line,RoundedCornerShape(16.dp)).background(tile,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){Icon(Icons.Default.FavoriteBorder,null,tint=gold,modifier=Modifier.size(29.dp))}
      Spacer(Modifier.width(16.dp))
      Column(Modifier.weight(1f)){Text("Play with my Love",color=ink,fontSize=19.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif,fontWeight=FontWeight.Bold);Spacer(Modifier.height(5.dp));Text("A private match, wherever you are.",color=muted,fontSize=12.sp)}
      Icon(Icons.Default.ChevronRight,null,tint=gold)
     }
    }
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
     PremiumTile("Vs. Computer","Practice your game",Icons.Default.Computer,Modifier.weight(1f),onComputer,panel,tile,ink,muted,line,gold)
     PremiumTile("Puzzles","Train your tactics",Icons.Default.Extension,Modifier.weight(1f),onPuzzles,panel,tile,ink,muted,line,gold)
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
     PremiumTile("Learn","Openings and lessons",Icons.Default.School,Modifier.weight(1f),onLearn,panel,tile,ink,muted,line,gold)
     PremiumTile("Our Story","The story behind the gambit",Icons.Default.AutoStories,Modifier.weight(1f),onOurStory,panel,tile,ink,muted,line,gold)
    }
    Spacer(Modifier.height(26.dp))
    Text("LOVE AT FIRST CHECKMATE",color=gold,fontSize=10.sp,letterSpacing=2.sp,fontWeight=FontWeight.SemiBold)
    Spacer(Modifier.height(18.dp))
   }
  }
 }
 if(notice.isNotBlank())AlertDialog(onDismissRequest=onDismissNotice,confirmButton={TextButton(onClick=onDismissNotice){Text("Close",color=gold)}},title={Text("Coming soon",color=ink)},text={Text(notice,color=muted)},containerColor=panel)
 if(page.isNotBlank())AlertDialog(onDismissRequest={page=""},confirmButton={TextButton(onClick={page=""}){Text("Close",color=gold)}},title={Text(if(page=="profile")"Player profile" else "Your analytics",color=ink)},text={Column{if(page=="profile"){Text(profile.name,color=ink);Text("Gender: \${profile.gender}",color=muted);Text("Country: \${profile.country}",color=muted);Text(accountEmail,color=muted)}else Text("Performance insights will appear as completed games are recorded.",color=muted)}},containerColor=panel)
}

@Composable
private fun PremiumTile(title:String,subtitle:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier,onClick:()->Unit,surface:Color,iconSurface:Color,primaryText:Color,secondaryText:Color,border:Color,gold:Color){
 Card(onClick=onClick,modifier=modifier.height(154.dp),shape=RoundedCornerShape(22.dp),border=BorderStroke(1.dp,border.copy(alpha=.8f)),colors=CardDefaults.cardColors(containerColor=surface),elevation=CardDefaults.cardElevation(0.dp)){
  Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.Center){
   Box(Modifier.size(48.dp).background(iconSurface,RoundedCornerShape(13.dp)).border(1.dp,border.copy(alpha=.65f),RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){Icon(icon,null,tint=gold,modifier=Modifier.size(25.dp))}
   Spacer(Modifier.height(12.dp))
   Text(title,color=primaryText,fontSize=17.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif,fontWeight=FontWeight.Bold)
   Spacer(Modifier.height(3.dp));Text(subtitle,color=secondaryText,fontSize=11.sp,lineHeight=15.sp)
  }
 }
}

@Composable
private fun PlayerAvatar(initials: String, modifier: Modifier = Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF80613B), Color(0xFF30232A))), RoundedCornerShape(50))
        .border(1.dp, Gold.copy(alpha = .8f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
        Text(initials.take(2).uppercase(), color = Ivory, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun HoneycombSplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2_000L)
        onFinished()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(
            painter = androidx.compose.ui.res.painterResource(id = R.drawable.splash_bg),
            contentDescription = "Honey's Gambit opening screen",
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        // Gentle fade-in branding layered over the uploaded artwork.
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = if (visible) 1f else 0f
            }
        ) {
            Text(
                "HONEY'S GAMBIT",
                color = Color(0xFFFFF8EE),
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.4.sp,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 2f), 8f)
                )
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "Love at First Checkmate",
                color = Color(0xFFFFE0AC),
                fontSize = 12.sp,
                letterSpacing = 1.1.sp,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 1f), 6f)
                )
            )
        }
    }
}

@Composable
private fun LoveMatchScreen(initialInviteCode:String="",onBack:()->Unit,onStartMatch:(String)->Unit){
 val context=LocalContext.current
 var code by remember(initialInviteCode){mutableStateOf(initialInviteCode)}
 var minutes by remember{mutableIntStateOf(5)}
 var hostColor by remember{mutableStateOf("WHITE")}
 var activeCode by remember{mutableStateOf("")}
 var status by remember{mutableStateOf("Create a room or enter an invitation code.")}
 var error by remember{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)}
 var full by remember{mutableStateOf(false)}
 fun create(){busy=true;error="";LoveMatchRepository.createRoom(minutes,hostColor){r->busy=false;r.fold(onSuccess={activeCode=it;code=it;status="Private room created. Waiting for another player to join."},onFailure={error=it.message?:"Could not create the room. Check Firebase rules and try again."})}}
 fun join(){busy=true;error="";LoveMatchRepository.joinRoom(code){r->busy=false;r.fold(onSuccess={activeCode=it;status="You joined the private room."},onFailure={error=it.message?:"Could not join this room. Check the code and Firebase rules."})}}
 DisposableEffect(activeCode){if(activeCode.isBlank())onDispose{} else{val listener=LoveMatchRepository.observeRoom(activeCode,onRoom={room->full=room?.isFull==true;status=when{room==null->"This room no longer exists.";room.status=="ACTIVE"&&room.isFull->"Both players connected. The private room is ready.";else->"Room created. Waiting for another player to join."}},onError={error=it});onDispose{LoveMatchRepository.removeRoomListener(activeCode,listener)}}}
 Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().background(HoneyIvory).verticalScroll(rememberScrollState()).padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){TextButton(onClick=onBack){Text("‹ Back",color=HoneyEspresso)};Spacer(Modifier.weight(1f));Text("Private match",color=HoneyTaupe,fontSize=12.sp)}
  Spacer(Modifier.height(22.dp))
  Icon(Icons.Default.FavoriteBorder,null,tint=HoneyRoseGold,modifier=Modifier.size(30.dp))
  Text("Play with my Love",color=HoneyRoseGold,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif,fontSize=30.sp)
  Text("A private board for the two of you.",color=HoneyTaupe,fontSize=13.sp)
  Spacer(Modifier.height(24.dp))
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=HoneyWhite),elevation=CardDefaults.cardElevation(4.dp)){
   Column(Modifier.padding(20.dp)){
    Text("Create a private room",color=HoneyEspresso,fontSize=20.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif)
    Text("Choose your time control and playing colour.",color=HoneyTaupe,fontSize=13.sp)
    Spacer(Modifier.height(16.dp));Text("Time per player",color=HoneyEspresso,fontWeight=FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(1,3,5,10,15,30).forEach{m->val chosen=minutes==m;Box(Modifier.weight(1f).height(40.dp).background(if(chosen)HoneyGold else HoneySoftField,RoundedCornerShape(50)).clickable{minutes=m},contentAlignment=Alignment.Center){Text("${m}m",color=if(chosen)HoneyEspresso else HoneyTaupe,fontSize=12.sp,fontWeight=if(chosen)FontWeight.Bold else FontWeight.Normal)}}}
    Spacer(Modifier.height(14.dp));Text("Your colour",color=HoneyEspresso,fontWeight=FontWeight.Medium)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("WHITE" to "White","BLACK" to "Black","RANDOM" to "Random").forEach{(v,label)->val chosen=hostColor==v;Box(Modifier.weight(1f).height(42.dp).background(if(chosen)HoneyGold.copy(alpha=.22f) else HoneySoftField,RoundedCornerShape(50)).clickable{hostColor=v},contentAlignment=Alignment.Center){Text(label,color=HoneyEspresso,fontSize=12.sp,fontWeight=if(chosen)FontWeight.SemiBold else FontWeight.Normal)}}}
    Spacer(Modifier.height(18.dp))
    Button(onClick={create()},enabled=!busy&&activeCode.isBlank(),modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(containerColor=HoneyGold,contentColor=HoneyEspresso)){Text(if(busy)"Creating room…" else "Create private room",fontWeight=FontWeight.Bold)}
   }
  }
  Spacer(Modifier.height(15.dp))
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=HoneyWhite),elevation=CardDefaults.cardElevation(4.dp)){
   Column(Modifier.padding(20.dp)){
    Text("Join a room",color=HoneyEspresso,fontSize=20.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif)
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(value=code,onValueChange={code=it.filter(Char::isLetterOrDigit).take(6).uppercase()},modifier=Modifier.fillMaxWidth(),placeholder={Text("Enter 6-character code",color=HoneyTaupe)},singleLine=true,enabled=activeCode.isBlank(),shape=RoundedCornerShape(16.dp),colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=HoneySoftField,unfocusedContainerColor=HoneySoftField,focusedBorderColor=Color.Transparent,unfocusedBorderColor=Color.Transparent,focusedTextColor=HoneyEspresso,unfocusedTextColor=HoneyEspresso,cursorColor=HoneyGold))
    Spacer(Modifier.height(10.dp))
    Button(onClick={join()},enabled=!busy&&activeCode.isBlank()&&code.length==6,modifier=Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(containerColor=HoneySoftField,contentColor=HoneyEspresso)){Text(if(busy)"Joining…" else "Join private room")}
   }
  }
  if(activeCode.isNotBlank()){
   Spacer(Modifier.height(15.dp))
   Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=HoneyWhite),elevation=CardDefaults.cardElevation(4.dp)){
    Column(Modifier.fillMaxWidth().padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally){
     Text("Your invitation code",color=HoneyTaupe);Text(activeCode,color=HoneyEspresso,fontSize=32.sp,fontWeight=FontWeight.Bold,letterSpacing=5.sp)
     TextButton(onClick={val cb=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;cb.setPrimaryClip(ClipData.newPlainText("Honey's Gambit invitation code",activeCode))}){Text("Copy invitation code",color=HoneyRoseGold)}
     OutlinedButton(onClick={val share=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,"Join my private Honey's Gambit chess room. Enter code $activeCode or open: honeysgambit://invite/$activeCode")};context.startActivity(Intent.createChooser(share,"Share your chess invitation"))},shape=RoundedCornerShape(50),border=null){Text("Share invitation",color=HoneyEspresso)}
     Text(status,color=HoneyTaupe,fontSize=12.sp,textAlign=TextAlign.Center)
     if(full){Spacer(Modifier.height(8.dp));Button(onClick={onStartMatch(activeCode)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(containerColor=HoneyGold,contentColor=HoneyEspresso)){Text("Enter chess match")}}
    }
   }
  }
  if(error.isNotBlank())Text(error,color=Color(0xFFB04444),fontSize=12.sp,textAlign=TextAlign.Center)
 }
}

@Composable
private fun LoveDualIntro(onFinished: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "love_dual_intro")
    val glow by transition.animateFloat(
        initialValue = 0.22f, targetValue = 0.78f,
        animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val scale by transition.animateFloat(
        initialValue = 0.88f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )
    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        reveal = true
        kotlinx.coroutines.delay(3400)
        onFinished()
    }
    val titleAlpha by animateFloatAsState(if (reveal) 1f else 0f, tween(900), label = "titleAlpha")
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF351D2A), Color(0xFF15121B), Color(0xFF090B12)))
        ),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0x66D7A95B).copy(alpha = glow), Color.Transparent), radius = 720f)
        ))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 26.dp).graphicsLayer { alpha = titleAlpha },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("✦", color = Gold.copy(alpha = glow), fontSize = 25.sp)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("♔", color = Color(0xFFFFE8C1), fontSize = 54.sp,
                    modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
                Spacer(Modifier.width(22.dp))
                Text("♥", color = Color(0xFFFFA9B9), fontSize = 38.sp)
                Spacer(Modifier.width(22.dp))
                Text("♚", color = Color(0xFFB7C4E8), fontSize = 54.sp,
                    modifier = Modifier.graphicsLayer { scaleX = 2f - scale; scaleY = 2f - scale })
            }
            Spacer(Modifier.height(34.dp))
            Text(
                "THE LOVE DUAL",
                color = Color(0xFFFFE8C1),
                fontSize = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.2.sp,
                textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = Shadow(Color(0xFFD5A65D).copy(alpha = glow), Offset(0f, 0f), 24f)
                )
            )
            Text("BEGINS", color = Color(0xFFFFD9D4), fontSize = 23.sp,
                fontWeight = FontWeight.Light, letterSpacing = 8.sp)
            Spacer(Modifier.height(20.dp))
            Box(Modifier.width(112.dp).height(1.dp).background(
                Brush.horizontalGradient(listOf(Color.Transparent, Gold, Color.Transparent))
            ))
            Spacer(Modifier.height(20.dp))
            Text("Two hearts. Two minds. One beautiful battle.", color = Color(0xFFE7D9D8),
                fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(44.dp))
            Text("HONEY'S GAMBIT  ·  LOVE AT FIRST CHECKMATE", color = Gold.copy(alpha = .85f),
                fontSize = 8.sp, letterSpacing = 1.5.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PlayerIdentityCard(label: String, profile: LoveMatchRepository.PlayerProfile?, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(13.dp)).border(1.dp, Gold.copy(alpha = .28f), RoundedCornerShape(13.dp)).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        PlayerAvatar(profile?.initials ?: "?", Modifier.size(42.dp))
        Spacer(Modifier.height(5.dp))
        Text(profile?.name?.ifBlank { "Connecting…" } ?: "Connecting…", color = Ivory, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(profile?.country ?: " ", color = Color.LightGray, fontSize = 10.sp, maxLines = 1)
        Text(label, color = Gold, fontSize = 8.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun OnlineMatchScreen(roomCode: String, onBack: () -> Unit) {
    val board = remember { Board() }
    var selected by remember { mutableIntStateOf(-1) }
    var flipped by remember { mutableStateOf(false) }
    var positionVersion by remember { mutableIntStateOf(0) }
    var room by remember { mutableStateOf<LoveMatchRepository.Room?>(null) }
    var whitePlayer by remember { mutableStateOf<LoveMatchRepository.PlayerProfile?>(null) }
    var blackPlayer by remember { mutableStateOf<LoveMatchRepository.PlayerProfile?>(null) }
    var error by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }
    var lastSeenMove by remember { mutableLongStateOf(0L) }
    var lastPositionFen by remember { mutableStateOf(board.fen) }
    val uid = LoveMatchRepository.currentUid.orEmpty()
    val isHost = room?.hostUid == uid
    val hostColor = room?.hostColor ?: "WHITE"
    val myColor = if (isHost) hostColor else if (hostColor == "WHITE") "BLACK" else "WHITE"
    val whiteUid = if (hostColor == "WHITE") room?.hostUid.orEmpty() else room?.guestUid.orEmpty()
    val blackUid = if (hostColor == "BLACK") room?.hostUid.orEmpty() else room?.guestUid.orEmpty()
    LaunchedEffect(whiteUid, blackUid) {
        if (whiteUid.isNotBlank()) LoveMatchRepository.loadProfile(whiteUid) { whitePlayer = it.getOrNull() }
        if (blackUid.isNotBlank()) LoveMatchRepository.loadProfile(blackUid) { blackPlayer = it.getOrNull() }
    }
    LaunchedEffect(myColor) { flipped = myColor == "BLACK" }
    val context = LocalContext.current
    val storyStore = remember(context) { StoryProgressStore(context) }
    var completionRecorded by remember(roomCode) { mutableStateOf(false) }
    var serverNow by remember { mutableLongStateOf(LoveMatchRepository.currentServerTimeMillis()) }
    LaunchedEffect(room?.turnStartedAt, room?.turn, room?.whiteMillis, room?.blackMillis) {
        while (room?.isFull == true && room?.status == "ACTIVE") {
            serverNow = LoveMatchRepository.currentServerTimeMillis()
            kotlinx.coroutines.delay(250)
        }
    }
    val elapsedMillis = if ((room?.turnStartedAt ?: 0L) > 0L && room?.status == "ACTIVE") {
        (serverNow - (room?.turnStartedAt ?: 0L)).coerceAtLeast(0L)
    } else 0L
    val whiteRemainingMs = ((room?.whiteMillis ?: 300_000L) - if (room?.turn == "WHITE") elapsedMillis else 0L).coerceAtLeast(0L)
    val blackRemainingMs = ((room?.blackMillis ?: 300_000L) - if (room?.turn == "BLACK") elapsedMillis else 0L).coerceAtLeast(0L)
    val whiteClock = clockLabel((whiteRemainingMs / 1000L).toInt())
    val blackClock = clockLabel((blackRemainingMs / 1000L).toInt())
    val timeExpired = room?.isFull == true && (whiteRemainingMs == 0L || blackRemainingMs == 0L)
    val whiteTurn = board.sideToMove.name == "WHITE"
    val gameResult = when {
        timeExpired -> if (whiteRemainingMs == 0L) "BLACK WINS ON TIME" else "WHITE WINS ON TIME"
        board.isMated -> if (whiteTurn) "BLACK WINS · CHECKMATE" else "WHITE WINS · CHECKMATE"
        board.isStaleMate -> "DRAW · STALEMATE"
        board.isDraw -> "DRAW"
        board.isKingAttacked -> if (whiteTurn) "WHITE KING IN CHECK" else "BLACK KING IN CHECK"
        else -> ""
    }

    LaunchedEffect(room?.status, room?.moveNumber) {
        if (room?.status == "FINISHED" && BuildConfig.RATING_API_BASE_URL.isNotBlank()) {
            var attempts = 0
            var settled = false
            while (attempts < 3 && !settled) {
                LoveMatchRepository.settleMatch(roomCode) { result -> settled = result.isSuccess }
                kotlinx.coroutines.delay(1800)
                attempts++
            }
        }
    }

    LaunchedEffect(gameResult, room?.isFull) {
        val finished = gameResult.contains("WINS") || gameResult == "DRAW" || gameResult.startsWith("DRAW ·")
        if (finished && room?.isFull == true && !completionRecorded) {
            completionRecorded = true
            val result = when {
                gameResult.startsWith("DRAW") -> StoryGameResult.DRAW
                gameResult.startsWith(myColor) -> StoryGameResult.WIN
                else -> StoryGameResult.LOSS
            }
            storyStore.recordCompletedGame(result, matchId = roomCode)
        }
    }
    val legalMoves = remember(positionVersion) { board.legalMoves() }
    val destinations = remember(positionVersion, selected) {
        if (selected < 0) emptySet()
        else legalMoves.filter { it.from == squareAt(selected) }.map { it.to }.toSet()
    }
    val lastMoveSquares = remember(room?.lastMove) {
        room?.lastMove.orEmpty().split("-").mapNotNull {
            runCatching { Square.valueOf(it.trim().uppercase()) }.getOrNull()
        }.toSet()
    }

    DisposableEffect(roomCode) {
        val listener = LoveMatchRepository.observeRoom(roomCode,
            onRoom = { latest ->
                room = latest
                if (latest != null && latest.fen.isNotBlank() && latest.moveNumber > lastSeenMove) {
                    try {
                        val previousBoard = Board()
                        previousBoard.loadFromFen(lastPositionFen)
                        val moveParts = latest.lastMove.split("-")
                        val wasCapture = moveParts.size == 2 && runCatching {
                            previousBoard.getPiece(Square.valueOf(moveParts[1].uppercase())) != Piece.NONE
                        }.getOrDefault(false)
                        if (latest.fen != board.fen) {
                            board.loadFromFen(latest.fen)
                            selected = -1
                            positionVersion++
                        }
                        lastPositionFen = latest.fen
                        if (latest.moveNumber > 0L) {
                            val event = when {
                                board.isMated -> "checkmate"
                                board.isKingAttacked -> "check"
                                wasCapture -> "capture"
                                else -> "move"
                            }
                            playChessFeedback(context, event)
                        }
                        lastSeenMove = latest.moveNumber
                    } catch (e: Exception) { error = "Received an invalid board position." }
                }
            },
            onError = { error = it })
        onDispose { LoveMatchRepository.removeRoomListener(roomCode, listener) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        .background(Brush.verticalGradient(listOf(Color(0xFF24191B), Night, Color(0xFF0B0C0A))))
        .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ BACK", color = Gold) }
            Spacer(Modifier.weight(1f))
            Text("ROOM $roomCode", color = Gold, fontSize = 11.sp, letterSpacing = 1.3.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayerIdentityCard("WHITE", whitePlayer, Modifier.weight(1f))
            PlayerIdentityCard("BLACK", blackPlayer, Modifier.weight(1f))
        }
        Text(if (myColor == "WHITE") "You are White · your partner is Black" else "You are Black · your partner is White",
            color = Color(0xFFCEB9B5), fontSize = 11.sp)
        Text("${room?.timeMinutes ?: 5} minutes per player · Host selected ${hostColor.lowercase().replaceFirstChar { it.uppercase() }}",
            color = Gold, fontSize = 10.sp)
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp)).padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("WHITE  $whiteClock", color = if (room?.turn == "WHITE") Gold else Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("BLACK  $blackClock", color = if (room?.turn == "BLACK") Gold else Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (gameResult.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().background(
                if (gameResult.contains("CHECKMATE") || gameResult.contains("WINS ON TIME"))
                    Color(0xFF49303A) else Color(0xFF302B22),
                RoundedCornerShape(10.dp)
            ).border(1.dp, Gold.copy(alpha = .55f), RoundedCornerShape(10.dp)).padding(12.dp)) {
                Text(gameResult, color = Color(0xFFFFDCA0), fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (whiteTurn) "♔" else "♚", color = Gold, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (whiteTurn) "White to move" else "Black to move", color = Ivory, fontWeight = FontWeight.SemiBold)
                Text(if (room?.isFull == true) "Both players connected" else "Waiting for second player", color = Color(0xFFAAA69A), fontSize = 10.sp)
            }
            Text(if (whiteTurn == (myColor == "WHITE")) "YOUR TURN" else "OPPONENT",
                color = Gold, fontSize = 9.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(Color(0xFF24231D), RoundedCornerShape(7.dp)).padding(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                (0..7).forEach { Text(if (flipped) "hgfedcba"[it].toString() else "abcdefgh"[it].toString(), color = Gold, fontSize = 9.sp) }
            }
            Spacer(Modifier.height(4.dp))
            repeat(8) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(8) { col ->
                        val displayIndex = row * 8 + col
                        val index = if (!flipped) displayIndex else (7 - row) * 8 + (7 - col)
                        val square = squareAt(index)
                        val piece = board.getPiece(square)
                        val light = (row + col) % 2 == 0
                        val squareColor = when {
                            selected == index -> Color(0xFFE0BC69)
                            square in lastMoveSquares -> if (light) Color(0xFFEBD89A) else Color(0xFFB9A16B)
                            light -> Color(0xFFE9DFC9)
                            else -> Color(0xFF806F5B)
                        }
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(0.5.dp).background(squareColor)
                            .clickable(enabled = !syncing && room?.isFull == true && !timeExpired && !board.isMated && !board.isDraw && !board.isStaleMate) {
                                if (whiteTurn != (myColor == "WHITE")) return@clickable
                                if (selected < 0) {
                                    if (piece != Piece.NONE && piece.name.startsWith(myColor)) selected = index
                                } else {
                                    val move = legalMoves.firstOrNull { it.from == squareAt(selected) && it.to == square }
                                    if (move != null) {
                                        val before = board.fen
                                        try {
                                            board.doMove(move)
                                            syncing = true
                                            selected = -1
                                            positionVersion++
                                            val next = if (board.sideToMove.name == "WHITE") "WHITE" else "BLACK"
                                            val moveLabel = "${move.from.toString().lowercase()}-${move.to.toString().lowercase()}"
                                            val now = LoveMatchRepository.currentServerTimeMillis()
                                            val roomTurnStartedAt = room?.turnStartedAt ?: 0L
                                            val elapsed = if (roomTurnStartedAt > 0L) (now - roomTurnStartedAt).coerceAtLeast(0L) else 0L
                                            val whiteLeft = ((room?.whiteMillis ?: 300_000L) - if (room?.turn == "WHITE") elapsed else 0L).coerceAtLeast(0L)
                                            val blackLeft = ((room?.blackMillis ?: 300_000L) - if (room?.turn == "BLACK") elapsed else 0L).coerceAtLeast(0L)
                                            LoveMatchRepository.publishPosition(roomCode, move.toString().lowercase(), whiteLeft, blackLeft) { result ->
                                                syncing = false
                                                result.onFailure {
                                                    board.loadFromFen(before)
                                                    positionVersion++
                                                    error = it.message ?: "Move could not be synchronized."
                                                }
                                            }
                                        } catch (e: Exception) { error = "That move could not be applied." }
                                    } else if (piece != Piece.NONE && piece.name.startsWith(myColor)) selected = index
                                    else selected = -1
                                }
                            }, contentAlignment = Alignment.Center) {
                            if (square in destinations) {
                                Box(Modifier.size(if (piece == Piece.NONE) 11.dp else 30.dp)
                                    .border(2.dp, Color(0xFF4B4437).copy(alpha = .72f), RoundedCornerShape(50)))
                            }
                            if (piece != Piece.NONE) ChessPieceArt(piece, Modifier.fillMaxSize())
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                (0..7).forEach { Text(if (flipped) "abcdefgh"[it].toString() else "hgfedcba"[it].toString(), color = Gold, fontSize = 9.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { flipped = !flipped }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Gold)) { Text("Flip board", color = Ivory) }
            OutlinedButton(onClick = { selected = -1 }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Gold)) { Text("Clear selection", color = Ivory) }
        }
        if (syncing) Text("SYNCHRONIZING MOVE…", color = Gold, fontSize = 10.sp)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF8F8F), fontSize = 11.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text("Moves are validated locally by the chess rules engine and synchronized through Firebase.",
            color = Color(0xFFAAA69A), fontSize = 9.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MenuTile(icon: String, title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(104.dp).background(Panel, RoundedCornerShape(14.dp))
        .border(1.dp, Gold.copy(alpha = .22f), RoundedCornerShape(14.dp))
        .clickable(onClick = onClick).semantics { contentDescription = "$title. $subtitle" }.padding(12.dp),
        verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, color = Gold, fontSize = 20.sp)
            Spacer(Modifier.width(7.dp))
            Text(title, color = Ivory, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = Color(0xFFAAA69A), fontSize = 9.sp)
    }
}

@Composable
private fun MatchSetupScreen(selectedMinutes:Int,onMinutesChange:(Int)->Unit,onBack:()->Unit,onStart:(Boolean)->Unit){
 var opponent by remember{mutableStateOf("computer")}
 Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().background(HoneyIvory).verticalScroll(rememberScrollState()).padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Row(Modifier.fillMaxWidth()){TextButton(onClick=onBack){Text("‹ Back",color=HoneyEspresso)}}
  Spacer(Modifier.height(16.dp));Text("Choose your match",color=HoneyEspresso,fontSize=29.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif)
  Text("Set the pace. Then make your first move.",color=HoneyTaupe,fontSize=13.sp)
  Spacer(Modifier.height(25.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   listOf("computer" to "Yaseen vs AI","local" to "Player 2").forEach{(key,label)->val chosen=opponent==key
    Card(onClick={opponent=key},modifier=Modifier.weight(1f),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=HoneyWhite),elevation=CardDefaults.cardElevation(if(chosen)6.dp else 3.dp)){
     Column(Modifier.fillMaxWidth().padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(if(key=="computer")Icons.Default.Computer else Icons.Default.Person,null,tint=if(chosen)HoneyGold else HoneyEspresso,modifier=Modifier.size(30.dp));Spacer(Modifier.height(12.dp));Text(label,color=HoneyEspresso,fontWeight=FontWeight.SemiBold);Text(if(key=="computer")"Play against the engine" else "Two players, one device",color=HoneyTaupe,fontSize=11.sp,textAlign=TextAlign.Center)}
    }
   }
  }
  Spacer(Modifier.height(25.dp));Text("Time control",modifier=Modifier.align(Alignment.Start),color=HoneyEspresso,fontSize=20.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Serif)
  Text("Minutes per player",modifier=Modifier.align(Alignment.Start),color=HoneyTaupe,fontSize=12.sp)
  Spacer(Modifier.height(12.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(1,3,5,10,15).forEach{m->val chosen=selectedMinutes==m;Box(Modifier.weight(1f).height(44.dp).background(if(chosen)HoneyGold else HoneySoftField,RoundedCornerShape(50)).clickable{onMinutesChange(m)},contentAlignment=Alignment.Center){Text("${m}m",color=if(chosen)HoneyEspresso else HoneyTaupe,fontWeight=if(chosen)FontWeight.Bold else FontWeight.Medium)}}}
  Spacer(Modifier.height(28.dp));Button(onClick={onStart(opponent=="computer")},modifier=Modifier.fillMaxWidth().height(58.dp),shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(containerColor=HoneyGold,contentColor=HoneyEspresso)){Text("Start match",fontSize=16.sp,fontWeight=FontWeight.Bold)}
 }
}
@Composable
private fun HoneyGambitApp(initialInviteCode: String = "") {
    val context = LocalContext.current
    val storyStore = remember(context) { StoryProgressStore(context) }
    var showStoryFromMenu by remember { mutableStateOf(false) }
    var authenticated by remember { mutableStateOf(LoveMatchRepository.currentUid != null) }
    var startupComplete by remember { mutableStateOf(false) }
    var profileLoaded by remember { mutableStateOf(false) }
    var playerProfile by remember { mutableStateOf<LoveMatchRepository.PlayerProfile?>(null) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(250); if (authenticated) { LoveMatchRepository.loadProfile { result -> playerProfile = result.getOrNull(); profileLoaded = true } } }
    LaunchedEffect(authenticated) { if (authenticated && !profileLoaded) { LoveMatchRepository.loadProfile { result -> playerProfile = result.getOrNull(); profileLoaded = true } } }
    val chess = remember { Board() }
    var showMenu by remember { mutableStateOf(true) }
    var showLoveMatch by remember { mutableStateOf(false) }
    var showMatchSetup by remember { mutableStateOf(false) }
    var onlineRoomCode by remember { mutableStateOf("") }
    var showLoveDualIntro by remember { mutableStateOf(false) }
    var computerMode by remember { mutableStateOf(false) }
    var menuNotice by remember { mutableStateOf("") }
    var positionVersion by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var flipped by remember { mutableStateOf(false) }
    var moves by remember { mutableIntStateOf(0) }
    var selectedMinutes by remember { mutableIntStateOf(5) }
    var clockMenuExpanded by remember { mutableStateOf(false) }
    var whiteSeconds by remember { mutableIntStateOf(300) }
    var blackSeconds by remember { mutableIntStateOf(300) }
    var flagFall by remember { mutableStateOf(false) }
    var manualGameOver by remember { mutableStateOf<String?>(null) }
    var completedGameRecorded by remember { mutableStateOf(false) }
    var engineThinking by remember { mutableStateOf(false) }
    var lastMove by remember { mutableStateOf("Your story begins with the first move.") }
    var message by remember { mutableStateOf("White to move") }
    val positionHistory = remember { mutableStateListOf<String>() }
    val clockHistory = remember { mutableStateListOf<Pair<Int, Int>>() }
    val moveHistory = remember { mutableStateListOf<String>() }
    val whiteCaptured = remember { mutableStateListOf<Piece>() }
    val blackCaptured = remember { mutableStateListOf<Piece>() }
    val captureHistory = remember { mutableStateListOf<Pair<List<Piece>, List<Piece>>>() }
    val reviewMoves = remember { mutableStateListOf<ReviewMoveInput>() }
    var showReviewScreen by remember { mutableStateOf(false) }
    var reviewResult by remember { mutableStateOf<GameReviewResult?>(null) }
    var reviewLoading by remember { mutableStateOf(false) }
    var reviewError by remember { mutableStateOf("") }
    var reviewAttempt by remember { mutableIntStateOf(0) }
    val stockfishAnalyzer = remember(context) { AndroidStockfishAnalyzer(context) }

    val legalMoves = remember(positionVersion) { chess.legalMoves() }
    val destinations = remember(positionVersion, selected) {
        if (selected < 0) emptySet()
        else legalMoves.filter { it.from == squareAt(selected) }.map { it.to }.toSet()
    }
    val lastMoveSquares = remember(lastMove) {
        lastMove.split("–").mapNotNull {
            runCatching { Square.valueOf(it.trim().uppercase()) }.getOrNull()
        }.toSet()
    }
    val whiteTurn = chess.sideToMove.name == "WHITE"
    val gameOver = chess.isMated || chess.isStaleMate || chess.isDraw || flagFall || manualGameOver != null

    fun resetGame() {
        chess.loadFromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        selected = -1
        moves = 0
        whiteSeconds = selectedMinutes * 60
        blackSeconds = selectedMinutes * 60
        flagFall = false
        manualGameOver = null
        completedGameRecorded = false
        positionHistory.clear()
        clockHistory.clear()
        moveHistory.clear()
        whiteCaptured.clear()
        blackCaptured.clear()
        captureHistory.clear()
        reviewMoves.clear()
        showReviewScreen = false
        reviewResult = null
        reviewError = ""
        lastMove = "Your story begins with the first move."
        message = "White to move"
        positionVersion++
    }

    LaunchedEffect(showReviewScreen, reviewAttempt) {
        if (showReviewScreen && reviewResult == null) {
            reviewLoading = true
            reviewError = ""
            try {
                reviewResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    GameReviewEngine(stockfishAnalyzer).reviewGame(reviewMoves.toList())
                }
            } catch (error: Exception) {
                reviewError = error.localizedMessage ?: "The game could not be analysed."
            } finally {
                reviewLoading = false
            }
        }
    }

    fun updateStatus() {
        message = when {
            flagFall -> if (chess.sideToMove.name == "WHITE") "Black wins · time" else "White wins · time"
            chess.isMated -> if (chess.sideToMove.name == "WHITE") "Black wins · checkmate" else "White wins · checkmate"
            chess.isStaleMate -> "Draw · stalemate"
            chess.isDraw -> "Draw"
            chess.isKingAttacked -> if (chess.sideToMove.name == "WHITE") "White is in check" else "Black is in check"
            else -> if (chess.sideToMove.name == "WHITE") "White to move" else "Black to move"
        }
    }

    LaunchedEffect(gameOver, moves, computerMode) {
        if (gameOver && moves > 0 && computerMode && !completedGameRecorded) {
            completedGameRecorded = true
            val result = when {
                chess.isDraw || chess.isStaleMate -> StoryGameResult.DRAW
                computerMode && whiteTurn -> StoryGameResult.LOSS
                computerMode -> StoryGameResult.WIN
                whiteTurn -> StoryGameResult.LOSS
                else -> StoryGameResult.WIN
            }
            storyStore.recordCompletedGame(result)
        }
    }

    LaunchedEffect(positionVersion, computerMode, gameOver) {
        if (computerMode && !whiteTurn && !gameOver) {
            kotlinx.coroutines.delay(650)
            val beforeFen = chess.fen
            val candidates = chess.legalMoves()
            if (candidates.isNotEmpty()) {
                engineThinking = true
                val engineMove = try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        stockfishAnalyzer.analyze(beforeFen).bestMoveUci.lowercase()
                    }
                } catch (_: Exception) { "" } finally {
                    engineThinking = false
                }
                val chosen = candidates.firstOrNull { it.toString().lowercase() == engineMove }
                    ?: candidates.mapNotNull { move ->
                        runCatching {
                            val candidate = Board()
                            candidate.loadFromFen(beforeFen)
                            candidate.doMove(move)
                            move to evaluateForBlack(candidate)
                        }.getOrNull()
                    }.let { ranked ->
                        if (ranked.isEmpty()) null
                        else {
                            val bestScore = ranked.maxOf { it.second }
                            ranked.filter { it.second >= bestScore - 18 }.random().first
                        }
                    }
                if (chosen != null) {
                    positionHistory.add(chess.fen)
                    clockHistory.add(whiteSeconds to blackSeconds)
                    captureHistory.add(whiteCaptured.toList() to blackCaptured.toList())
                    val takenPiece = chess.getPiece(chosen.to)
                    if (takenPiece != Piece.NONE) {
                        if (chess.sideToMove.name == "WHITE") whiteCaptured.add(takenPiece) else blackCaptured.add(takenPiece)
                    }
                    val label = "${chosen.from.toString().lowercase()}–${chosen.to.toString().lowercase()}"
                    val fenBefore = chess.fen
                    val sideBefore = if (chess.sideToMove.name == "WHITE") ChessSide.WHITE else ChessSide.BLACK
                    val movingPiece = chess.getPiece(chosen.from)
                    val capturedPiece = chess.getPiece(chosen.to)
                    val uciMove = chosen.toString().lowercase()
                    moveHistory.add("Computer: $label")
                    chess.doMove(chosen)
                    reviewMoves.add(ReviewMoveInput(
                        moveNumber = moves / 2 + 1,
                        side = sideBefore,
                        san = uciMove,
                        uci = uciMove,
                        fenBefore = fenBefore,
                        fenAfter = chess.fen,
                        movingPieceValue = materialValue(movingPiece),
                        capturedPieceValue = materialValue(capturedPiece)
                    ))
                    moves++
                    lastMove = label
                    selected = -1
                    positionVersion++
                    updateStatus()
                    playChessFeedback(context, when {
                        chess.isMated -> "checkmate"
                        chess.isKingAttacked -> "check"
                        else -> "move"
                    })
                }
            }
        }
    }

    LaunchedEffect(moves, whiteTurn, gameOver) {
        if (moves > 0 && !gameOver) {
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (whiteTurn) {
                    if (whiteSeconds <= 1) {
                        whiteSeconds = 0
                        flagFall = true
                        message = "Black wins · time"
                        break
                    }
                    whiteSeconds--
                } else {
                    if (blackSeconds <= 1) {
                        blackSeconds = 0
                        flagFall = true
                        message = "White wins · time"
                        break
                    }
                    blackSeconds--
                }
            }
        }
    }

    fun undoMove() {
        if (positionHistory.isNotEmpty()) {
            chess.loadFromFen(positionHistory.removeAt(positionHistory.lastIndex))
            val previousClocks = clockHistory.removeAt(clockHistory.lastIndex)
            whiteSeconds = previousClocks.first
            blackSeconds = previousClocks.second
            moveHistory.removeAt(moveHistory.lastIndex)
            if (reviewMoves.isNotEmpty()) reviewMoves.removeAt(reviewMoves.lastIndex)
            if (captureHistory.isNotEmpty()) {
                val previous = captureHistory.removeAt(captureHistory.lastIndex)
                whiteCaptured.clear()
                whiteCaptured.addAll(previous.first)
                blackCaptured.clear()
                blackCaptured.addAll(previous.second)
            }
            moves = (moves - 1).coerceAtLeast(0)
            flagFall = false
            selected = -1
            lastMove = moveHistory.lastOrNull() ?: "Your story begins with the first move."
            positionVersion++
            updateStatus()
        }
    }

    HoneyGambitTheme {
        Surface(Modifier.fillMaxSize(), color = HoneyIvory) {
            if (!startupComplete) {
                HoneycombSplashScreen(onFinished = { startupComplete = true })
            } else if (showStoryFromMenu) {
                OurStoryScreen(store = storyStore, onBack = { showStoryFromMenu = false })
            } else if (!authenticated) {
                EmailAuthScreen(
                    onAuthenticated = { profileLoaded = false; authenticated = true },
                    onGuestMode = {
                        authenticated = true
                        profileLoaded = true
                        playerProfile = LoveMatchRepository.PlayerProfile("Guest", "Guest", "This device")
                        showMenu = true
                    }
                )
            } else if (!profileLoaded) {
                Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Gold)
                }
            } else if (playerProfile == null) {
                ProfileCompletionScreen(onSaved = { playerProfile = it; profileLoaded = true })
            } else if (showMenu) {
                HoneyChessMainScreen(
                    profile = playerProfile!!,
                    onPlayChess = { showMenu = false; showMatchSetup = true },
                    onPlayWithLove = { showMenu = false; showLoveMatch = true },
                    onComputer = { showMenu = false; showMatchSetup = true },
                    onPuzzles = { menuNotice = "Chess puzzles are coming in a future update." },
                    onLearn = { menuNotice = "Guided lessons are coming in a future update." },
                    onWatch = { menuNotice = "Featured games and analysis are coming in a future update." },
                    onSettings = { menuNotice = "Game settings are being prepared for a future update." },
                    onOurStory = { showStoryFromMenu = true },
                    onLogout = {
                        LoveMatchRepository.signOut()
                        playerProfile = null
                        profileLoaded = false
                        authenticated = false
                        showMenu = true
                        showLoveMatch = false
                        onlineRoomCode = ""
                        computerMode = false
                    }
                )
            } else if (showMatchSetup) {
                MatchSetupScreen(
                    selectedMinutes = selectedMinutes,
                    onMinutesChange = { selectedMinutes = it },
                    onBack = { showMatchSetup = false; showMenu = true },
                    onStart = { againstComputer ->
                        computerMode = againstComputer
                        showMatchSetup = false
                        resetGame()
                    }
                )
            } else if (showLoveMatch) {
                LoveMatchScreen(
                    initialInviteCode = initialInviteCode,
                    onBack = { showLoveMatch = false },
                    onStartMatch = { code -> onlineRoomCode = code; showLoveMatch = false; showLoveDualIntro = true }
                )
            } else if (onlineRoomCode.isNotBlank() && showLoveDualIntro) {
                LoveDualIntro(onFinished = { showLoveDualIntro = false })
            } else if (onlineRoomCode.isNotBlank()) {
                OnlineMatchScreen(roomCode = onlineRoomCode, onBack = { onlineRoomCode = ""; showLoveMatch = true })
            } else if (showReviewScreen) {
                when {
                    reviewLoading -> Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Gold)
                            Spacer(Modifier.height(12.dp))
                            Text("Stockfish is analysing your game…", color = Ivory)
                        }
                    }
                    reviewResult != null -> GameReviewScreen(
                        result = reviewResult!!,
                        whiteName = playerProfile?.name ?: "You",
                        blackName = if (computerMode) "Honey's Gambit AI" else "Player 2",
                        onBack = { showReviewScreen = false }
                    )
                    else -> Column(Modifier.fillMaxSize().background(Night).padding(24.dp), verticalArrangement = Arrangement.Center) {
                        Text("Game review unavailable", color = Ivory, fontWeight = FontWeight.Bold)
                        Text(reviewError, color = Ivory)
                        Button(onClick = { reviewResult = null; reviewAttempt++ }, colors = ButtonDefaults.buttonColors(containerColor = Gold)) {
                            Text("Try again", color = Night)
                        }
                        TextButton(onClick = { showReviewScreen = false }) { Text("Back to game", color = Gold) }
                    }
                }
            } else {
                val checkedKingSquare = if (chess.isKingAttacked) {
                    val king = if (whiteTurn) Piece.WHITE_KING else Piece.BLACK_KING
                    Square.values().firstOrNull { chess.getPiece(it) == king }
                } else null
                val gameHeading = when {
                    chess.isMated -> "CHECKMATE"
                    chess.isStaleMate || chess.isDraw -> "DRAW"
                    flagFall -> "TIME OUT"
                    manualGameOver == "Draw agreed" -> "DRAW"
                    manualGameOver != null -> "RESIGNATION"
                    else -> "GAME OVER"
                }
                val gameResult = when {
                    chess.isMated -> if (whiteTurn) "Black Wins" else "White Wins"
                    chess.isStaleMate -> "Draw by stalemate"
                    chess.isDraw -> "Draw"
                    flagFall -> if (whiteTurn) "Black Wins on time" else "White Wins on time"
                    manualGameOver != null -> manualGameOver!!
                    else -> "The game has ended"
                }
                GamePlayScreen(
                    board = chess,
                    whiteName = playerProfile?.name ?: "You",
                    whiteInitials = playerProfile?.initials ?: "Y",
                    blackName = if (computerMode) "Honey's Gambit AI" else "Player 2",
                    blackInitials = if (computerMode) "AI" else "P2",
                    whiteSeconds = whiteSeconds,
                    blackSeconds = blackSeconds,
                    whiteToMove = whiteTurn,
                    flipped = flipped,
                    selectedIndex = selected,
                    legalDestinations = destinations,
                    lastMoveSquares = lastMoveSquares,
                    checkedKingSquare = checkedKingSquare,
                    isCheck = chess.isKingAttacked,
                    engineThinking = engineThinking,
                    gameFinished = gameOver,
                    gameOverHeading = gameHeading,
                    gameOverResult = gameResult,
                    moveHistory = moveHistory.toList(),
                    whiteCountry = playerProfile?.country.orEmpty(),
                    blackCountry = if (computerMode) "Computer" else "Pakistan",
                    whiteCapturedPieces = whiteCaptured.joinToString(" ") { pieceGlyph(it) },
                    blackCapturedPieces = blackCaptured.joinToString(" ") { pieceGlyph(it) },
                    whiteMaterialAdvantage = (whiteCaptured.sumOf { materialValue(it) } - blackCaptured.sumOf { materialValue(it) }).coerceAtLeast(0),
                    blackMaterialAdvantage = (blackCaptured.sumOf { materialValue(it) } - whiteCaptured.sumOf { materialValue(it) }).coerceAtLeast(0),
                    allowBoardInput = !computerMode || whiteTurn,
                    moveCount = moves,
                    onSquareTap = { index ->
                        if (!gameOver && (!computerMode || whiteTurn)) {
                            val piece = chess.getPiece(squareAt(index))
                            if (selected == -1) {
                                if (piece != Piece.NONE && piece.name.startsWith(if (whiteTurn) "WHITE" else "BLACK")) selected = index
                            } else if (selected == index) {
                                selected = -1
                            } else {
                                val target = squareAt(index)
                                val from = squareAt(selected)
                                val chosenMove = legalMoves.firstOrNull { it.from == from && it.to == target }
                                if (chosenMove != null) {
                                    positionHistory.add(chess.fen)
                                    clockHistory.add(whiteSeconds to blackSeconds)
                                    captureHistory.add(whiteCaptured.toList() to blackCaptured.toList())
                                    val takenPiece = chess.getPiece(chosenMove.to)
                                    if (takenPiece != Piece.NONE) {
                                        if (whiteTurn) whiteCaptured.add(takenPiece) else blackCaptured.add(takenPiece)
                                    }
                                    val moveText = "${chosenMove.from.toString().lowercase()}–${chosenMove.to.toString().lowercase()}"
                                    val fenBefore = chess.fen
                                    val sideBefore = if (chess.sideToMove.name == "WHITE") ChessSide.WHITE else ChessSide.BLACK
                                    val movingPiece = chess.getPiece(chosenMove.from)
                                    val capturedPiece = chess.getPiece(chosenMove.to)
                                    val uciMove = chosenMove.toString().lowercase()
                                    moveHistory.add("${if (whiteTurn) "White" else "Black"}: $moveText")
                                    chess.doMove(chosenMove)
                                    reviewMoves.add(ReviewMoveInput(
                                        moveNumber = moves / 2 + 1,
                                        side = sideBefore,
                                        san = uciMove,
                                        uci = uciMove,
                                        fenBefore = fenBefore,
                                        fenAfter = chess.fen,
                                        movingPieceValue = materialValue(movingPiece),
                                        capturedPieceValue = materialValue(capturedPiece)
                                    ))
                                    moves++
                                    lastMove = moveText
                                    selected = -1
                                    positionVersion++
                                    updateStatus()
                                    playChessFeedback(context, when {
                                        chess.isMated -> "checkmate"
                                        chess.isKingAttacked -> "check"
                                        else -> "move"
                                    })
                                } else if (piece != Piece.NONE && piece.name.startsWith(if (whiteTurn) "WHITE" else "BLACK")) {
                                    selected = index
                                } else selected = -1
                            }
                        }
                    },
                    onFlipBoard = { selected = -1; flipped = !flipped },
                    onUndo = { undoMove() },
                    onResign = { manualGameOver = if (whiteTurn) "White resigned · Black Wins" else "Black resigned · White Wins" },
                    onOfferDraw = { manualGameOver = "Draw agreed" },
                    onReturnToDashboard = { manualGameOver = null; showMenu = true },
                    onReview = { reviewResult = null; reviewError = ""; showReviewScreen = true },
                    onRematch = { resetGame() },
                    onNewFiveMinute = { selectedMinutes = 5; resetGame() }
                )
            }
        }
    }
}
