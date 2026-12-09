package com.honeysgambit.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val HG_Espresso = Color(0xFF211711)
private val HG_EspressoDark = Color(0xFF160F0B)
private val HG_Panel = Color(0xFF302219)
private val HG_Gold = Color(0xFFF2A93B)
private val HG_Ivory = Color(0xFFFFF4E3)
private val HG_Muted = Color(0xFFC8B9A6)
private val HG_Green = Color(0xFF42B879)
private val HG_Red = Color(0xFFE36A61)

private enum class HGTab { HOME, PUZZLES, LEARN, WATCH, PROFILE }

@Composable
internal fun HoneyChessMainScreen(
    profile: LoveMatchRepository.PlayerProfile,
    onPlayChess: () -> Unit,
    onPlayWithLove: () -> Unit,
    onComputer: () -> Unit,
    onPuzzles: () -> Unit,
    onLearn: () -> Unit,
    onWatch: () -> Unit,
    onSettings: () -> Unit,
    onOurStory: () -> Unit,
    onLogout: () -> Unit
) {
    var tab by remember { mutableStateOf(HGTab.HOME) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = .72f),
        drawerContent = {
            HoneySidebar(
                onClose = { scope.launch { drawerState.close() } },
                onProfile = { tab = HGTab.PROFILE; scope.launch { drawerState.close() } },
                onStats = { tab = HGTab.PROFILE; scope.launch { drawerState.close() } },
                onTheme = { scope.launch { drawerState.close() }; onSettings() },
                onSettings = { scope.launch { drawerState.close() }; onSettings() },
                onAwards = { scope.launch { drawerState.close() }; onWatch() },
                onFriends = { scope.launch { drawerState.close() }; onPlayWithLove() },
                onMessages = { scope.launch { drawerState.close() }; onPlayWithLove() },
                onLogout = onLogout
            )
        }
    ) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(R.drawable.wood_bg),
                contentDescription = "Dark wood background",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(Modifier.fillMaxSize().background(HG_EspressoDark.copy(alpha = .58f)))

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                bottomBar = {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Color.Black.copy(alpha = .72f))
                            .navigationBarsPadding()
                            .padding(start = 13.dp, end = 13.dp, top = 9.dp, bottom = 5.dp)
                    ) {
                        Button(
                            onClick = onPlayChess,
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HG_Gold,
                                contentColor = HG_EspressoDark
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Play", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        NavigationBar(
                            containerColor = Color.Black.copy(alpha = .70f),
                            contentColor = HG_Ivory,
                            tonalElevation = 0.dp,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        ) {
                            val entries = listOf(
                                Triple("Home", Icons.Default.Home, HGTab.HOME),
                                Triple("Puzzles", Icons.Default.Extension, HGTab.PUZZLES),
                                Triple("Learn", Icons.Default.School, HGTab.LEARN),
                                Triple("Watch", Icons.Default.OndemandVideo, HGTab.WATCH),
                                Triple("More", Icons.Default.MoreHoriz, null)
                            )
                            entries.forEach { (label, icon, destination) ->
                                NavigationBarItem(
                                    selected = destination != null && tab == destination,
                                    onClick = {
                                        if (destination == null) scope.launch { drawerState.open() }
                                        else tab = destination
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, fontSize = 10.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = HG_Gold,
                                        selectedTextColor = HG_Gold,
                                        unselectedIconColor = HG_Muted,
                                        unselectedTextColor = HG_Muted,
                                        indicatorColor = HG_Panel
                                    )
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (tab) {
                        HGTab.HOME -> HoneyHomeScreen(
                            profile = profile,
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onProfile = { tab = HGTab.PROFILE },
                            onPlayWithLove = onPlayWithLove,
                            onComputer = onComputer,
                            onPuzzles = onPuzzles,
                            onLearn = onLearn
                        )
                        HGTab.PROFILE -> HoneyProfileScreen(profile = profile, onBack = { tab = HGTab.HOME })
                        HGTab.PUZZLES -> HoneyFeatureScreen("Puzzles", "Sharpen your tactics with daily chess challenges.", Icons.Default.Extension)
                        HGTab.LEARN -> HoneyFeatureScreen("Learn", "Explore openings, strategy and guided lessons.", Icons.Default.School)
                        HGTab.WATCH -> HoneyFeatureScreen("Watch", "Follow featured games and chess analysis.", Icons.Default.OndemandVideo)
                    }
                }
            }
        }
    }
}

