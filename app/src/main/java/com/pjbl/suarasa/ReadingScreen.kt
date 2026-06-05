package com.pjbl.suarasa

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import com.pjbl.suarasa.ui.theme.*

// Helper Waktu
fun formatTime(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return String.format("%02d:%02d", minutes, seconds)
}

@OptIn(UnstableApi::class)
@Composable
fun ReadingScreen(storyId: String?, navController: NavController) {
    if (storyId == null) {
        navController.popBackStack()
        return
    }

    val context = LocalContext.current
    val db = Firebase.firestore
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val themeColor = Color(0xFFFDE7CF)
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val onBack = rememberSingleBackPress(navController)

    var cerita by remember { mutableStateOf<Cerita?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var savedScrollPercent by remember { mutableStateOf(0) }
    var fontSize by remember { mutableStateOf(17) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showTooltip by remember { mutableStateOf(true) }

    // Tooltip hilang otomatis setelah 2.5 detik
    LaunchedEffect(Unit) {
        delay(2500)
        showTooltip = false
    }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }

    // -------------------------------------------------------
    // FIX: Load audio via LaunchedEffect yang reaktif terhadap
    // perubahan audioUrl — bukan dari dalam callback Firestore.
    // Ini memastikan ExoPlayer selalu ter-setup ulang dengan benar
    // untuk setiap cerita, terlepas dari urutan buka cerita.
    // -------------------------------------------------------
    val audioUrl = cerita?.audioUrl ?: ""
    LaunchedEffect(audioUrl) {
        if (audioUrl.isNotEmpty()) {
            // Reset state audio sebelum load ulang
            isPlaying = false
            currentPosition = 0L
            duration = 0L

            exoPlayer.stop()
            exoPlayer.clearMediaItems()

            val mediaItem = MediaItem.fromUri(Uri.parse(audioUrl))
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
        }
    }

    // Listener untuk update duration, reset saat selesai, dan sinkronisasi isPlaying
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    // Ambil duration saat player siap
                    val d = exoPlayer.duration
                    if (d > 0L) duration = d
                }
                if (state == Player.STATE_ENDED) {
                    isPlaying = false
                    currentPosition = 0L
                    exoPlayer.seekTo(0L)
                    exoPlayer.pause()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                // FIX: Fallback — ambil duration saat mulai play,
                // antisipasi STATE_READY terlewat sebelum listener terpasang
                if (playing && duration == 0L) {
                    val d = exoPlayer.duration
                    if (d > 0L) duration = d
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Simpan progress saat layar ditutup
    DisposableEffect(uid, storyId) {
        onDispose {
            if (uid != null && scrollState.maxValue > 0) {
                val percent = (scrollState.value.toFloat() / scrollState.maxValue * 100)
                    .toInt().coerceIn(0, 100)
                Firebase.firestore.collection("users").document(uid)
                    .update("readProgress.$storyId", percent)
            }
        }
    }

    // Ambil progress tersimpan dari Firestore saat pertama buka
    LaunchedEffect(uid, storyId) {
        if (uid == null) return@LaunchedEffect
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val raw = doc?.get("readProgress") as? Map<*, *>
            savedScrollPercent = (raw?.get(storyId) as? Long)?.toInt()
                ?: (raw?.get(storyId) as? Int) ?: 0
        }
    }

    // Restore scroll ke posisi terakhir setelah konten selesai dimuat
    LaunchedEffect(isLoading, savedScrollPercent) {
        if (!isLoading && savedScrollPercent > 0 && scrollState.maxValue > 0) {
            val targetScroll = (savedScrollPercent / 100f * scrollState.maxValue).toInt()
            scrollState.scrollTo(targetScroll)
        }
    }

    // Simpan progress scroll ke Firestore setiap 2 detik
    LaunchedEffect(uid, storyId, isLoading) {
        if (uid == null || isLoading) return@LaunchedEffect
        while (true) {
            delay(2000)
            if (scrollState.maxValue > 0) {
                val percent = (scrollState.value.toFloat() / scrollState.maxValue * 100)
                    .toInt().coerceIn(0, 100)
                db.collection("users").document(uid)
                    .update("readProgress.$storyId", percent)
            }
        }
    }

    // Update currentPosition setiap detik saat audio sedang play
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            currentPosition = exoPlayer.currentPosition
            // FIX: Cek ulang duration setiap tick — antisipasi duration
            // belum ter-set saat pertama kali play
            if (duration == 0L) {
                val d = exoPlayer.duration
                if (d > 0L) duration = d
            }
            delay(1000)
        }
    }

    // Fetch data cerita dari Firestore
    // CATATAN: Setup audio TIDAK dilakukan di sini lagi —
    // sudah ditangani oleh LaunchedEffect(audioUrl) di atas
    LaunchedEffect(storyId) {
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        if (currentUid != null) {
            // TEMPORARY - hapus setelah test
            context.getSharedPreferences("reading_tracker", Context.MODE_PRIVATE)
                .edit().clear().apply()
            ReadingTracker.recordRead(context, storyId, db)
        }

        db.collection("stories").document(storyId).get().addOnSuccessListener { doc ->
            if (doc.exists()) {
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
                // ⚠️ Tidak ada exoPlayer.setMediaItem() di sini —
                // biarkan LaunchedEffect(audioUrl) yang handle
            }
            isLoading = false
        }.addOnFailureListener { isLoading = false }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.White,
            topBar = {
                Surface(color = themeColor, modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                    Box(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        IconButton(
                            onClick = { onBack() },
                            modifier = Modifier.align(Alignment.CenterStart).offset(x = (-4).dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowBackIosNew,
                                null,
                                tint = Color(0xFF4E342E),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { showFontSheet = true },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Icon(
                                Icons.Default.TextFields,
                                contentDescription = "Ukuran Teks",
                                tint = Color(0xFF4E342E),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        ) { padding ->
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFE5A353))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(scrollState)
                ) {
                    cerita?.isiCerita?.forEachIndexed { index, item ->
                        when (item.type) {
                            "text" -> {
                                Text(
                                    text = item.content,
                                    style = TextStyle(
                                        fontFamily = NunitoFamily,
                                        fontSize = fontSize.sp,
                                        lineHeight = (fontSize * 1.65).sp,
                                        color = Color(0xFF424242),
                                        textAlign = TextAlign.Justify
                                    ),
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                            "image" -> {
                                SubcomposeAsyncImage(
                                    model = item.content,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp),
                                    contentScale = ContentScale.Crop,
                                    loading = {
                                        ShimmerBox(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(200.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(40.dp))

                    Surface(color = themeColor, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Tamat",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(end = 24.dp),
                                fontFamily = RobotoFamily
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            androidx.compose.foundation.Image(
                                painter = painterResource(id = R.drawable.logo_suarasa),
                                contentDescription = "Logo",
                                modifier = Modifier
                                    .size(125.dp)
                                    .offset(x = 3.dp),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }
                }
            }
        }

        // --- FLOATING AUDIO PLAYER ---
        if (!isLoading && cerita?.audioUrl?.isNotEmpty() == true) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth(),
                color = themeColor.copy(alpha = 0.95f),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            // FIX: Cek duration sekali lagi sebelum play,
                            // sebagai jaring pengaman terakhir
                            if (duration == 0L) {
                                val d = exoPlayer.duration
                                if (d > 0L) duration = d
                            }
                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                exoPlayer.seekTo(0)
                            }
                            if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .background(Color.White, RoundedCornerShape(50.dp))
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFFE5A353)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Slider(
                            value = currentPosition.toFloat(),
                            onValueChange = {
                                currentPosition = it.toLong()
                                exoPlayer.seekTo(it.toLong())
                            },
                            valueRange = 0f..(duration.toFloat().coerceAtLeast(1f)),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFE5A353),
                                activeTrackColor = Color(0xFFE5A353)
                            ),
                            modifier = Modifier.height(20.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTime(currentPosition),
                                fontSize = 10.sp,
                                color = Color.Black.copy(0.6f)
                            )
                            Text(
                                text = formatTime(duration),
                                fontSize = 10.sp,
                                color = Color.Black.copy(0.6f)
                            )
                        }
                    }
                }
            }
        }

        // --- TOOLTIP "Ukuran Teks" muncul sekali lalu hilang ---
        AnimatedVisibility(
            visible = showTooltip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 58.dp, end = 8.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                // Ekor panah ke atas mengarah ke icon
                Box(
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .size(width = 12.dp, height = 7.dp)
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(size.width / 2f, 0f)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path, color = androidx.compose.ui.graphics.Color(0xFFFFFFFF))
                    }
                }
                // Bubble tooltip
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.TextFields,
                            contentDescription = null,
                            tint = Color(0xFF4E342E),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Atur ukuran teks",
                            style = TextStyle(
                                fontFamily = NunitoFamily,
                                fontSize = 12.sp,
                                color = Color(0xFF4E342E)
                            )
                        )
                    }
                }
            }
        }

        // OVERLAY gelap
        val sheetHeight = 300f // tinggi sheet dalam dp
        val swipeOffset = remember { Animatable(sheetHeight) }

        AnimatedVisibility(
            visible = showFontSheet,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) {
                        scope.launch {
                            swipeOffset.animateTo(
                                targetValue = sheetHeight,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 300,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            )
                            showFontSheet = false
                            swipeOffset.snapTo(sheetHeight)
                        }
                    }
            )
        }

        // --- BOTTOM SHEET UKURAN TEKS (animasi manual, tanpa AnimatedVisibility slide) ---
        if (showFontSheet) {
            LaunchedEffect(Unit) {
                swipeOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .offset(y = swipeOffset.value.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0) {
                                    scope.launch {
                                        swipeOffset.snapTo(
                                            (swipeOffset.value + dragAmount * 0.6f).coerceAtLeast(0f)
                                        )
                                    }
                                }
                            },
                            onDragEnd = {
                                scope.launch {
                                    if (swipeOffset.value > 80f) {
                                        // slide keluar dulu, baru sembunyikan
                                        swipeOffset.animateTo(
                                            targetValue = sheetHeight,
                                            animationSpec = androidx.compose.animation.core.tween(250)
                                        )
                                        showFontSheet = false
                                        swipeOffset.snapTo(sheetHeight)
                                    } else {
                                        swipeOffset.animateTo(
                                            targetValue = 0f,
                                            animationSpec = androidx.compose.animation.core.spring(
                                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            }
                        )
                    },
                color = Color.White,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .background(Color(0xFFDDCCBB), RoundedCornerShape(2.dp))
                            .align(Alignment.CenterHorizontally)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Ukuran Teks",
                        style = TextStyle(
                            fontFamily = NunitoFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4E342E)
                        )
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "A",
                            style = TextStyle(
                                fontFamily = NunitoFamily,
                                fontSize = 13.sp,
                                color = Color(0xFF9E9E9E)
                            )
                        )
                        Slider(
                            value = fontSize.toFloat(),
                            onValueChange = { fontSize = it.toInt() },
                            valueRange = 12f..24f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFE5A353),
                                activeTrackColor = Color(0xFFE5A353),
                                inactiveTrackColor = Color(0xFFEEDDCC)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "A",
                            style = TextStyle(
                                fontFamily = NunitoFamily,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4E342E)
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Contoh teks ukuran saat ini",
                        style = TextStyle(
                            fontFamily = NunitoFamily,
                            fontSize = fontSize.sp,
                            color = Color(0xFF757575)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}