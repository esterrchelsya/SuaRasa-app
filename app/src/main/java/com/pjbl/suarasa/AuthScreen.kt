package com.pjbl.suarasa

import android.app.Activity
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.pjbl.suarasa.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Date

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 2 }, initialPage = 1)
    val scope = rememberCoroutineScope()

    // ── Connectivity ──────────────────────────────────────────────────────────
    val isConnected by context.observeConnectivity().collectAsState(initial = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(30.dp))

        Image(
            painter = painterResource(id = R.drawable.logo_suarasa),
            contentDescription = "Logo",
            modifier = Modifier.size(170.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        val tabTitles = listOf("DAFTAR", "MASUK")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                tabTitles.forEachIndexed { index, title ->
                    val pageOffset = pagerState.currentPageOffsetFraction
                    val selectedFraction = when {
                        pagerState.currentPage == index -> 1f - kotlin.math.abs(pageOffset)
                        pagerState.currentPage == index - 1 && pageOffset > 0 -> pageOffset
                        pagerState.currentPage == index + 1 && pageOffset < 0 -> -pageOffset
                        else -> 0f
                    }.coerceIn(0f, 1f)

                    val activeColor   = Color(0xFFB06000)
                    val inactiveColor = Color(0xFFBFA07A)
                    val tabColor = androidx.compose.ui.graphics.lerp(inactiveColor, activeColor, selectedFraction)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                scope.launch { pagerState.animateScrollToPage(index, animationSpec = tween(durationMillis = 500)) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            fontSize = 16.sp,
                            fontWeight = if (selectedFraction > 0.5f) FontWeight.Bold else FontWeight.Medium,
                            color = tabColor,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0xFFE8D5C0), RoundedCornerShape(50.dp))
            ) {
                val progress = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val totalWidthPx = constraints.maxWidth.toFloat()
                val paddingPx = with(LocalDensity.current) { 4.dp.toPx() }
                val indicatorWidth = maxWidth / 2 - 8.dp

                Box(
                    modifier = Modifier
                        .width(indicatorWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = (totalWidthPx / 2f) * progress + paddingPx
                        }
                        .background(Color(0xFFB06000), RoundedCornerShape(50.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (page == 0) {
                    AuthFormContent(isLogin = false, isConnected = isConnected, onAuthSuccess = onAuthSuccess)
                } else {
                    AuthFormContent(isLogin = true, isConnected = isConnected, onAuthSuccess = onAuthSuccess)
                }
            }
        }
    }
}

@Composable
fun AuthFormContent(isLogin: Boolean, isConnected: Boolean = true, onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var nama by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showForgotPassword by remember { mutableStateOf(false) }

    var emailError by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf("") }
    var emailTouched by remember { mutableStateOf(false) }
    var passwordTouched by remember { mutableStateOf(false) }

    // Tombol aktif hanya jika semua kolom terisi
    val isFormValid = email.isNotEmpty() && password.isNotEmpty() && (isLogin || nama.isNotEmpty())

    val webClientId = stringResource(id = R.string.default_web_client_id)

    val gso = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)!!
                isGoogleLoading = true

                val credential = GoogleAuthProvider.getCredential(account.idToken!!, null)
                auth.signInWithCredential(credential)
                    .addOnSuccessListener { authResult ->
                        val user = authResult.user
                        val uid = user?.uid ?: ""

                        db.collection("users").document(uid).get()
                            .addOnSuccessListener { document ->
                                if (!document.exists()) {
                                    val userData = hashMapOf(
                                        "id_user"       to uid,
                                        "nama"          to (user?.displayName ?: "Google User"),
                                        "email"         to (user?.email ?: ""),
                                        "role"          to "user",
                                        "createdAt"     to Date(),
                                        "bookmarks"     to arrayListOf<String>(),
                                        "readList"      to arrayListOf<String>(),
                                        "readProgress"  to hashMapOf<String, Int>(),
                                        "totalRead"     to 0L,
                                        "profileImage"  to (user?.photoUrl?.toString() ?: "")
                                    )
                                    db.collection("users").document(uid).set(userData)
                                        .addOnSuccessListener {
                                            isGoogleLoading = false
                                            Toast.makeText(context, "Selamat datang, ${user?.displayName}", Toast.LENGTH_SHORT).show()
                                            onAuthSuccess()
                                        }
                                        .addOnFailureListener { e ->
                                            isGoogleLoading = false
                                            Toast.makeText(context, "Gagal membuat data: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                } else {
                                    isGoogleLoading = false
                                    onAuthSuccess()
                                }
                            }
                    }
                    .addOnFailureListener { e ->
                        isGoogleLoading = false
                        Toast.makeText(context, "Autentikasi Google Gagal: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
            } catch (e: ApiException) {
                isGoogleLoading = false
                Toast.makeText(context, "Google Sign-In Gagal (${e.statusCode}): ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        } else {
            isGoogleLoading = false
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!isLogin) {
            CustomTextField(value = nama, onValueChange = { nama = it }, label = "Nama Pengguna", icon = Icons.Default.Person)
            Spacer(modifier = Modifier.height(16.dp))
        }

        CustomTextField(
            value = email,
            onValueChange = {
                email = it
                if (emailTouched) emailError = ""
            },
            onFocusLost = {
                emailTouched = true
                if (email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                    emailError = "Format email tidak valid"
                }
            },
            label = "Email",
            icon = Icons.Default.Email,
            errorMessage = emailError
        )
        Spacer(modifier = Modifier.height(16.dp))

        CustomTextField(
            value = password,
            onValueChange = {
                password = it
                if (passwordTouched) passwordError = ""
            },
            onFocusLost = {
                passwordTouched = true
                if (password.isNotEmpty() && password.length < 6) {
                    passwordError = "Kata sandi terlalu pendek"
                }
            },
            label = "Kata Sandi",
            icon = Icons.Default.Lock,
            isPassword = true,
            passwordVisible = passwordVisible,
            onVisibilityChange = { passwordVisible = !passwordVisible },
            errorMessage = passwordError
        )

        if (isLogin) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Text(
                    text = "Lupa Sandi?",
                    color = Color(0xFFB06000),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showForgotPassword = true }
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (showForgotPassword) {
            ForgotPasswordDialog(
                onDismiss = { showForgotPassword = false },
                auth = auth
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // ── Tombol Masuk / Daftar ─────────────────────────────────────────────
        // Tombol tetap aktif saat offline — feedback diberikan lewat Toast saat ditekan
        Button(
            onClick = {
                // Cek koneksi PERTAMA sebelum apapun
                if (!isConnected) {
                    Toast.makeText(
                        context,
                        "Tidak ada koneksi internet. Periksa jaringanmu dan coba lagi.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@Button
                }
                // Validasi inline — set error di bawah kolom
                var hasError = false
                if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                    emailError = "Format email tidak valid"
                    hasError = true
                }
                if (password.length < 6) {
                    passwordError = "Kata sandi terlalu pendek"
                    hasError = true
                }
                if (hasError) return@Button
                isLoading = true
                if (isLogin) {
                    auth.signInWithEmailAndPassword(email.trim(), password)
                        .addOnSuccessListener {
                            isLoading = false
                            onAuthSuccess()
                        }
                        .addOnFailureListener { e ->
                            isLoading = false
                            Toast.makeText(context, "Login Gagal: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    auth.createUserWithEmailAndPassword(email.trim(), password)
                        .addOnSuccessListener { result ->
                            val uid = result.user?.uid ?: ""
                            val userData = hashMapOf(
                                "id_user"       to uid,
                                "nama"          to nama,
                                "email"         to email.trim(),
                                "role"          to "user",
                                "createdAt"     to Date(),
                                "bookmarks"     to arrayListOf<String>(),
                                "readList"      to arrayListOf<String>(),
                                "readProgress"  to hashMapOf<String, Int>(),
                                "totalRead"     to 0L,
                                "profileImage"  to ""
                            )
                            db.collection("users").document(uid).set(userData)
                                .addOnSuccessListener {
                                    isLoading = false
                                    onAuthSuccess()
                                }
                                .addOnFailureListener { e ->
                                    result.user?.delete()
                                    isLoading = false
                                    Toast.makeText(context, "Gagal menyimpan data: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                        }
                        .addOnFailureListener { e ->
                            isLoading = false
                            Toast.makeText(context, "Daftar Gagal: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            modifier = Modifier.fillMaxWidth().height(55.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CokelatTua,
                contentColor = Color.White,
                disabledContainerColor = CokelatTua.copy(alpha = 0.5f),
                disabledContentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            enabled = !isLoading && isFormValid  // disable saat loading atau form belum lengkap
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = if (isLogin) "MASUK" else "DAFTAR",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // ── Pesan offline — muncul halus di bawah tombol ──────────────────────
        AnimatedVisibility(
            visible = !isConnected,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit  = shrinkVertically(tween(300)) + fadeOut(tween(300))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.SignalWifiOff,
                    contentDescription = null,
                    tint = Color(0xFFBFA07A),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Diperlukan koneksi internet untuk ${if (isLogin) "masuk" else "mendaftar"}",
                    fontSize = 12.sp,
                    color = Color(0xFFBFA07A),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.LightGray)
            Text("  atau  ", color = Color.Gray, fontSize = 14.sp)
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.LightGray)
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ── Tombol Google ─────────────────────────────────────────────────────
        // Sama — tetap aktif, cek koneksi saat ditekan
        OutlinedButton(
            onClick = {
                if (!isConnected) {
                    Toast.makeText(
                        context,
                        "Tidak ada koneksi internet. Periksa jaringanmu dan coba lagi.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@OutlinedButton
                }
                if (!isLoading && !isGoogleLoading) {
                    googleSignInClient.signOut().addOnCompleteListener {
                        val signInIntent = googleSignInClient.signInIntent
                        googleAuthLauncher.launch(signInIntent)
                    }
                }
            },
            enabled = !isLoading && !isGoogleLoading,
            modifier = Modifier.fillMaxWidth().height(55.dp),
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDDDDDD)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF444444),
                disabledContainerColor = Color.White,
                disabledContentColor = Color(0xFF444444).copy(alpha = 0.4f)
            )
        ) {
            if (isGoogleLoading) {
                CircularProgressIndicator(
                    color = Color(0xFFB06000),
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_google),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Lanjutkan dengan Google",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF444444)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onVisibilityChange: () -> Unit = {},
    errorMessage: String = "",
    onFocusLost: () -> Unit = {}
) {
    val isError = errorMessage.isNotEmpty()
    var wasFocused by remember { mutableStateOf(false) }
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        wasFocused = true
                    } else if (wasFocused) {
                        onFocusLost()
                    }
                },
            textStyle = androidx.compose.ui.text.TextStyle(
                color = CokelatTeks,
                fontSize = 16.sp
            ),
            placeholder = { Text(label, color = Color.LightGray) },
            leadingIcon = {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (isError) Color(0xFFB00020) else CokelatTeks
                )
            },
            trailingIcon = {
                if (isPassword) {
                    IconButton(onClick = onVisibilityChange) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = Color.Gray
                        )
                    }
                }
            },
            visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            shape = RoundedCornerShape(12.dp),
            isError = isError,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CokelatTua,
                unfocusedBorderColor = Color.LightGray,
                errorBorderColor = Color(0xFFB00020),
                cursorColor = CokelatTua,
                focusedTextColor = CokelatTeks,
                unfocusedTextColor = CokelatTeks
            ),
            singleLine = true
        )
        if (isError) {
            Text(
                text = errorMessage,
                color = Color(0xFFB00020),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun SocialIcon(
    resId: Int,
    enabled: Boolean = true,
    modifier: Modifier,
    imagePadding: androidx.compose.ui.unit.Dp = 10.dp,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = androidx.compose.foundation.shape.CircleShape,
        color = Color.White,
        modifier = modifier,
        shadowElevation = 2.dp
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = null,
            modifier = Modifier.padding(imagePadding)
        )
    }
}

@Composable
fun ForgotPasswordDialog(
    onDismiss: () -> Unit,
    auth: FirebaseAuth
) {
    val context = LocalContext.current
    var forgotEmail by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var emailSent by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = if (emailSent) "Email Terkirim!" else "Lupa Kata Sandi",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFFB06000)
            )
        },
        text = {
            if (emailSent) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Link reset kata sandi telah dikirim ke:", color = Color.Gray, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = forgotEmail, fontWeight = FontWeight.Bold, color = Color(0xFF5C3D11), fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Buka email kamu, lalu klik link yang dikirim. Kamu akan langsung diarahkan ke halaman buat sandi baru tanpa perlu memasukkan kode secara manual.",
                        color = Color.Gray,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            } else {
                Column {
                    Text(
                        text = "Masukkan email akun kamu. Kami akan mengirim link untuk mereset kata sandi.",
                        color = Color.Gray,
                        fontSize = 14.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = forgotEmail,
                        onValueChange = { forgotEmail = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Email", color = Color.LightGray) },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFF5C3D11))
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFB06000),
                            unfocusedBorderColor = Color.LightGray,
                            cursorColor = Color(0xFFB06000),
                            focusedTextColor = Color(0xFF5C3D11),
                            unfocusedTextColor = Color(0xFF5C3D11)
                        ),
                        singleLine = true,
                        enabled = !isSending
                    )
                }
            }
        },
        confirmButton = {
            if (emailSent) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB06000)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Oke, Mengerti", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        if (forgotEmail.isBlank()) {
                            Toast.makeText(context, "Masukkan email terlebih dahulu", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isSending = true
                        auth.sendPasswordResetEmail(forgotEmail.trim())
                            .addOnSuccessListener {
                                isSending = false
                                emailSent = true
                            }
                            .addOnFailureListener { e ->
                                isSending = false
                                Toast.makeText(context, "Gagal mengirim email: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                    },
                    enabled = !isSending,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB06000),
                        disabledContainerColor = Color(0xFFB06000)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSending) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Kirim Link", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            if (!emailSent) {
                TextButton(onClick = { if (!isSending) onDismiss() }) {
                    Text("Batal", color = Color.Gray)
                }
            }
        }
    )
}