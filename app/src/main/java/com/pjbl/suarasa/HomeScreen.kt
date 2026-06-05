package com.pjbl.suarasa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pjbl.suarasa.ui.theme.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private fun parseStories(value: com.google.firebase.firestore.QuerySnapshot): List<Cerita> =
    value.documents.mapNotNull { doc ->
        try {
            val isiRaw = doc.get("isiCerita") as? List<*> ?: listOf<Any>()
            val isiCerita = isiRaw.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                ContentItem(type = map["type"] as? String ?: "", content = map["content"] as? String ?: "")
            }
            Cerita(
                id = doc.id, judul = doc.getString("judul") ?: "", asal = doc.getString("asal") ?: "",
                kategori = doc.getString("kategori") ?: "", gambarUrl = doc.getString("gambarUrl") ?: "",
                singkatCerita = doc.getString("singkatCerita") ?: "", audioUrl = doc.getString("audioUrl") ?: "",
                rating = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                pembaca = doc.getLong("pembaca")?.toInt() ?: 0,
                totalRating = (doc.get("totalRating") as? Number)?.toDouble() ?: 0.0,
                jumlahPenilai = doc.getLong("jumlahPenilai")?.toInt() ?: 0,
                isiCerita = isiCerita
            )
        } catch (e: Exception) { null }
    }.sortedWith(compareByDescending<Cerita> { (it.rating as? Number)?.toDouble() ?: 0.0 }.thenByDescending { it.pembaca })

private suspend fun fetchAllStoriesSuspend(
    db: com.google.firebase.firestore.FirebaseFirestore
): List<Cerita> = suspendCancellableCoroutine { cont ->
    db.collection("stories").get()
        .addOnSuccessListener { snap -> cont.resume(parseStories(snap)) }
        .addOnFailureListener { cont.resume(emptyList()) }
}

// ─── Offline Placeholder ──────────────────────────────────────────────────────

@Composable
fun OfflinePlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.SignalWifiOff,
            contentDescription = null,
            tint = Color(0xFFBDBDBD),
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Tidak Ada Koneksi Internet",
            style = TextStyle(
                fontFamily = RobotoFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CokelatTeks
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Periksa koneksi internetmu, lalu tarik layar ke bawah untuk memuat ulang cerita.",
            style = TextStyle(
                fontFamily = RobotoFamily,
                fontSize = 13.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        )
    }
}

