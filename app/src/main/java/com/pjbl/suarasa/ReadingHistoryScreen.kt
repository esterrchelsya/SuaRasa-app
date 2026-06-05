package com.pjbl.suarasa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.pjbl.suarasa.ui.theme.CokelatTeks
import com.pjbl.suarasa.ui.theme.CokelatTua
import com.pjbl.suarasa.ui.theme.KremMuda

@Composable
fun ReadingHistoryScreen(navController: NavController) {
    val db  = FirebaseFirestore.getInstance()
    val uid = FirebaseAuth.getInstance().currentUser?.uid

    var readStoryIds  by remember { mutableStateOf<List<String>>(emptyList()) }
    var stories       by remember { mutableStateOf<List<Cerita>>(emptyList()) }
    var isLoading     by remember { mutableStateOf(true) }
    var readProgress  by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val onBack = rememberSingleBackPress(navController)

    // Ambil readList dari users doc
    LaunchedEffect(uid) {
        if (uid == null) { isLoading = false; return@LaunchedEffect }
        db.collection("users").document(uid).addSnapshotListener { doc, _ ->
            @Suppress("UNCHECKED_CAST")
            readStoryIds = (doc?.get("readList") as? List<String>) ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val raw = doc?.get("readProgress") as? Map<String, *> ?: emptyMap<String, Any>()
            readProgress = raw.mapValues { (_, v) -> (v as? Long)?.toInt() ?: (v as? Int) ?: 0 }
        }
    }

    // Ambil detail cerita berdasarkan readList
    LaunchedEffect(readStoryIds) {
        if (readStoryIds.isEmpty()) { stories = emptyList(); isLoading = false; return@LaunchedEffect }
        val fetched = mutableListOf<Cerita>()
        var pending = readStoryIds.size
        readStoryIds.forEach { id ->
            db.collection("stories").document(id).get().addOnSuccessListener { doc ->
                if (doc.exists()) {
                    fetched.add(Cerita(
                        id          = doc.id,
                        judul       = doc.getString("judul") ?: "",
                        asal        = doc.getString("asal") ?: "",
                        gambarUrl   = doc.getString("gambarUrl") ?: "",
                        singkatCerita = doc.getString("singkatCerita") ?: "",
                        kategori    = doc.getString("kategori") ?: "",
                        audioUrl    = doc.getString("audioUrl") ?: "",
                        rating      = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                        pembaca     = doc.getLong("pembaca")?.toInt() ?: 0,
                        totalRating = (doc.get("totalRating") as? Number)?.toDouble() ?: 0.0,
                        jumlahPenilai = doc.getLong("jumlahPenilai")?.toInt() ?: 0
                    ))
                }
                pending--
                if (pending == 0) {
                    // Urutkan sesuai urutan readList (terbaru di atas = reversed)
                    stories = readStoryIds.reversed()
                        .mapNotNull { sid -> fetched.find { it.id == sid } }
                    isLoading = false
                }
            }.addOnFailureListener { pending--; if (pending == 0) isLoading = false }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(KremMuda)) {
        // Top Bar
        Surface(color = KremMuda, modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Box(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                IconButton(
                    onClick = { onBack() },
                    modifier = Modifier.align(Alignment.CenterStart).offset(x = (-4).dp)
                ) {
                    Icon(
                        Icons.Default.ArrowBackIosNew,
                        contentDescription = "Kembali",
                        tint = CokelatTeks,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    "Riwayat Bacaan",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CokelatTeks,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CokelatTua)
            }
            stories.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.MenuBook, null, modifier = Modifier.size(64.dp), tint = Color.LightGray)
                    Spacer(Modifier.height(12.dp))
                    Text("Belum ada cerita yang dibaca", color = Color.Gray, textAlign = TextAlign.Center)
                }
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(stories) { cerita ->
                    HistoryCard(
                        cerita = cerita,
                        progress = readProgress[cerita.id] ?: 100,
                        onClick = { navController.navigate("detail/${cerita.id}") }
                    )
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
fun HistoryCard(cerita: Cerita, progress: Int, onClick: () -> Unit) {
    val fraction = (progress / 100f).coerceIn(0f, 1f)
    val isDone = progress >= 100
    val progressColor = if (isDone) CokelatTua else Color(0xFFE5A353)
    val label = if (isDone) "100% Selesai" else "$progress% Dibaca"

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubcomposeAsyncImage(
                model = cerita.gambarUrl,
                contentDescription = null,
                modifier = Modifier.size(80.dp).clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop,
                loading = {
                    ShimmerBox(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(cerita.judul, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CokelatTeks, maxLines = 2, lineHeight = 21.sp)
                Spacer(Modifier.height(3.dp))
                Text(cerita.asal, fontSize = 12.sp, color = Color.Gray)
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = progressColor,
                    trackColor = progressColor.copy(alpha = 0.2f)
                )
                Spacer(Modifier.height(5.dp))
                Text(label, fontSize = 12.sp, color = progressColor, fontWeight = FontWeight.Medium)
            }
        }
    }
}