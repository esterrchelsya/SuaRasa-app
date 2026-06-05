package com.pjbl.suarasa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import com.pjbl.suarasa.ui.theme.KremMuda
import com.pjbl.suarasa.ui.theme.CokelatTua
import com.pjbl.suarasa.ui.theme.CokelatTeks

// ─── Konstanta default avatar ─────────────────────────────────────────────────
const val DEFAULT_AVATAR_URL = "https://i.ibb.co.com/xtfRkRxN/Timun-Mas.jpg"

// ─── Avatar data ──────────────────────────────────────────────────────────────

data class AvatarItem(
    val url: String,
    val name: String,
    val price: Int,       // 0 = gratis
    val isComingSoon: Boolean = false
)

val avatarCatalog = listOf(
    // Gratis
    AvatarItem("https://i.ibb.co.com/xtfRkRxN/Timun-Mas.jpg",    "Timun Mas",    0),
    AvatarItem("https://i.ibb.co.com/LXkrb9x1/Malin-Kundang.jpg", "Malin Kundang", 0),
    AvatarItem("https://i.ibb.co.com/C3vfPtpb/Gatot-Kaca.jpg",    "Gatot Kaca",   0),
    // Berbayar — dari 6 foto yang ada
    AvatarItem("https://i.ibb.co.com/vvsFXDkc/Bawang-Merah.jpg",  "Bawang Merah", 20),
    AvatarItem("https://i.ibb.co.com/tpLNt00K/Sangkuriang.jpg",   "Sangkuriang",  35),
    AvatarItem("https://i.ibb.co.com/v47sKXQT/Dewi-Sri.jpg",      "Dewi Sri",     50),

    // Berbayar — coming soon (url placeholder, nanti ganti)
    AvatarItem("", "Roro Jonggrang",  15, isComingSoon = true),
    AvatarItem("", "Lutung Kasarung", 25, isComingSoon = true),
    AvatarItem("", "Keong Mas",       25, isComingSoon = true),
    AvatarItem("", "Jaka Tarub",      40, isComingSoon = true),
    AvatarItem("", "Putri Mandalika", 40, isComingSoon = true),
    AvatarItem("", "Si Pitung",       60, isComingSoon = true),
    AvatarItem("", "Nyi Roro Kidul",  80, isComingSoon = true),
    AvatarItem("", "Prabu Siliwangi", 80, isComingSoon = true),
    AvatarItem("", "Srikandi",       100, isComingSoon = true),
)

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun ProfileScreen(onLogout: () -> Unit, navController: androidx.navigation.NavController) {
    val auth = FirebaseAuth.getInstance()
    val db   = FirebaseFirestore.getInstance()
    val uid  = auth.currentUser?.uid

    var userName          by remember { mutableStateOf("Memuat...") }
    var profileUrl        by remember { mutableStateOf("") }
    var showDialog        by remember { mutableStateOf(false) }
    var showLogoutDialog  by remember { mutableStateOf(false) }
    var currentBadgeTitle by remember { mutableStateOf("") }
    var readCount         by remember { mutableIntStateOf(0) }
    var coins             by remember { mutableIntStateOf(0) }
    var unlockedAvatar   by remember { mutableStateOf<List<String>>(emptyList()) }
    var achievements      by remember { mutableStateOf<List<Achievement>>(emptyList()) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope             = rememberCoroutineScope()

    LaunchedEffect(uid) {
        if (uid != null) {
            db.collection("users").document(uid).addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    userName   = doc.getString("nama") ?: "Pengguna"
                    profileUrl = doc.getString("profileImage") ?: ""
                    readCount  = (doc.getLong("totalRead") ?: 0L).toInt()
                    coins      = (doc.getLong("coins") ?: 0L).toInt()
                    @Suppress("UNCHECKED_CAST")
                    unlockedAvatar = (doc.get("unlockedAvatars") as? List<String>) ?: emptyList()
                }
            }
        }
        db.collection("achievements").addSnapshotListener { snap, _ ->
            achievements = snap?.documents?.mapNotNull { d ->
                d.toObject(Achievement::class.java)?.copy(id = d.id)
            }?.sortedBy { it.order } ?: emptyList()
        }
    }

    LaunchedEffect(readCount, achievements) {
        currentBadgeTitle = currentBadge(achievements, readCount)?.title ?: ""
    }

    Scaffold(
        containerColor = KremMuda,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().background(KremMuda).padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Profil", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = CokelatTeks,
                modifier = Modifier.padding(top = 24.dp))
            Spacer(Modifier.height(16.dp))

            // Foto Profil
            Box(contentAlignment = Alignment.BottomEnd, modifier = Modifier.clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { showDialog = true }) {
                AsyncImage(
                    model = profileUrl.ifEmpty { DEFAULT_AVATAR_URL },
                    contentDescription = null,
                    modifier = Modifier.size(110.dp).clip(CircleShape).border(3.dp, Color.White, CircleShape),
                    contentScale = ContentScale.Crop,
                    error = painterResource(R.drawable.blank_profile),
                )
                Box(
                    modifier = Modifier.size(32.dp).background(CokelatTua, CircleShape)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            // Badge + Nama
            if (currentBadgeTitle.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(50), color = Color(0xFFE5A353).copy(alpha = 0.2f)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.EmojiEvents, null, tint = Color(0xFFE5A353), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(currentBadgeTitle, fontSize = 12.sp, color = Color(0xFFE5A353), fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }
            Text(userName, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = CokelatTeks,
                modifier = Modifier.padding(top = 4.dp))

            Spacer(Modifier.height(16.dp))

            // Statistik ringkas
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Dibaca
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFFFFF3E0), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = Color(0xFFE5A353),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text("$readCount", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CokelatTeks)
                            Text("Dibaca", fontSize = 12.sp, color = Color.Gray)
                        }
                    }

                    VerticalDivider(
                        modifier = Modifier
                            .height(56.dp)
                            .align(Alignment.CenterVertically),
                        color = Color.LightGray.copy(alpha = 0.4f)
                    )

                    // Koin
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFFFFFDE7), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🪙", fontSize = 18.sp)
                        }
                        Column {
                            Text("$coins", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CokelatTeks)
                            Text("Koin", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Menu
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    ProfileMenuItem(Icons.Default.History, "Riwayat Bacaan") {
                        navController.navigate("reading_history")
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier.fillMaxWidth().padding(8.dp).height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Keluar Akun", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        } // end Column
    } // end Scaffold

    // Dialog Pilih Avatar
    if (showDialog) {
        AvatarPickerDialog(
            profileUrl   = profileUrl,
            coins        = coins,
            unlockedAvatar = unlockedAvatar,
            onDismiss    = { showDialog = false },
            onSelect     = { url ->
                if (uid != null) db.collection("users").document(uid).update("profileImage", url)
                showDialog = false
            },
            onUnlock     = { avatar ->
                if (uid != null && coins >= avatar.price) {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "coins"           to FieldValue.increment(-avatar.price.toLong()),
                            "unlockedAvatars" to FieldValue.arrayUnion(avatar.url),
                            "profileImage"    to avatar.url
                        )
                    ).addOnSuccessListener {
                        showDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = "${avatar.name} berhasil dipakai!",
                                duration = androidx.compose.material3.SnackbarDuration.Short
                            )
                        }
                    }
                }
            }
        )
    }

    // ── Dialog Logout ─────────────────────────────────────────────────────────
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            icon = { Icon(Icons.Default.Logout, null, tint = Color(0xFFEF5350), modifier = Modifier.size(32.dp)) },
            title = { Text("Keluar Akun", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = CokelatTeks) },
            text = {
                Text("Apakah kamu yakin ingin keluar dari akun ini?",
                    fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center)
            },
            confirmButton = {
                Button(
                    onClick = { showLogoutDialog = false; auth.signOut(); onLogout() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350)),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Ya, Keluar", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLogoutDialog = false },
                    shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, CokelatTua)) {
                    Text("Batal", color = CokelatTua, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

// ─── Avatar Picker Dialog ─────────────────────────────────────────────────────

@Composable
fun AvatarPickerDialog(
    profileUrl: String,
    coins: Int,
    unlockedAvatar: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onUnlock: (AvatarItem) -> Unit
) {
    var showConfirm   by remember { mutableStateOf<AvatarItem?>(null) }
    var showNotEnough by remember { mutableStateOf<AvatarItem?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pilih Avatar", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = CokelatTeks)
                    Surface(shape = RoundedCornerShape(50), color = Color(0xFFFFF8E1),
                        border = BorderStroke(1.dp, Color(0xFFFFD54F))) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("🪙", fontSize = 12.sp)
                            Spacer(Modifier.width(3.dp))
                            Text("$coins", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(avatarCatalog) { avatar ->
                        val isFree      = avatar.price == 0
                        val isUnlocked  = isFree || unlockedAvatar.contains(avatar.url)
                        val effectiveProfileUrl = profileUrl.ifEmpty { DEFAULT_AVATAR_URL }
                        val isSelected  = !avatar.isComingSoon && effectiveProfileUrl == avatar.url
                        val canAfford   = coins >= avatar.price

                        Box(contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier.size(75.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Lingkaran avatar dengan border
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .border(
                                                if (isSelected) 2.5.dp else 2.dp,
                                                if (isSelected) CokelatTua else Color.Transparent,
                                                CircleShape
                                            )
                                            .clickable(enabled = !avatar.isComingSoon) {
                                                when {
                                                    isUnlocked -> onSelect(avatar.url)
                                                    canAfford  -> showConfirm = avatar
                                                    else       -> showNotEnough = avatar
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (avatar.url.isNotEmpty()) {
                                            AsyncImage(
                                                model = avatar.url,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            // Placeholder coming soon
                                            Box(
                                                modifier = Modifier.fillMaxSize()
                                                    .background(Color(0xFFF0EDE8)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("?", fontSize = 28.sp, color = Color.LightGray)
                                            }
                                        }

                                        // Overlay lock
                                        if (!isUnlocked) {
                                            Box(
                                                modifier = Modifier.fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.45f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (avatar.isComingSoon) {
                                                    Icon(
                                                        Icons.Default.Lock,
                                                        contentDescription = null,
                                                        tint = Color.White.copy(alpha = 0.8f),
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                } else {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Icon(
                                                            Icons.Default.Lock,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text("🪙${avatar.price}", fontSize = 10.sp,
                                                            color = Color.White, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Checkmark aktif di pojok kanan bawah
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.BottomEnd)
                                                .background(CokelatTua, CircleShape)
                                                .border(1.5.dp, Color.White, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(3.dp))
                                Text(
                                    avatar.name,
                                    fontSize = 9.sp,
                                    color = CokelatTeks,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                                if (avatar.isComingSoon) {
                                    Text("Segera Hadir", fontSize = 8.sp, color = Color.Gray)
                                } else if (!isUnlocked) {
                                    Text(
                                        "🪙 ${avatar.price}",
                                        fontSize = 9.sp,
                                        color = if (canAfford) Color(0xFFE65100) else Color.Gray,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Koin tidak cukup
    showNotEnough?.let { avatar ->
        Dialog(onDismissRequest = { showNotEnough = null }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Icon koin dengan latar bulat
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0xFFFFF3E0), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🪙", fontSize = 28.sp)
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        "Koin Tidak Cukup",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CokelatTeks
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        "\"${avatar.name}\" butuh ${avatar.price} koin",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(16.dp))

                    // Info koin — dua baris rapi
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF7F3EF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Koinmu", fontSize = 11.sp, color = Color.Gray)
                                Spacer(Modifier.height(2.dp))
                                Text("🪙 $coins", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Dibutuhkan", fontSize = 11.sp, color = Color.Gray)
                                Spacer(Modifier.height(2.dp))
                                Text("🪙 ${avatar.price}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Kurang", fontSize = 11.sp, color = Color.Gray)
                                Spacer(Modifier.height(2.dp))
                                Text("🪙 ${avatar.price - coins}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = { showNotEnough = null },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CokelatTua),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Oke, Mengerti", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Konfirmasi beli
    showConfirm?.let { avatar ->
        Dialog(onDismissRequest = { showConfirm = null }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Preview avatar
                    AsyncImage(
                        model = avatar.url,
                        contentDescription = null,
                        modifier = Modifier
                            .size(90.dp)
                            .clip(CircleShape)
                            .border(3.dp, CokelatTua, CircleShape),
                        contentScale = ContentScale.Crop
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        avatar.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = CokelatTeks
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        "Buka avatar ini?",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )

                    Spacer(Modifier.height(16.dp))

                    // Info koin
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF7F3EF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Koinmu", fontSize = 11.sp, color = Color.Gray)
                                Spacer(Modifier.height(2.dp))
                                Text("🪙 $coins", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Harga", fontSize = 11.sp, color = Color.Gray)
                                Spacer(Modifier.height(2.dp))
                                Text("🪙 ${avatar.price}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Sisa", fontSize = 11.sp, color = Color.Gray)
                                Spacer(Modifier.height(2.dp))
                                Text("🪙 ${coins - avatar.price}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showConfirm = null },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.LightGray)
                        ) {
                            Text("Batal", color = Color.Gray, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                onUnlock(avatar)
                                showConfirm = null
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CokelatTua),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Beli & Pakai", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ─── Helper composables ───────────────────────────────────────────────────────

@Composable
fun StatItem(emoji: String, value: String, label: String, small: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 18.sp)
        Text(
            value,
            fontSize = if (small) 11.sp else 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CokelatTeks,
            maxLines = 1
        )
        Text(label, fontSize = 11.sp, color = Color.Gray)
    }
}

@Composable
fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { onClick() }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = CokelatTua)
            Spacer(Modifier.width(16.dp))
            Text(text, fontSize = 16.sp, color = CokelatTeks, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
    }
}