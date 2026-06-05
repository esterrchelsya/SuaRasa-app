package com.pjbl.suarasa

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.foundation.Canvas
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.pjbl.suarasa.ui.theme.CokelatTeks
import com.pjbl.suarasa.ui.theme.CokelatTua
import com.pjbl.suarasa.ui.theme.KremMuda
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class Achievement(
    val id: String = "",
    val title: String = "",
    val minStories: Int = 0,
    val maxStories: Int = 0,
    val order: Int = 0,
    val color: String = "#E5A353",
    val coinReward: Int = 10
)

fun Achievement.parsedColor(): Color = try {
    Color(android.graphics.Color.parseColor(color))
} catch (e: Exception) { Color(0xFFE5A353) }

fun Achievement.iconColor(readCount: Int): Color =
    if (readCount < minStories) Color(0xFFBDBDBD) else parsedColor()

fun currentBadge(achievements: List<Achievement>, readCount: Int): Achievement? =
    achievements.sortedBy { it.order }.lastOrNull { readCount >= it.minStories }
        ?: achievements.minByOrNull { it.order }

private data class AchievementRefreshResult(
    val achievements: List<Achievement>,
    val readCount: Int,
    val coins: Int,
    val claimedBadges: List<String>
)

private suspend fun fetchAchievementDataSuspend(
    db: FirebaseFirestore,
    uid: String?
): AchievementRefreshResult = suspendCancellableCoroutine { cont ->
    db.collection("achievements").get()
        .addOnSuccessListener { snap ->
            val achievements = snap.documents.mapNotNull { d ->
                d.toObject(Achievement::class.java)?.copy(id = d.id)
            }.sortedBy { it.order }

            if (uid == null) {
                cont.resume(AchievementRefreshResult(achievements, 0, 0, emptyList()))
                return@addOnSuccessListener
            }
            db.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    @Suppress("UNCHECKED_CAST")
                    cont.resume(AchievementRefreshResult(
                        achievements  = achievements,
                        readCount     = (doc.getLong("totalRead") ?: 0L).toInt(),
                        coins         = (doc.getLong("coins") ?: 0L).toInt(),
                        claimedBadges = (doc.get("claimedBadges") as? List<String>) ?: emptyList()
                    ))
                }
                .addOnFailureListener { cont.resume(AchievementRefreshResult(achievements, 0, 0, emptyList())) }
        }
        .addOnFailureListener { cont.resume(AchievementRefreshResult(emptyList(), 0, 0, emptyList())) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementScreen() {
    val db    = FirebaseFirestore.getInstance()
    val uid   = FirebaseAuth.getInstance().currentUser?.uid
    val scope = rememberCoroutineScope()

    var achievements    by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var readCount       by remember { mutableIntStateOf(0) }
    var coins           by remember { mutableIntStateOf(0) }
    var claimedBadges   by remember { mutableStateOf<List<String>>(emptyList()) }
    var showClaimAnim   by remember { mutableStateOf(false) }
    var claimCoinAmount by remember { mutableIntStateOf(0) }
    var isRefreshing    by remember { mutableStateOf(false) }
    val ptrState = rememberPullToRefreshState()

    LaunchedEffect(Unit) {
        db.collection("achievements").addSnapshotListener { snap, _ ->
            achievements = snap?.documents?.mapNotNull { d ->
                d.toObject(Achievement::class.java)?.copy(id = d.id)
            }?.sortedBy { it.order } ?: emptyList()
        }
    }
    LaunchedEffect(uid) {
        if (uid != null) {
            db.collection("users").document(uid).addSnapshotListener { doc, _ ->
                readCount     = (doc?.getLong("totalRead") ?: 0L).toInt()
                coins         = (doc?.getLong("coins") ?: 0L).toInt()
                @Suppress("UNCHECKED_CAST")
                claimedBadges = (doc?.get("claimedBadges") as? List<String>) ?: emptyList()
            }
        }
    }

    val highlight = currentBadge(achievements, readCount)

    PullToRefreshBox(
        state = ptrState,
        isRefreshing = isRefreshing,
        onRefresh = {
            if (isRefreshing || showClaimAnim) return@PullToRefreshBox
            scope.launch {
                isRefreshing = true
                val result = fetchAchievementDataSuspend(db, uid)
                achievements  = result.achievements
                readCount     = result.readCount
                coins         = result.coins
                claimedBadges = result.claimedBadges
                isRefreshing  = false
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
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().background(KremMuda)) {
                Column(modifier = Modifier.fillMaxWidth().background(Color.White).padding(top = 16.dp, bottom = 20.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pencapaian", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CokelatTeks)
                        Surface(shape = RoundedCornerShape(50), color = Color(0xFFFFF8E1), border = BorderStroke(1.dp, Color(0xFFFFD54F))) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text("🪙", fontSize = 14.sp)
                                Spacer(Modifier.width(4.dp))
                                Text("$coins Koin", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (highlight != null) {
                        val hlColor = highlight.parsedColor()
                        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = hlColor), elevation = CardDefaults.cardElevation(0.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text("Pencapaian saat ini", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                                    Text(highlight.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    } else {
                        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)), elevation = CardDefaults.cardElevation(0.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFBDBDBD).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.EmojiEvents, null, tint = Color(0xFFBDBDBD), modifier = Modifier.size(28.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Pencapaian saat ini", fontSize = 12.sp, color = Color.Gray)
                                    Text("Belum ada pencapaian", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFBDBDBD))
                                }
                            }
                        }
                    }
                }

                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) {
                    item { Text("Semua Pencapaian", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CokelatTeks, modifier = Modifier.padding(bottom = 10.dp)) }
                    items(achievements, key = { it.id }) { ach ->
                        val isUnlocked = readCount >= ach.maxStories
                        val isClaimed  = claimedBadges.contains(ach.id)
                        val canClaim   = isUnlocked && !isClaimed
                        AchievementRow(
                            ach = ach, readCount = readCount, canClaim = canClaim, isClaimed = isClaimed,
                            onClaim = {
                                if (uid != null && canClaim) {
                                    claimCoinAmount = ach.coinReward
                                    db.collection("users").document(uid).update(
                                        "coins", FieldValue.increment(ach.coinReward.toLong()),
                                        "claimedBadges", FieldValue.arrayUnion(ach.id)
                                    )
                                    showClaimAnim = true
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }

            if (showClaimAnim) {
                CoinClaimAnimation(coinAmount = claimCoinAmount) { showClaimAnim = false }
            }
        }
    }
}

@Composable
fun AchievementRow(ach: Achievement, readCount: Int, canClaim: Boolean, isClaimed: Boolean, onClaim: () -> Unit) {
    val progress = (readCount - ach.minStories).coerceIn(0, ach.maxStories - ach.minStories)
    val total    = (ach.maxStories - ach.minStories).coerceAtLeast(1)
    val fraction = progress.toFloat() / total
    val done     = readCount >= ach.maxStories
    val color    = ach.iconColor(readCount)
    val badgeCol = ach.parsedColor()

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(if (done) Icons.Default.CheckCircle else Icons.Default.EmojiEvents, null, tint = color, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(ach.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = CokelatTeks)
                        Text("${readCount.coerceIn(ach.minStories, ach.maxStories)} / ${ach.maxStories} Cerita", fontSize = 12.sp, color = Color.Gray)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (readCount >= ach.minStories) badgeCol else Color(0xFFBDBDBD),
                        trackColor = badgeCol.copy(alpha = 0.15f)
                    )
                }
            }
            if (done) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🪙", fontSize = 13.sp)
                        Spacer(Modifier.width(4.dp))
                        Text("+${ach.coinReward} Koin", fontSize = 12.sp, color = Color(0xFFE65100), fontWeight = FontWeight.Medium)
                    }
                    when {
                        isClaimed -> Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFE8F5E9)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF4CAF50), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sudah Diklaim", fontSize = 11.sp, color = Color(0xFF4CAF50), fontWeight = FontWeight.Medium)
                            }
                        }
                        canClaim -> Button(onClick = onClaim, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5A353)), shape = RoundedCornerShape(8.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), modifier = Modifier.height(30.dp)) {
                            Text("Klaim", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}

// ── COIN CLAIM ANIMATION — koin terbang ke kanan atas ────────────────────────
private data class FlyingCoin(
    val startX: Float, val startY: Float,
    val offsetX: Float, val offsetY: Float,
    val delay: Int
)

@Composable
fun CoinClaimAnimation(coinAmount: Int, onDone: () -> Unit) {
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60)
        triggered = true
        delay(900)
        onDone()
    }

    val coins = remember {
        List(8) { i ->
            FlyingCoin(
                startX  = 0.5f + (Random.nextFloat() - 0.5f) * 0.3f,
                startY  = 0.5f + (Random.nextFloat() - 0.5f) * 0.2f,
                offsetX = 0.28f + Random.nextFloat() * 0.12f,
                offsetY = 0.32f + Random.nextFloat() * 0.12f,
                delay   = i * 55
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        coins.forEach { coin ->
            key(coin) {
                FlyingCoinDot(coin = coin, triggered = triggered)
            }
        }

        // Label "+N Koin" muncul di pojok kanan atas
        val labelAlpha by animateFloatAsState(
            targetValue = if (triggered) 1f else 0f,
            animationSpec = tween(220), label = "labelAlpha"
        )
        val labelOffsetY by animateFloatAsState(
            targetValue = if (triggered) 0f else 12f,
            animationSpec = tween(220), label = "labelOffsetY"
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 52.dp, end = 24.dp)
                .graphicsLayer { alpha = labelAlpha; translationY = labelOffsetY },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🪙", fontSize = 16.sp)
            Spacer(Modifier.width(4.dp))
            Text(
                "+$coinAmount",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFE65100)
            )
        }
    }
}

@Composable
private fun FlyingCoinDot(coin: FlyingCoin, triggered: Boolean) {
    var active by remember { mutableStateOf(false) }
    LaunchedEffect(triggered) {
        if (triggered) {
            delay(coin.delay.toLong())
            active = true
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "coinProgress"
    )

    val dotAlpha by animateFloatAsState(
        targetValue = if (active) (if (progress > 0.75f) 1f - ((progress - 0.75f) / 0.25f) else 1f) else 0f,
        animationSpec = tween(80), label = "dotAlpha"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val startX = coin.startX * size.width
        val startY = coin.startY * size.height
        val endX   = size.width  * (1f - coin.offsetX)
        val endY   = size.height * coin.offsetY * 0.18f

        val t  = progress
        val cx = startX + (endX - startX) * t
        val cy = startY + (endY - startY) * t - 80f * t * (1f - t)

        drawCircle(
            color = Color(0xFFFFD700).copy(alpha = dotAlpha),
            radius = 10f,
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFFFFB300).copy(alpha = dotAlpha * 0.6f),
            radius = 6f,
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
    }
}