package com.pjbl.suarasa

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume


private suspend fun fetchDetailSuspend(
    db: com.google.firebase.firestore.FirebaseFirestore,
    storyId: String
): Cerita? = suspendCancellableCoroutine { cont ->
    db.collection("stories").document(storyId).get()
        .addOnSuccessListener { doc ->
            if (!doc.exists()) { cont.resume(null); return@addOnSuccessListener }
            try {
                val isiRaw = doc.get("isiCerita") as? List<*> ?: listOf<Any>()
                val isiCerita = isiRaw.mapNotNull { item ->
                    val map = item as? Map<*, *> ?: return@mapNotNull null
                    ContentItem(type = map["type"] as? String ?: "", content = map["content"] as? String ?: "")
                }
                cont.resume(Cerita(
                    id = doc.id, judul = doc.getString("judul") ?: "", asal = doc.getString("asal") ?: "",
                    kategori = doc.getString("kategori") ?: "", gambarUrl = doc.getString("gambarUrl") ?: "",
                    singkatCerita = doc.getString("singkatCerita") ?: "", audioUrl = doc.getString("audioUrl") ?: "",
                    rating = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                    pembaca = doc.getLong("pembaca")?.toInt() ?: 0,
                    totalRating = (doc.get("totalRating") as? Number)?.toDouble() ?: 0.0,
                    jumlahPenilai = doc.getLong("jumlahPenilai")?.toInt() ?: 0,
                    isiCerita = isiCerita
                ))
            } catch (e: Exception) { cont.resume(null) }
        }
        .addOnFailureListener { cont.resume(null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    storyId: String,
    navController: NavController
) {
    val db = Firebase.firestore
    val auth = Firebase.auth
    val context = LocalContext.current

    var cerita by remember { mutableStateOf<Cerita?>(null) }
    var isBookmarked by remember { mutableStateOf(false) }
    var showRatingPopup by remember { mutableStateOf(false) }
    var showAlreadyRatedPopup by remember { mutableStateOf(false) }
    var hasRated by remember { mutableStateOf(false) }
    var userRating by remember { mutableStateOf(0) }
    var isCheckingRating by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    val ptrState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()

    // Load cerita & bookmark
    LaunchedEffect(storyId) {
        if (storyId.isEmpty()) return@LaunchedEffect
        isLoading = true
        db.collection("stories").document(storyId).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    try {
                        val isiRaw = doc.get("isiCerita") as? List<*> ?: listOf<Any>()
                        val isiCerita = isiRaw.mapNotNull { item ->
                            val map = item as? Map<*, *> ?: return@mapNotNull null
                            ContentItem(
                                type = map["type"] as? String ?: "",
                                content = map["content"] as? String ?: ""
                            )
                        }
                        cerita = Cerita(
                            id = doc.id,
                            judul = doc.getString("judul") ?: "",
                            asal = doc.getString("asal") ?: "",
                            kategori = doc.getString("kategori") ?: "",
                            gambarUrl = doc.getString("gambarUrl") ?: "",
                            singkatCerita = doc.getString("singkatCerita") ?: "",
                            audioUrl = doc.getString("audioUrl") ?: "",
                            rating = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                            pembaca = (doc.getLong("pembaca"))?.toInt() ?: 0,
                            totalRating = (doc.get("totalRating") as? Number)?.toDouble() ?: 0.0,
                            jumlahPenilai = (doc.getLong("jumlahPenilai"))?.toInt() ?: 0,
                            isiCerita = isiCerita
                        )
                    } catch (e: Exception) { }
                }
                isLoading = false
            }
            .addOnFailureListener { isLoading = false }

        val currentUser = auth.currentUser
        if (currentUser != null) {
            db.collection("users").document(currentUser.uid).get().addOnSuccessListener { doc ->
                val bookmarks = doc.get("bookmarks") as? List<String> ?: listOf()
                isBookmarked = bookmarks.contains(storyId)
            }
        }
    }

    // Listener rating — real-time, jalan ulang saat uid berubah (logout/login)
    val currentUid = auth.currentUser?.uid
    DisposableEffect(storyId, currentUid) {
        if (currentUid == null) {
            hasRated = false
            isCheckingRating = false
            return@DisposableEffect onDispose {}
        }
        val listener = db.collection("stories").document(storyId)
            .collection("rating").document(currentUid)
            .addSnapshotListener { ratingDoc, _ ->
                hasRated = ratingDoc?.exists() == true
                val raw = ratingDoc?.get("rating")
                userRating = when (raw) {
                    is Long   -> raw.toInt()
                    is Int    -> raw
                    is Double -> raw.toInt()
                    else      -> 0
                }
                isCheckingRating = false
            }
        onDispose { listener.remove() }
    }

    val onBack = rememberSingleBackPress(navController)

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFFE5A353))
        }
    } else if (cerita == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Cerita tidak ditemukan", color = Color.Gray)
        }
    } else {
        cerita?.let { data ->
            PullToRefreshBox(
                state = ptrState,
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (isRefreshing) return@PullToRefreshBox
                    scope.launch {
                        isRefreshing = true
                        fetchDetailSuspend(db, storyId)?.let { cerita = it }
                        val uid = auth.currentUser?.uid
                        if (uid != null) {
                            suspendCancellableCoroutine { cont ->
                                db.collection("users").document(uid).get()
                                    .addOnSuccessListener { doc ->
                                        isBookmarked = (doc.get("bookmarks") as? List<*>)?.contains(storyId) == true
                                        cont.resume(Unit)
                                    }
                                    .addOnFailureListener { cont.resume(Unit) }
                            }
                        }
                        isRefreshing = false
                    }
                },
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = ptrState,
                        isRefreshing = isRefreshing,
                        color = Color(0xFFE5A353),
                        containerColor = Color.White,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            ) {
                Scaffold(
                    topBar = {
                        DetailTopBar(
                            isBookmarked = isBookmarked,
                            hasRated = hasRated,
                            isCheckingRating = isCheckingRating,
                            ratingValue = userRating.toDouble(),
                            userRating = userRating,
                            onBack = { onBack() },
                            onRateClick = {
                                when {
                                    auth.currentUser == null -> Toast.makeText(context, "Silakan login untuk memberi penilaian", Toast.LENGTH_SHORT).show()
                                    hasRated -> showAlreadyRatedPopup = true
                                    else -> showRatingPopup = true
                                }
                            },
                            onBookmarkClick = {
                                val user = auth.currentUser
                                if (user != null) {
                                    isBookmarked = !isBookmarked
                                    updateBookmarkInFirestore(user.uid, storyId, isBookmarked)
                                } else {
                                    Toast.makeText(context, "Silakan login untuk menyimpan koleksi", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    },
                    containerColor = Color(0xFFFDF7F0)
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(20.dp))

                        // FOTO UTAMA DENGAN SHADOW
                        SubcomposeAsyncImage(
                            model = data.gambarUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .size(260.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .shadow(8.dp, RoundedCornerShape(24.dp)),
                            contentScale = ContentScale.Crop,
                            loading = {
                                ShimmerBox(
                                    modifier = Modifier
                                        .size(260.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                )
                            }
                        )

                        // CARD INFO
                        Surface(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = data.judul,
                                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4E342E))
                                )
                                Spacer(modifier= Modifier.height(1.dp))
                                Text(text = "${data.asal}", color = Color.Gray, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(color = Color(0xFFF3F3F3), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = data.kategori,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFE5A353)
                                    )
                                }
                            }
                        }

                        // SEKSI CERITA
                        Column(modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoStories, contentDescription = null, tint = Color(0xFFE5A353), modifier = Modifier.size(24.dp))
                                Text("  Sekilas Cerita", fontWeight = FontWeight.Bold, color = Color(0xFF4E342E), fontSize = 18.sp)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = data.singkatCerita,
                                textAlign = TextAlign.Justify,
                                color = Color(0xFF5D4037),
                                lineHeight = 22.sp,
                                fontSize = 15.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(40.dp))

                        // TOMBOL BACA
                        Button(
                            onClick = {
                                // Pastikan rute "reading/{storyId}" sudah terdaftar di MainActivity!
                                navController.navigate("reading/${storyId}")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp)
                                .height(56.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5A353)),
                            shape = RoundedCornerShape(16.dp),
                            elevation = ButtonDefaults.buttonElevation(8.dp)
                        ) {
                            Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mulai Membaca", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }
        } // PullToRefreshBox
    }

    if (showRatingPopup) {
        RatingDialog(
            onDismiss = { showRatingPopup = false },
            onSubmit = { nilai ->
                saveRating(storyId, nilai)
                hasRated = true
                showRatingPopup = false
            }
        )
    }

    if (showAlreadyRatedPopup) {
        AlertDialog(
            onDismissRequest = { showAlreadyRatedPopup = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = Color.White,
            icon = {
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    "Sudah Memberi Penilaian",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4E342E),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    "Kamu sudah pernah memberi penilaian untuk cerita ini",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { showAlreadyRatedPopup = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5A353)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mengerti", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        )
    }
}

@Composable
fun DetailTopBar(
    isBookmarked: Boolean,
    hasRated: Boolean = false,
    isCheckingRating: Boolean = false,
    ratingValue: Double = 0.0,
    userRating: Int = 0,
    onBack: () -> Unit,
    onRateClick: () -> Unit,
    onBookmarkClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Kembali", tint = Color(0xFF4E342E))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            // Tombol rating — berubah setelah user sudah memberi rating
            Button(
                onClick = { if (!isCheckingRating) onRateClick() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasRated) Color(0xFFFFF8E1) else Color.White,
                    disabledContainerColor = Color(0xFFF5F5F5)
                ),
                border = BorderStroke(1.5.dp, when {
                    isCheckingRating -> Color(0xFFBDBDBD)
                    hasRated -> Color(0xFFFFB300)
                    else -> Color(0xFFE5A353)
                }),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                enabled = !isCheckingRating
            ) {
                if (isCheckingRating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = Color.Gray
                    )
                } else {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = if (hasRated) Color(0xFFFFB300) else Color(0xFFE5A353),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasRated) "$userRating" else "Beri Penilaian",
                        color = if (hasRated) Color(0xFFE65100) else Color(0xFF4E342E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Ikon Koleksi/Bookmark yang lebih menonjol
            IconButton(
                onClick = onBookmarkClick,
                modifier = Modifier
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFEEEEEE), RoundedCornerShape(12.dp))
                    .size(40.dp)
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = null,
                    tint = if (isBookmarked) Color(0xFFE5A353) else Color(0xFF4E342E),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}