// ─── Home Page ────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePage(
    navController: NavController,
    userName: String? = null,
    profileImageUrl: String? = null,
    isConnected: Boolean = true,
    onCategoryClick: (String) -> Unit,
    onBacaClick: (Cerita) -> Unit,
    onProfileClick: () -> Unit
) {
    var searchQuery  by remember { mutableStateOf("") }
    val isSearching  = searchQuery.isNotEmpty()

    var showSortMenu by remember { mutableStateOf(false) }
    var sortOption   by remember { mutableStateOf("Rating") }

    val db    = Firebase.firestore
    val scope = rememberCoroutineScope()

    var daftarCerita by remember { mutableStateOf(listOf<Cerita>()) }
    var isRefreshing by remember { mutableStateOf(false) }
    val ptrState = rememberPullToRefreshState()

    LaunchedEffect(Unit) {
        db.collection("stories").addSnapshotListener { value, error ->
            if (error != null || value == null) return@addSnapshotListener
            daftarCerita = parseStories(value)
        }
    }

    val hasilFilter = if (isSearching) {
        val filtered = daftarCerita.filter {
            it.judul.contains(searchQuery, ignoreCase = true) ||
                    it.asal.contains(searchQuery, ignoreCase = true)
        }
        when (sortOption) {
            "Pembaca" -> filtered.sortedByDescending { it.pembaca }
            "A-Z"     -> filtered.sortedBy { it.judul.lowercase() }
            else      -> filtered.sortedByDescending { (it.rating as? Number)?.toDouble() ?: 0.0 }
        }
    } else
        daftarCerita.take(3)

    PullToRefreshBox(
        state = ptrState,
        isRefreshing = isRefreshing,
        onRefresh = {
            if (isRefreshing) return@PullToRefreshBox
            scope.launch {
                isRefreshing = true
                daftarCerita = fetchAllStoriesSuspend(db)
                isRefreshing = false
            }
        },
        modifier = Modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = ptrState,
                isRefreshing = isRefreshing,
                color = CokelatTua,
                containerColor = Color.White,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KremMuda)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // ── Header: Salam + Avatar ────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    val greeting = if (!userName.isNullOrBlank()) {
                        val firstName = userName.trim().split(" ").firstOrNull() ?: ""
                        "Halo, $firstName!"
                    } else "Selamat Datang!"
                    Text(
                        text = greeting,
                        style = TextStyle(fontFamily = RobotoFamily, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                    )
                }
                if (!userName.isNullOrBlank()) {
                    AsyncImage(
                        model = if (!profileImageUrl.isNullOrEmpty()) profileImageUrl else DEFAULT_AVATAR_URL,
                        contentDescription = "Profile",
                        modifier = Modifier
                            .size(45.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.LightGray, CircleShape)
                            .clickable { onProfileClick() },
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── Search Bar ───────────────────────────────────────────────────
            Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), shape = RoundedCornerShape(50.dp), shadowElevation = 4.dp, color = Color.White) {
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Telusuri cerita rakyat...", color = Color.Gray, fontSize = 14.sp) },
                    textStyle = TextStyle(color = CokelatTeks, fontSize = 16.sp, fontFamily = RobotoFamily),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = CokelatTeks, unfocusedTextColor = CokelatTeks
                    ),
                    trailingIcon = {
                        if (isSearching) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, "Hapus", tint = CokelatTua)
                            }
                        } else {
                            Box(
                                modifier = Modifier.padding(end = 8.dp).size(36.dp).background(CokelatTua, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Search, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                )
            }

            // ── Kategori (hanya saat tidak searching) ────────────────────────
            if (!isSearching) {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "Kategori",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = TextStyle(fontFamily = RobotoFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                )
                Spacer(modifier = Modifier.height(16.dp))
                val categoryScrollState = rememberScrollState()
                // Hanya padding start=24.dp (sama dengan konten lain), sisi kanan sengaja
                // dibiarkan bebas sehingga item terakhir "mengintip" → hint swipe tanpa gradient
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .padding(start = 24.dp)
                        .horizontalScroll(categoryScrollState),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CategoryItem("Legenda", R.drawable.legenda) { onCategoryClick("Legenda") }
                    CategoryItem("Dongeng", R.drawable.dongeng) { onCategoryClick("Dongeng") }
                    CategoryItem("Fabel",   R.drawable.fabel)   { onCategoryClick("Fabel") }
                    CategoryItem("Saga",    R.drawable.saga)    { onCategoryClick("Saga") }
                    CategoryItem("Mite",    R.drawable.mite)    { onCategoryClick("Mite") }
                    // Spacer kanan = padding kanan saat scroll habis
                    Spacer(modifier = Modifier.width(24.dp))
                }
            }

            Spacer(modifier = Modifier.height(if (isSearching) 16.dp else 28.dp))

            // ── Header list + Sort chip ───────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSearching) "Hasil Pencarian" else "Cerita Terpopuler",
                    style = TextStyle(fontFamily = RobotoFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                )
                if (isSearching) {
                    Box {
                        Surface(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(20.dp),
                            color = CokelatTua.copy(alpha = 0.08f),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Sort, null, tint = CokelatTua, modifier = Modifier.size(14.dp))
                                Text(
                                    text = when (sortOption) {
                                        "Pembaca" -> "Pembaca"
                                        "A-Z"     -> "A–Z"
                                        else      -> "Rating"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CokelatTua
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            data class SortItem(val key: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
                            listOf(
                                SortItem("Rating",  "Rating Tertinggi",  Icons.Default.Star),
                                SortItem("Pembaca", "Pembaca Terbanyak", Icons.Default.People),
                                SortItem("A-Z",     "Judul A–Z",         Icons.Default.SortByAlpha)
                            ).forEach { item ->
                                val isActive = sortOption == item.key
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = if (isActive) CokelatTua else CokelatTeks.copy(alpha = 0.5f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = item.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isActive) CokelatTua else CokelatTeks
                                        )
                                    },
                                    trailingIcon = {
                                        if (isActive) Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = CokelatTua,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = {
                                        sortOption = item.key
                                        showSortMenu = false
                                    },
                                    modifier = Modifier.background(
                                        if (isActive) CokelatTua.copy(alpha = 0.06f) else Color.Transparent
                                    )
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // ── Konten: offline placeholder / loading / daftar cerita ─────────
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                when {
                    // Tidak ada koneksi DAN belum ada data cache
                    !isConnected && daftarCerita.isEmpty() -> {
                        OfflinePlaceholder()
                    }
                    hasilFilter.isEmpty() -> {
                        Text(
                            if (isSearching) "Cerita tidak ditemukan..." else "Memuat cerita...",
                            modifier = Modifier.padding(16.dp),
                            color = Color.Gray
                        )
                    }
                    else -> {
                        hasilFilter.forEach { cerita ->
                            key(cerita.id) {
                                PopularCard(cerita = cerita, onBacaClick = onBacaClick)
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─── Popular Card ─────────────────────────────────────────────────────────────

@Composable
fun PopularCard(cerita: Cerita, onBacaClick: (Cerita) -> Unit, buttonColor: Color = Color(0xFFA5B68D)) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            val ctx = LocalContext.current
            var retryCount by remember(cerita.id) { mutableStateOf(0) }
            val imageModel = remember(cerita.id, cerita.gambarUrl, retryCount) {
                ImageRequest.Builder(ctx)
                    .data(cerita.gambarUrl.ifEmpty { R.drawable.logo_suarasa })
                    .crossfade(true)
                    .memoryCacheKey("${cerita.id}_${cerita.gambarUrl}_$retryCount")
                    .diskCacheKey("${cerita.id}_${cerita.gambarUrl}")
                    .build()
            }
            coil.compose.SubcomposeAsyncImage(
                model = imageModel,
                contentDescription = null,
                modifier = Modifier.size(95.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop,
                loading = {
                    ShimmerBox(modifier = Modifier.size(95.dp).clip(RoundedCornerShape(12.dp)))
                },
                error = {
                    if (retryCount < 2) {
                        LaunchedEffect(retryCount) {
                            kotlinx.coroutines.delay(600L * (retryCount + 1))
                            retryCount++
                        }
                        ShimmerBox(modifier = Modifier.size(95.dp).clip(RoundedCornerShape(12.dp)))
                    } else {
                        Image(
                            painter = painterResource(R.drawable.logo_suarasa),
                            contentDescription = null,
                            modifier = Modifier.size(95.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cerita.judul,
                    style = TextStyle(fontFamily = RobotoFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CokelatTeks),
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = cerita.asal, style = TextStyle(fontFamily = RobotoFamily, color = Color.Gray, fontSize = 12.sp))
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = Color(0xFFFFB300), modifier = Modifier.size(13.dp))
                    Text(text = " ${(cerita.rating as? Number)?.toDouble() ?: 0.0}", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CokelatTeks))
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(Icons.Default.RemoveRedEye, null, tint = Color.Gray, modifier = Modifier.size(13.dp))
                    Text(text = " ${cerita.pembaca}", style = TextStyle(fontSize = 11.sp, color = Color.Gray))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onBacaClick(cerita) },
                    modifier = Modifier.height(30.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text("Baca Sekarang", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// Category Item

@Composable
fun CategoryItem(label: String, iconId: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Surface(modifier = Modifier.size(65.dp), shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp) {
            Box(contentAlignment = Alignment.Center) {
                Image(painter = painterResource(id = iconId), contentDescription = label, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = label, style = TextStyle(fontFamily = RobotoFamily, fontSize = 12.sp, color = CokelatTeks))
    }
}