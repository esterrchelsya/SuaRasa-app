package com.pjbl.suarasa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.navArgument
import androidx.activity.compose.BackHandler
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.pjbl.suarasa.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleWeeklyRatingRecalculate(this)
        setContent {
            SuaRasaTheme {
                val navController = rememberNavController()
                val auth = FirebaseAuth.getInstance()

                Surface(modifier = Modifier.fillMaxSize(), color = KremMuda) {
                    NavHost(navController = navController, startDestination = "splash") {
                        composable("splash") {
                            LoadingPage(onTimeout = {
                                if (auth.currentUser != null) {
                                    navController.navigate("main_layout") { popUpTo("splash") { inclusive = true } }
                                } else {
                                    navController.navigate("onboarding") { popUpTo("splash") { inclusive = true } }
                                }
                            })
                        }

                        composable("onboarding") {
                            OnboardingPage(onMulaiClick = {
                                navController.navigate("main_layout") { popUpTo("onboarding") { inclusive = true } }
                            })
                        }

                        composable("auth") {
                            AuthScreen(onAuthSuccess = {
                                navController.navigate("main_layout") {
                                    popUpTo(0) { inclusive = true }
                                    launchSingleTop = true
                                }
                            })
                        }

                        composable(
                            route = "main_layout?tab={tab}",
                            arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                        ) { backStackEntry ->
                            val initialTab = backStackEntry.arguments?.getInt("tab") ?: 0
                            SuaRasaAppLayout(parentNavController = navController, initialTab = initialTab)
                        }

                        composable(
                            route = "category_page/{categoryName}",
                            arguments = listOf(navArgument("categoryName") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val name = backStackEntry.arguments?.getString("categoryName") ?: ""
                            CategoryPage(
                                categoryName = name,
                                navController = navController,
                                onBacaClick = { c ->
                                    navController.navigate("detail/${c.id}")
                                }
                            )
                        }

                        composable(
                            route = "detail/{storyId}",
                            arguments = listOf(navArgument("storyId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("storyId") ?: ""
                            DetailScreen(storyId = id, navController = navController)
                        }

                        composable(
                            route = "reading/{storyId}",
                            arguments = listOf(navArgument("storyId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("storyId") ?: ""
                            ReadingScreen(storyId = id, navController = navController)
                        }

                        composable("reading_history") {
                            ReadingHistoryScreen(navController = navController)
                        }
                    }
                }
            }
        }
    }
}

// ─── Banner "Tidak Ada Internet" ──────────────────────────────────────────────

@Composable
fun NoInternetBanner(isConnected: Boolean) {
    // Tampilkan banner merah saat offline, banner hijau sebentar saat kembali online
    var showReconnected by remember { mutableStateOf(false) }
    var prevConnected by remember { mutableStateOf(true) }

    LaunchedEffect(isConnected) {
        if (!prevConnected && isConnected) {
            // Baru saja kembali online → tampilkan banner "Kembali Online" 2 detik
            showReconnected = true
            delay(2500)
            showReconnected = false
        }
        prevConnected = isConnected
    }

    // Banner OFFLINE
    AnimatedVisibility(
        visible = !isConnected,
        enter = expandVertically(animationSpec = tween(300)) + fadeIn(tween(300)),
        exit  = shrinkVertically(animationSpec = tween(300)) + fadeOut(tween(300))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFB00020))
                .padding(vertical = 10.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.SignalWifiOff,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Tidak ada koneksi internet",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    // Banner ONLINE KEMBALI
    AnimatedVisibility(
        visible = showReconnected,
        enter = expandVertically(animationSpec = tween(300)) + fadeIn(tween(300)),
        exit  = shrinkVertically(animationSpec = tween(300)) + fadeOut(tween(300))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF388E3C))
                .padding(vertical = 10.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Wifi,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Koneksi kembali tersambung",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ─── App Layout Utama ─────────────────────────────────────────────────────────

@Composable
fun SuaRasaAppLayout(parentNavController: androidx.navigation.NavController, initialTab: Int = 0) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }

    val navBackStackEntry by parentNavController.currentBackStackEntryAsState()
    LaunchedEffect(navBackStackEntry) {
        val returnTab = navBackStackEntry?.savedStateHandle?.get<Int>("returnTab")
        if (returnTab != null) {
            selectedTab = returnTab
            navBackStackEntry?.savedStateHandle?.remove<Int>("returnTab")
        }
    }

    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val currentUser = auth.currentUser

    var userName by remember { mutableStateOf<String?>(null) }
    var userAvatarUrl by remember { mutableStateOf("") }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            db.collection("users").document(currentUser.uid).addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    userName = snapshot.getString("nama") ?: "Pengguna"
                    userAvatarUrl = snapshot.getString("profileImage") ?: ""
                }
            }
        }
    }

    // ── Connectivity Observer ──────────────────────────────────────────────────
    val context = LocalContext.current
    val isConnected by context.observeConnectivity().collectAsState(initial = true)

    Scaffold(
        topBar = {
            // Banner tampil di bawah status bar, di atas semua konten
            NoInternetBanner(isConnected = isConnected)
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 12.dp,
            ) {
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Home, "Beranda") },
                    label = { Text("Beranda", fontSize = 12.sp) },
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CokelatTua,
                        selectedTextColor = CokelatTua,
                        indicatorColor = CokelatTua.copy(alpha = 0.1f)
                    )
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Outlined.LibraryBooks, "Koleksi") },
                    label = { Text("Koleksi", fontSize = 12.sp) },
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CokelatTua,
                        selectedTextColor = CokelatTua,
                        indicatorColor = CokelatTua.copy(alpha = 0.1f)
                    )
                )
                NavigationBarItem(
                    icon = {
                        Icon(
                            if (selectedTab == 2) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents,
                            "Pencapaian"
                        )
                    },
                    label = { Text("Pencapaian", fontSize = 12.sp) },
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CokelatTua,
                        selectedTextColor = CokelatTua,
                        indicatorColor = CokelatTua.copy(alpha = 0.1f)
                    )
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Outlined.Person, "Profil") },
                    label = { Text("Profil", fontSize = 12.sp) },
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CokelatTua,
                        selectedTextColor = CokelatTua,
                        indicatorColor = CokelatTua.copy(alpha = 0.1f)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomePage(
                    navController = parentNavController,
                    userName = userName,
                    profileImageUrl = userAvatarUrl,
                    isConnected = isConnected,
                    onCategoryClick = { k ->
                        parentNavController.currentBackStackEntry?.savedStateHandle?.set("returnTab", selectedTab)
                        parentNavController.navigate("category_page/$k")
                    },
                    onBacaClick = { c ->
                        parentNavController.currentBackStackEntry?.savedStateHandle?.set("returnTab", selectedTab)
                        parentNavController.navigate("detail/${c.id}")
                    },
                    onProfileClick = { selectedTab = 3 }
                )
                1 -> {
                    if (currentUser == null) {
                        GuestPlaceholder("Simpan cerita favoritmu di Koleksi", parentNavController)
                    } else {
                        CollectionScreen(navController = parentNavController)
                    }
                }
                2 -> {
                    if (currentUser == null) {
                        GuestPlaceholder("Masuk untuk melihat pencapaianmu", parentNavController)
                    } else {
                        AchievementScreen()
                    }
                }
                3 -> {
                    if (currentUser == null) {
                        GuestPlaceholder("Masuk untuk melihat profil pribadimu", parentNavController)
                    } else {
                        ProfileScreen(
                            onLogout = {
                                auth.signOut()
                                parentNavController.navigate("splash") { popUpTo(0) { inclusive = true } }
                            },
                            navController = parentNavController
                        )
                    }
                }
            }
        }
    }
}