@Composable
private fun HoneySidebar(
    onClose: () -> Unit,
    onProfile: () -> Unit,
    onStats: () -> Unit,
    onTheme: () -> Unit,
    onAwards: () -> Unit,
    onFriends: () -> Unit,
    onMessages: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.fillMaxHeight().width(310.dp),
        drawerContainerColor = HG_EspressoDark,
        drawerContentColor = HG_Ivory
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 17.dp)) {
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("HONEY'S GAMBIT", color = HG_Gold, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Love at first checkmate", color = HG_Muted, fontSize = 11.sp)
                }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close menu", tint = HG_Ivory) }
            }
            Spacer(Modifier.height(20.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onAwards),
                shape = RoundedCornerShape(16.dp),
                color = HG_Panel
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Diamond, null, tint = HG_Gold, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Support Honey's Gambit", color = HG_Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Help us make every move better.", color = HG_Muted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(23.dp))
            Text("YOUR ACCOUNT", color = HG_Muted, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            HoneySidebarItem(Icons.Default.QueryStats, "Stats", Color(0xFF70D69B), onStats)
            HoneySidebarItem(Icons.Default.Person, "Profile", Color(0xFF66B6E8), onProfile)
            HoneySidebarItem(Icons.Default.Palette, "Theme", Color(0xFFFFAA73), onTheme)
            HoneySidebarItem(Icons.Default.EmojiEvents, "Awards", Color(0xFFFFC45C), onAwards)
            HoneySidebarItem(Icons.Default.People, "Friends", Color(0xFF75C5D6), onFriends)
            HoneySidebarItem(Icons.Default.Mail, "Messages", Color(0xFFCE9AE8), onMessages)
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = HG_Ivory.copy(alpha = .12f))
            Spacer(Modifier.height(12.dp))
            HoneySidebarItem(Icons.Default.Settings, "Settings", Color(0xFFB7B7C8), onSettings)
            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = HG_Ivory.copy(alpha = .12f))
            HoneySidebarItem(Icons.Default.Logout, "Log out", HG_Red, onLogout)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HoneySidebarItem(icon: ImageVector, title: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick).padding(horizontal = 7.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(16.dp))
        Text(title, color = HG_Ivory, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, null, tint = HG_Muted.copy(alpha = .5f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun HoneyHomeScreen(
    profile: LoveMatchRepository.PlayerProfile,
    onOpenMenu: () -> Unit,
    onProfile: () -> Unit,
    onPlayWithLove: () -> Unit,
    onComputer: () -> Unit,
    onPuzzles: () -> Unit,
    onLearn: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = 10.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(43.dp).clip(CircleShape).background(HG_Panel)
                        .border(1.dp, HG_Gold, CircleShape).clickable(onClick = onProfile),
                    contentAlignment = Alignment.Center
                ) { Text(profile.initials.ifBlank { "Y" }.take(2), color = HG_Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                IconButton(onClick = onOpenMenu) { Icon(Icons.Default.Menu, "Open menu", tint = HG_Ivory) }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("HONEY'S GAMBIT", color = HG_Gold, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Text("LOVE AT FIRST CHECKMATE", color = HG_Muted, fontSize = 8.sp, letterSpacing = 1.2.sp)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenMenu) { Icon(Icons.Default.EmojiEvents, "Awards", tint = HG_Gold) }
                IconButton(onClick = onPlayWithLove) { Icon(Icons.Default.People, "Friends", tint = HG_Ivory) }
            }
        }
        item {
            Column {
                Text("Welcome back, ${profile.name}", color = HG_Ivory, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Ready to make your next move?", color = HG_Muted, fontSize = 13.sp)
            }
        }
        item {
            HoneyDashboardListItem("Recommended Match", "Similar Skill", "Rating 400", Icons.Default.SportsEsports, HG_Gold, onComputer)
        }
        item {
            HoneyDashboardListItem("Play with my Love", "A private match, wherever you are.", "Invite your favourite opponent", Icons.Default.Favorite, Color(0xFFE9899D), onPlayWithLove)
        }
        item {
            HoneyDashboardListItem("Daily Puzzle", "Train your tactical vision", "A new challenge awaits", Icons.Default.Extension, Color(0xFF76C7D6), onPuzzles)
        }
        item {
            HoneyDashboardListItem("Learn Chess", "Openings, tactics and strategy", "Build your skills", Icons.Default.School, Color(0xFF8CCB94), onLearn)
        }
        item { Text("YOUR CHESS JOURNEY", color = HG_Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp) }
        item {
            HoneyDashboardListItem("Game Archive", "Review your previous matches", "Track your progress", Icons.Default.History, Color(0xFFB99CE8), onProfile)
        }
    }
}

@Composable
private fun HoneyDashboardListItem(
    title: String, subtitle: String, tertiary: String, icon: ImageVector, iconTint: Color, onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = .22f)).clickable(onClick = onClick).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(80.dp).clip(RoundedCornerShape(11.dp)).background(HG_Panel)
                .border(1.dp, HG_Gold.copy(alpha = .55f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = iconTint, modifier = Modifier.size(37.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = HG_Ivory, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = HG_Muted, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(tertiary, color = HG_Gold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.Default.ChevronRight, null, tint = HG_Gold)
    }
}

@Composable
private fun HoneyProfileScreen(profile: LoveMatchRepository.PlayerProfile, onBack: () -> Unit) {
    data class Stat(val title: String, val value: String, val icon: ImageVector, val color: Color)
    data class Game(val name: String, val won: Boolean, val accuracy: String)
    val stats = listOf(
        Stat("Puzzles", "—", Icons.Default.Extension, Color(0xFF68C8DB)),
        Stat("Blitz", "—", Icons.Default.FlashOn, HG_Gold),
        Stat("Daily", "—", Icons.Default.CalendarToday, Color(0xFF83CE9B))
    )
    val games = listOf(
        Game("NoveVentas", true, "92%"),
        Game("ChessKnight", false, "78%"),
        Game("GoldenKing", true, "89%"),
        Game("RoyalBishop", true, "95%")
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = HG_Ivory) }
                Text("Player Profile", color = HG_Ivory, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(104.dp).clip(CircleShape).background(HG_Panel).border(3.dp, HG_Gold, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(profile.initials.ifBlank { "Y" }.take(2), color = HG_Gold, fontSize = 42.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(12.dp))
                Text(profile.name, color = HG_Ivory, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("${profile.country}  •  Honey's Gambit player", color = HG_Muted, fontSize = 12.sp)
            }
        }
        item { Text("YOUR STATISTICS", color = HG_Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                items(stats) { stat ->
                    Surface(Modifier.width(138.dp), color = HG_Panel, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Icon(stat.icon, null, tint = stat.color, modifier = Modifier.size(27.dp))
                            Spacer(Modifier.height(9.dp))
                            Text(stat.value, color = HG_Ivory, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                            Text(stat.title, color = HG_Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item { Text("GAME ARCHIVE", color = HG_Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp) }
        items(games) { game ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = .23f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background((if (game.won) HG_Green else HG_Red).copy(alpha = .18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (game.won) "+" else "−", color = if (game.won) HG_Green else HG_Red, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(11.dp))
                Box(Modifier.size(40.dp).clip(CircleShape).background(HG_Panel).border(1.dp, HG_Gold.copy(alpha = .45f), CircleShape), contentAlignment = Alignment.Center) {
                    Text(game.name.take(1), color = HG_Gold, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(game.name, color = HG_Ivory, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(if (game.won) "Victory" else "Defeat", color = if (game.won) HG_Green else HG_Red, fontSize = 11.sp)
                }
                Text(game.accuracy, color = HG_Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HoneyFeatureScreen(title: String, subtitle: String, icon: ImageVector) {
    Column(
        Modifier.fillMaxSize().padding(25.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = HG_Gold, modifier = Modifier.size(62.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, color = HG_Ivory, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = HG_Muted, fontSize = 14.sp)
    }
}
