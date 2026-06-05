package com.pjbl.suarasa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.pjbl.suarasa.ui.theme.CokelatTeks
import com.pjbl.suarasa.ui.theme.CokelatTua
import com.pjbl.suarasa.ui.theme.KremMuda
import com.pjbl.suarasa.ui.theme.RobotoFamily
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private fun categoryColor(kategori: String): Color = when (kategori) {
    "Legenda" -> Color(0xFF438462)
    "Dongeng" -> Color(0xFF907B0C)
    "Fabel"   -> Color(0xFFBA7900)
    "Saga"    -> Color(0xFF5C4033)
    "Mite"    -> Color(0xFF5F397A)
    else      -> Color(0xFFA5B68D)
}

private fun parseBookmarkStories(snap: com.google.firebase.firestore.QuerySnapshot): List<Cerita> =
    snap.documents.mapNotNull { doc ->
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
    }

private suspend fun fetchBookmarkStoriesSuspend(
    db: com.google.firebase.firestore.FirebaseFirestore,
    userId: String
): List<Cerita> = suspendCancellableCoroutine { cont ->
    db.collection("users").document(userId).get()
        .addOnSuccessListener { userDoc ->
            val ids = (userDoc.get("bookmarks") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            if (ids.isEmpty()) { cont.resume(emptyList()); return@addOnSuccessListener }
            db.collection("stories").whereIn(FieldPath.documentId(), ids.take(30)).get()
                .addOnSuccessListener { snap -> cont.resume(parseBookmarkStories(snap)) }
                .addOnFailureListener { cont.resume(emptyList()) }
        }
        .addOnFailureListener { cont.resume(emptyList()) }
}

private val allKategori = listOf("Semua", "Legenda", "Dongeng", "Fabel", "Saga", "Mite")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(navController: NavController) {
    val db     = Firebase.firestore
    val userId = Firebase.auth.currentUser?.uid
    val scope  = rememberCoroutineScope()

    var savedStories   by remember { mutableStateOf(listOf<Cerita>()) }
    var isLoading      by remember { mutableStateOf(true) }
    var isRefreshing   by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("Semua") }
    val ptrState = rememberPullToRefreshState()

    val displayedStories = remember(savedStories, selectedFilter) {
        if (selectedFilter == "Semua") savedStories
        else savedStories.filter { it.kategori == selectedFilter }
    }

    LaunchedEffect(userId) {
        if (userId != null) {
            db.collection("users").document(userId).addSnapshotListener { userDoc, error ->
                if (error != null || userDoc == null) { isLoading = false; return@addSnapshotListener }
                val ids = (userDoc.get("bookmarks") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (ids.isEmpty()) { savedStories = emptyList(); isLoading = false; return@addSnapshotListener }
                db.collection("stories").whereIn(FieldPath.documentId(), ids.take(30)).get()
                    .addOnSuccessListener { snap -> savedStories = parseBookmarkStories(snap); isLoading = false }
                    .addOnFailureListener { isLoading = false }
            }
        } else { isLoading = false }
    }

    PullToRefreshBox(
        state = ptrState,
        isRefreshing = isRefreshing,
        onRefresh = {
            if (isRefreshing || userId == null) return@PullToRefreshBox
            scope.launch {
                isRefreshing = true
                savedStories = fetchBookmarkStoriesSuspend(db, userId)
                isRefreshing = false
            }
        },
        modifier = Modifier.fillMaxSize().background(KremMuda),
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
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(KremMuda),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {

            // ── JUDUL + BADGE ─────────────────────────────────────────────
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 20.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Koleksi Saya",
                            style = TextStyle(
                                fontFamily = RobotoFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = CokelatTeks
                            )
                        )
                        Text(
                            text = "Cerita yang kamu simpan",
                            style = TextStyle(
                                fontFamily = RobotoFamily,
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                        )
                    }
                    // Badge jumlah — pill putih kecil
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = Color.White,
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoStories,
                                contentDescription = null,
                                tint = CokelatTua,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isLoading) "–" else "${savedStories.size}",
                                style = TextStyle(
                                    fontFamily = RobotoFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CokelatTua
                                )
                            )
                        }
                    }
                }
            }

            // ── FILTER CHIPS ──────────────────────────────────────────────
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allKategori.forEach { kategori ->
                        val isSelected = selectedFilter == kategori
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = if (isSelected) CokelatTua else Color.White,
                            shadowElevation = if (isSelected) 0.dp else 2.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .clickable { selectedFilter = kategori }
                        ) {
                            Text(
                                text = kategori,
                                style = TextStyle(
                                    fontFamily = RobotoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else CokelatTeks
                                ),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // ── SECTION LABEL ─────────────────────────────────────────────
            item {
                Text(
                    text = if (selectedFilter == "Semua") "Semua Koleksi" else "Kategori: $selectedFilter",
                    style = TextStyle(
                        fontFamily = RobotoFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = CokelatTeks
                    ),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // ── CONTENT ───────────────────────────────────────────────────
            when {
                isLoading -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CokelatTua, strokeWidth = 2.dp)
                    }
                }

                displayedStories.isEmpty() -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.AutoStories,
                                contentDescription = null,
                                modifier = Modifier.size(52.dp),
                                tint = Color.LightGray
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (selectedFilter != "Semua")
                                    "Tidak ada cerita kategori $selectedFilter"
                                else "Belum ada koleksi tersimpan",
                                color = Color.Gray,
                                fontSize = 14.sp,
                                fontFamily = RobotoFamily
                            )
                        }
                    }
                }

                else -> items(displayedStories, key = { it.id }) { cerita ->
                    CollectionCard(
                        cerita = cerita,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        showKategori = selectedFilter == "Semua"
                    ) {
                        navController.currentBackStackEntry?.savedStateHandle?.set("returnTab", 1)
                        navController.navigate("detail/${cerita.id}")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

// ── CARD (tidak berubah) ──────────────────────────────────────────────────────

@Composable
fun CollectionCard(cerita: Cerita, modifier: Modifier = Modifier, showKategori: Boolean = true, onClick: () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().height(160.dp).clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(5.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SubcomposeAsyncImage(
                model = cerita.gambarUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {
                    ShimmerBox(modifier = Modifier.fillMaxSize())
                },
                error = {
                    androidx.compose.foundation.Image(
                        painter = painterResource(R.drawable.logo_suarasa),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                        )
                    )
            )
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                if (showKategori) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = categoryColor(cerita.kategori),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(
                            cerita.kategori,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    cerita.judul,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFB300),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        "  ${(cerita.rating as? Number)?.toDouble() ?: 0.0}  •  ${cerita.asal}",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}