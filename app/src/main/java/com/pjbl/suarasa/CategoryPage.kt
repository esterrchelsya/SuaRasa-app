package com.pjbl.suarasa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.pjbl.suarasa.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPage(
    categoryName: String,
    navController: NavController,
    onBacaClick: (Cerita) -> Unit
) {
    val db = Firebase.firestore
    var daftarCerita by remember { mutableStateOf(listOf<Cerita>()) }
    var isLoading by remember { mutableStateOf(true) }
    val onBack = rememberSingleBackPress(navController)

    var showSortMenu by remember { mutableStateOf(false) }
    var sortOption   by remember { mutableStateOf("Rating") }

    val sortedCerita = remember(daftarCerita, sortOption) {
        when (sortOption) {
            "Pembaca" -> daftarCerita.sortedByDescending { it.pembaca }
            "A-Z"     -> daftarCerita.sortedBy { it.judul.lowercase() }
            else      -> daftarCerita.sortedByDescending { (it.rating as? Number)?.toDouble() ?: 0.0 }
        }
    }

    // WARNA TEMA
    val categoryColor = when (categoryName) {
        "Legenda" -> Color(0xFF438462)
        "Dongeng" -> Color(0xFF907B0C)
        "Fabel"   -> Color(0xFFBA7900)
        "Saga"    -> Color(0xFF5C4033)
        "Mite"    -> Color(0xFF5F397A)
        else      -> Color(0xFFA5B68D)
    }

    // PENGERTIAN
    val categoryDesc = when (categoryName) {
        "Legenda" -> "Legenda merupakan cerita rakyat yang dipercaya mengisahkan asal-usul suatu tempat, benda, atau peristiwa di masa lampau. Terkadang, legenda diyakini oleh masyarakat sebagai bagian dari sejarah mereka."
        "Dongeng" -> "Dongeng merupakan cerita yang tidak memiliki keterikatan dengan waktu atau tempat tertentu. Kisahnya bersifat khayalan dan penuh dengan unsur-unsur fantasi atau keajaiban."
        "Fabel"   -> "Fabel merupakan cerita rakyat yang menggunakan tokoh-tokoh binatang yang dapat berbicara dan bertindak layaknya manusia."
        "Saga"    -> "Saga merupakan cerita yang memadukan unsur sejarah dengan unsur-unsur fantastis. Kisah ini berfokus pada tokoh pahlawan atau figur bersejarah yang diceritakan memiliki kekuatan luar biasa."
        "Mite"    -> "Mite adalah cerita rakyat yang berhubungan erat dengan kepercayaan, roh, dewa, atau fenomena supernatural."
        else      -> "Kumpulan cerita rakyat Nusantara pilihan dalam kategori $categoryName."
    }

    val categoryIcon = when (categoryName) {
        "Legenda" -> R.drawable.legenda
        "Dongeng" -> R.drawable.dongeng
        "Fabel"   -> R.drawable.fabel
        "Saga"    -> R.drawable.saga
        "Mite"    -> R.drawable.mite
        else      -> R.drawable.logo_suarasa
    }

    LaunchedEffect(categoryName) {
        db.collection("stories")
            .whereEqualTo("kategori", categoryName)
            .addSnapshotListener { value, error ->
                if (value != null) {
                    daftarCerita = value.documents.mapNotNull { doc ->
                        try {
                            val isiRaw = doc.get("isiCerita") as? List<*> ?: listOf<Any>()
                            val isiCerita = isiRaw.mapNotNull { item ->
                                val map = item as? Map<*, *> ?: return@mapNotNull null
                                ContentItem(
                                    type = map["type"] as? String ?: "",
                                    content = map["content"] as? String ?: ""
                                )
                            }
                            Cerita(
                                id            = doc.id,
                                judul         = doc.getString("judul") ?: "",
                                asal          = doc.getString("asal") ?: "",
                                kategori      = doc.getString("kategori") ?: "",
                                gambarUrl     = doc.getString("gambarUrl") ?: "",
                                singkatCerita = doc.getString("singkatCerita") ?: "",
                                audioUrl      = doc.getString("audioUrl") ?: "",
                                rating        = (doc.get("rating") as? Number)?.toDouble() ?: 0.0,
                                pembaca       = doc.getLong("pembaca")?.toInt() ?: 0,
                                totalRating   = (doc.get("totalRating") as? Number)?.toDouble() ?: 0.0,
                                jumlahPenilai = doc.getLong("jumlahPenilai")?.toInt() ?: 0,
                                isiCerita     = isiCerita
                            )
                        } catch (e: Exception) { null }
                    }
                }
                isLoading = false
            }
    }

    Scaffold(
        containerColor = KremMuda,
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                TopAppBar(
                    title = { Text(categoryName, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = RobotoFamily, color = CokelatTeks) },
                    navigationIcon = {
                        IconButton(onClick = { onBack() }) {
                            Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Back", modifier = Modifier.size(20.dp), tint = Color(0xFF4E342E))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // Banner Pengertian (Ikut Scroll)
            Surface(color = categoryColor, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(modifier = Modifier.size(70.dp), shape = RoundedCornerShape(16.dp), color = Color.White) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(painter = painterResource(id = categoryIcon), contentDescription = null, modifier = Modifier.size(40.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = categoryDesc,
                        style = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = RobotoFamily, lineHeight = 18.sp, textAlign = TextAlign.Justify),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // HEADER: jumlah cerita + chip sortir
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isLoading) "Memuat..." else "${daftarCerita.size} Cerita",
                        style = TextStyle(
                            fontFamily = RobotoFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = CokelatTeks
                        )
                    )
                    Text(
                        text = "dalam kategori $categoryName",
                        style = TextStyle(
                            fontFamily = RobotoFamily,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    )
                }

                if (!isLoading && daftarCerita.isNotEmpty()) {
                    Box {
                        Surface(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(20.dp),
                            color = categoryColor.copy(alpha = 0.10f),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sort,
                                    contentDescription = null,
                                    tint = categoryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when (sortOption) {
                                        "Pembaca" -> "Pembaca"
                                        "A-Z"     -> "A–Z"
                                        else      -> "Rating"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = categoryColor
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            data class SortItem(
                                val key: String,
                                val label: String,
                                val icon: androidx.compose.ui.graphics.vector.ImageVector
                            )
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
                                            tint = if (isActive) categoryColor else CokelatTeks.copy(alpha = 0.5f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = item.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isActive) categoryColor else CokelatTeks
                                        )
                                    },
                                    trailingIcon = {
                                        if (isActive) Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = categoryColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = { sortOption = item.key; showSortMenu = false },
                                    modifier = Modifier.background(
                                        if (isActive) categoryColor.copy(alpha = 0.06f) else Color.Transparent
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // LIST CERITA
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                when {
                    isLoading -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = categoryColor)
                    }
                    daftarCerita.isEmpty() -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Belum ada cerita dalam kategori ini",
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            fontFamily = RobotoFamily,
                            fontSize = 14.sp
                        )
                    }
                    else -> {
                        sortedCerita.forEachIndexed { index, cerita ->
                            PopularCard(
                                cerita = cerita,
                                onBacaClick = onBacaClick,
                                buttonColor = categoryColor
                            )
                            if (index < sortedCerita.lastIndex) {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}