// ─── Guest Placeholder ────────────────────────────────────────────────────────

@Composable
fun GuestPlaceholder(pesan: String, navController: androidx.navigation.NavController) {
    Column(
        modifier = Modifier.fillMaxSize().background(KremMuda).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.Person, null, modifier = Modifier.size(80.dp), tint = Color.Gray)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Belum Masuk Akun", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
        Text(pesan, textAlign = TextAlign.Center, color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = { navController.navigate("auth") { launchSingleTop = true } },
            colors = ButtonDefaults.buttonColors(containerColor = CokelatTua),
            shape = RoundedCornerShape(50.dp)
        ) {
            Text("Masuk Sekarang", color = Color.White)
        }
    }
}

// ─── Loading / Splash Page ────────────────────────────────────────────────────

@Composable
fun LoadingPage(onTimeout: () -> Unit) {
    LaunchedEffect(Unit) { delay(3000); onTimeout() }
    Box(modifier = Modifier.fillMaxSize().background(KremMuda)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val topLeft = Offset(0f, 0f)
            drawCircle(color = CokelatTua.copy(alpha = 0.12f), radius = 520f, center = topLeft, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
            drawCircle(color = CokelatTua.copy(alpha = 0.18f), radius = 400f, center = topLeft, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
            drawCircle(color = CokelatTua.copy(alpha = 0.08f), radius = 300f, center = topLeft)
            drawCircle(color = CokelatTua.copy(alpha = 0.18f), radius = 180f, center = topLeft)
            drawCircle(color = CokelatTua.copy(alpha = 0.55f), radius = 90f,  center = topLeft)

            val botRight = Offset(w, h)
            drawCircle(color = CokelatTua.copy(alpha = 0.12f), radius = 520f, center = botRight, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
            drawCircle(color = CokelatTua.copy(alpha = 0.18f), radius = 400f, center = botRight, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
            drawCircle(color = CokelatTua.copy(alpha = 0.08f), radius = 300f, center = botRight)
            drawCircle(color = CokelatTua.copy(alpha = 0.18f), radius = 180f, center = botRight)
            drawCircle(color = CokelatTua.copy(alpha = 0.55f), radius = 90f,  center = botRight)

            val topRight = Offset(w, 0f)
            drawCircle(color = CokelatTua.copy(alpha = 0.10f), radius = 220f, center = topRight, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
            drawCircle(color = CokelatTua.copy(alpha = 0.07f), radius = 140f, center = topRight)
            drawCircle(color = CokelatTua.copy(alpha = 0.22f), radius = 70f,  center = topRight)

            val botLeft = Offset(0f, h)
            drawCircle(color = CokelatTua.copy(alpha = 0.10f), radius = 220f, center = botLeft, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
            drawCircle(color = CokelatTua.copy(alpha = 0.07f), radius = 140f, center = botLeft)
            drawCircle(color = CokelatTua.copy(alpha = 0.22f), radius = 70f,  center = botLeft)

            drawCircle(color = CokelatTua.copy(alpha = 0.20f), radius = 10f, center = Offset(30f, h / 2f))
            drawCircle(color = CokelatTua.copy(alpha = 0.13f), radius = 6f,  center = Offset(50f, h / 2f + 50f))
            drawCircle(color = CokelatTua.copy(alpha = 0.20f), radius = 10f, center = Offset(w - 30f, h / 2f))
            drawCircle(color = CokelatTua.copy(alpha = 0.13f), radius = 6f,  center = Offset(w - 50f, h / 2f - 50f))
        }
        Image(
            painter = painterResource(id = R.drawable.logo_suarasa),
            contentDescription = "Logo",
            modifier = Modifier.size(230.dp).align(Alignment.Center)
        )
    }
}

// ─── Onboarding Page ──────────────────────────────────────────────────────────

@Composable
fun OnboardingPage(onMulaiClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(KremMuda)) {

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val topLeft = androidx.compose.ui.geometry.Offset(0f, 0f)
            drawCircle(color = CokelatTua.copy(alpha = 0.07f), radius = 260f, center = topLeft)
            drawCircle(color = CokelatTua.copy(alpha = 0.12f), radius = 140f, center = topLeft)
            drawCircle(color = CokelatTua.copy(alpha = 0.22f), radius = 65f,  center = topLeft)
            val botRight = androidx.compose.ui.geometry.Offset(w, h)
            drawCircle(color = CokelatTua.copy(alpha = 0.07f), radius = 260f, center = botRight)
            drawCircle(color = CokelatTua.copy(alpha = 0.12f), radius = 140f, center = botRight)
            drawCircle(color = CokelatTua.copy(alpha = 0.22f), radius = 65f,  center = botRight)
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.72f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_suarasa),
                    contentDescription = "Logo",
                    modifier = Modifier.fillMaxWidth(0.65f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Mulai perjalananmu",
                        style = TextStyle(
                            fontSize = 13.sp,
                            color = CokelatTeks.copy(alpha = 0.4f),
                            textAlign = TextAlign.Center
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onMulaiClick,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CokelatTua),
                        shape = RoundedCornerShape(50.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Text(
                            "MULAI",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 3.sp
                        )
                    }
                }
            }
        }
    }
}