@Composable
fun RatingDialog(onDismiss: () -> Unit, onSubmit: (Int) -> Unit) {
    var rating by remember { mutableStateOf(0) }
    var submitted by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!submitted) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        containerColor = Color.White,
        // Kosongkan title & button slot — semua diatur manual di dalam text
        title = {},
        confirmButton = {},
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            ) {
                if (submitted) {
                    // ── State: Setelah Submit ──────────────────────────────
                    Spacer(modifier = Modifier.height(8.dp))
                    Icon(
                        Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFFFB300),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Terima Kasih!",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color(0xFF4E342E),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Penilaianmu telah dikirim",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        (1..5).forEach { index ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (index <= rating) Color(0xFFFFB300) else Color(0xFFE0E0E0),
                                modifier = Modifier.size(36.dp).padding(2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Text("Tutup", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    }
                } else {
                    // ── State: Pilih Rating ────────────────────────────────
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Beri Penilaian",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color(0xFF4E342E),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Seberapa suka kamu dengan cerita ini?",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        (1..5).forEach { index ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (index <= rating) Color(0xFFFFB300) else Color(0xFFE0E0E0),
                                modifier = Modifier
                                    .size(46.dp)
                                    .padding(3.dp)
                                    .clickable { rating = index }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    // Dua tombol sejajar, lebar sama
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, Color(0xFFBDBDBD))
                        ) {
                            Text("Batal", color = Color(0xFF757575), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        }
                        Button(
                            onClick = { if (rating > 0) { onSubmit(rating); submitted = true } },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            enabled = rating > 0,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE5A353),
                                disabledContainerColor = Color(0xFFE5A353).copy(alpha = 0.4f)
                            )
                        ) {
                            Text("Kirim", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    )
}

fun updateBookmarkInFirestore(userId: String, storyId: String, isAdding: Boolean) {
    val db = Firebase.firestore
    val ref = db.collection("users").document(userId)
    if (isAdding) {
        ref.update("bookmarks", FieldValue.arrayUnion(storyId))
    } else {
        ref.update("bookmarks", FieldValue.arrayRemove(storyId))
    }
}

fun saveRating(storyId: String, ratingValue: Int) {
    val db = Firebase.firestore
    val userId = Firebase.auth.currentUser?.uid ?: return

    val storyRef = db.collection("stories").document(storyId)
    val ratingRef = storyRef.collection("rating").document(userId)

    db.runTransaction { transaction ->
        // SEMUA get() harus selesai dulu sebelum ada write apapun
        val ratingDoc = transaction.get(ratingRef)
        val storyDoc  = transaction.get(storyRef)

        val currentTotal = (storyDoc.get("totalRating") as? Number)?.toDouble() ?: 0.0

        if (!ratingDoc.exists()) {
            transaction.set(ratingRef, mapOf("rating" to ratingValue, "userId" to userId))
            transaction.update(storyRef, "jumlahPenilai", FieldValue.increment(1))
            transaction.update(storyRef, "totalRating", currentTotal + ratingValue.toDouble())
        } else {
            val oldRating = (ratingDoc.get("rating") as? Number)?.toDouble() ?: 0.0
            transaction.update(ratingRef, "rating", ratingValue)
            transaction.update(storyRef, "totalRating", currentTotal - oldRating + ratingValue.toDouble())
        }
    }.addOnSuccessListener {
        recalculateAverageRating(storyId)
        android.util.Log.d("SaveRating", "Berhasil!")
    }.addOnFailureListener { e ->
        android.util.Log.e("SaveRating", "Gagal: ${e.message}", e)
    }
}

fun recalculateAverageRating(storyId: String) {
    val db = Firebase.firestore
    val storyRef = db.collection("stories").document(storyId)
    storyRef.get().addOnSuccessListener { doc ->
        val total = (doc.get("totalRating") as? Number)?.toDouble() ?: 0.0
        val count = (doc.getLong("jumlahPenilai"))?.toInt() ?: 0
        if (count > 0) {
            val avg = Math.round((total / count) * 10.0) / 10.0
            storyRef.update("rating", avg)
        }
    }
}