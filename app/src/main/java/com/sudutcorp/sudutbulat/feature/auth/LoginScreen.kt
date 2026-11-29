package com.sudutcorp.sudutbulat.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.Role

private val HeaderMaxHeight = 232.dp
private val HeaderMinHeight = 64.dp

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = viewModel(),
    initialBannerError: String? = null,
    onLoginSuccess: (Role) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveUiState = if (uiState.errorMessage.isNullOrBlank() && !initialBannerError.isNullOrBlank()) {
        uiState.copy(errorMessage = initialBannerError)
    } else {
        uiState
    }

    LoginContent(
        uiState = effectiveUiState,
        onLoginChange = viewModel::onLoginChanged,
        onPasswordChange = viewModel::onPasswordChanged,
        onSubmit = { viewModel.login(onSuccess = onLoginSuccess) },
        onForgotPasswordClick = viewModel::openForgotPasswordSheet,
        modifier = modifier
    )

    if (uiState.forgotPassword.isSheetVisible) {
        ForgotPasswordBottomSheet(
            state = uiState.forgotPassword,
            onEmailChange = viewModel::onForgotPasswordEmailChanged,
            onSubmit = viewModel::submitForgotPassword,
            onDismiss = viewModel::dismissForgotPasswordSheet
        )
    }
}

@Composable
private fun LoginContent(
    uiState: AuthUiState,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val collapseRangePx = with(density) { (HeaderMaxHeight - HeaderMinHeight).toPx() }

    Scaffold(
        modifier = modifier,
        containerColor = Color.White,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(scrollState)
            ) {
                Spacer(
                    modifier = Modifier
                        .statusBarsPadding()
                        .height(HeaderMaxHeight)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    LoginTextBody()

                    LoginFormSection(
                        uiState = uiState,
                        onLoginChange = onLoginChange,
                        onPasswordChange = onPasswordChange,
                        onSubmit = onSubmit,
                        onForgotPasswordClick = onForgotPasswordClick
                    )

                    LoginFooterNote()
                }
            }

            LoginHeader(
                collapseFractionProvider = { (scrollState.value / collapseRangePx).coerceIn(0f, 1f) }
            )
        }
    }
}

@Composable
fun LoginHeader(
    modifier: Modifier = Modifier,
    collapseFractionProvider: () -> Float = { 0f }
) {
    // Reading scrollState inside LoginHeader isolates scroll recompositions from LoginFormSection
    val collapseFraction = collapseFractionProvider()
    val contentHeight = lerp(HeaderMaxHeight, HeaderMinHeight, collapseFraction)
    val corner = lerp(34.dp, 14.dp, collapseFraction)
    val logoSize = lerp(46.dp, 26.dp, collapseFraction)
    val fontSize = lerp(34.sp, 20.sp, collapseFraction)
    val spacing = lerp(10.dp, 8.dp, collapseFraction)
    val taglineHeight = lerp(34.dp, 0.dp, (collapseFraction * 1.6f).coerceIn(0f, 1f))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = corner, bottomEnd = corner))
            .drawWithCache {
                val gradient = Brush.verticalGradient(
                    colors = listOf(SBColor.Primary_400, SBColor.Primary_550)
                )
                val accentCircleLight = SBColor.Secondary_100.copy(alpha = 0.09f)
                val accentCircleSoft = Color.White.copy(alpha = 0.06f)
                onDrawBehind {
                    drawRect(brush = gradient)
                    drawCircle(
                        color = accentCircleLight,
                        radius = size.width * 0.42f,
                        center = Offset(size.width * 0.92f, size.height * 0.12f)
                    )
                    drawCircle(
                        color = accentCircleSoft,
                        radius = size.width * 0.34f,
                        center = Offset(size.width * 0.08f, size.height * 0.95f)
                    )
                }
            }
            .statusBarsPadding()
            .height(contentHeight),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.lg_sudutbulat_icon),
                    contentDescription = "Logo SudutBulat",
                    modifier = Modifier.size(logoSize),
                    colorFilter = ColorFilter.tint(SBColor.Secondary_100)
                )
                Spacer(Modifier.width(spacing))
                Text(
                    text = "SudutBulat",
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    color = SBColor.Secondary_100,
                    letterSpacing = (-0.5).sp
                )
            }

            if (taglineHeight > 1.dp) {
                Box(
                    modifier = Modifier
                        .height(taglineHeight)
                        .graphicsLayer {
                            alpha = (1f - collapseFraction * 1.9f).coerceIn(0f, 1f)
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Operasional UMKM Tahu Bulat",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SBColor.Secondary_100,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoginTextBody(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Selamat datang kembali",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = SBColor.Primary_550
        )
        Text(
            text = "Masuk ke akun Anda",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = SBColor.Grey_700,
            letterSpacing = (-0.4).sp
        )
        Text(
            text = stringResource(R.string.login_text_body),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = SBColor.Grey_500
        )
    }
}

@Composable
fun LoginFormSection(
    uiState: AuthUiState,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    onForgotPasswordClick: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val hasError = !uiState.errorMessage.isNullOrBlank()
    val canSubmit = !uiState.isLoading &&
        uiState.loginInput.isNotBlank() &&
        uiState.passwordInput.isNotBlank()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = uiState.loginInput,
            onValueChange = onLoginChange,
            enabled = !uiState.isLoading,
            isError = hasError,
            label = { Text("Email atau kode login") },
            placeholder = {
                Text(
                    text = "Contoh: owner atau nama@email.com",
                    fontSize = 13.sp,
                    color = SBColor.Grey_400
                )
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_user),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = if (uiState.loginInput.isNotEmpty() && !uiState.isLoading) {
                {
                    IconButton(onClick = { onLoginChange("") }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Hapus teks",
                            tint = SBColor.Grey_400,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = SBColor.Grey_700,
                unfocusedTextColor = SBColor.Grey_700,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                disabledContainerColor = SBColor.Grey_100,
                focusedBorderColor = SBColor.Primary_550,
                unfocusedBorderColor = SBColor.Grey_200,
                errorBorderColor = SBColor.Primary_550,
                focusedLabelColor = SBColor.Primary_550,
                unfocusedLabelColor = SBColor.Grey_500,
                errorLabelColor = SBColor.Primary_550,
                focusedLeadingIconColor = SBColor.Primary_550,
                unfocusedLeadingIconColor = SBColor.Grey_400,
                errorLeadingIconColor = SBColor.Primary_550,
                cursorColor = SBColor.Primary_550
            )
        )

        OutlinedTextField(
            value = uiState.passwordInput,
            onValueChange = onPasswordChange,
            enabled = !uiState.isLoading,
            isError = hasError,
            label = { Text("Kata sandi") },
            placeholder = {
                Text(
                    text = "Masukkan kata sandi",
                    fontSize = 13.sp,
                    color = SBColor.Grey_400
                )
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_lock),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = { passwordVisible = !passwordVisible },
                    enabled = !uiState.isLoading
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (passwordVisible) R.drawable.ic_eye_off else R.drawable.ic_eye
                        ),
                        contentDescription = if (passwordVisible) {
                            "Sembunyikan kata sandi"
                        } else {
                            "Tampilkan kata sandi"
                        },
                        tint = SBColor.Grey_500,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            singleLine = true,
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (!uiState.isLoading) {
                        focusManager.clearFocus()
                        onSubmit()
                    }
                }
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = SBColor.Grey_700,
                unfocusedTextColor = SBColor.Grey_700,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                disabledContainerColor = SBColor.Grey_100,
                focusedBorderColor = SBColor.Primary_550,
                unfocusedBorderColor = SBColor.Grey_200,
                errorBorderColor = SBColor.Primary_550,
                focusedLabelColor = SBColor.Primary_550,
                unfocusedLabelColor = SBColor.Grey_500,
                errorLabelColor = SBColor.Primary_550,
                focusedLeadingIconColor = SBColor.Primary_550,
                unfocusedLeadingIconColor = SBColor.Grey_400,
                errorLeadingIconColor = SBColor.Primary_550,
                cursorColor = SBColor.Primary_550
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = {
                    focusManager.clearFocus()
                    onForgotPasswordClick()
                },
                enabled = !uiState.isLoading,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Lupa kata sandi?",
                    color = SBColor.Primary_550,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        AnimatedVisibility(visible = hasError) {
            SBInlineAlert(
                message = uiState.errorMessage.orEmpty(),
                isError = true
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                onSubmit()
            },
            enabled = canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SBColor.Primary_550,
                contentColor = Color.White,
                disabledContainerColor = SBColor.Primary_200,
                disabledContentColor = Color.White
            )
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = "Masuk",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LoginFooterNote(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = SBColor.Grey_100.copy(alpha = 0.65f)
        ) {
            Text(
                text = "Akun operasional dibuat oleh Owner. Hubungi Owner jika Anda belum memiliki akun atau akun dinonaktifkan.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = SBColor.Grey_500,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        Text(
            text = "SudutBulat · v1.0",
            fontSize = 11.sp,
            color = SBColor.Grey_400
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForgotPasswordBottomSheet(
    state: ForgotPasswordUiState,
    onEmailChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.isEmailSent) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(60.dp),
                        shape = CircleShape,
                        color = SBColor.Success_100
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check),
                                contentDescription = "Tautan terkirim",
                                tint = SBColor.Success_600,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Text(
                        text = "Permintaan terkirim",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Jika email ${state.email} terdaftar, tautan reset telah dikirim. Periksa kotak masuk atau folder spam Anda.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = SBColor.Grey_500,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SBColor.Primary_550,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "Kembali ke Login",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = onSubmit,
                        enabled = !state.isSubmitting
                    ) {
                        Text(
                            text = "Tidak menerima email? Kirim ulang",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Primary_550
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = SBColor.Primary_100
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_lock),
                                contentDescription = null,
                                tint = SBColor.Primary_550,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Lupa kata sandi?",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = "Tautan reset akan dikirim ke email akun Anda.",
                            fontSize = 13.sp,
                            color = SBColor.Grey_500
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Alamat email",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SBColor.Grey_700
                    )
                    OutlinedTextField(
                        value = state.email,
                        onValueChange = onEmailChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isSubmitting,
                        isError = state.errorMessage != null,
                        placeholder = {
                            Text(
                                text = "nama@email.com",
                                fontSize = 14.sp,
                                color = SBColor.Grey_500
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_user),
                                contentDescription = null,
                                tint = if (state.errorMessage != null) SBColor.Primary_550 else SBColor.Grey_500,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!state.isSubmitting) {
                                    focusManager.clearFocus()
                                    onSubmit()
                                }
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SBColor.Primary_550,
                            unfocusedBorderColor = SBColor.Grey_200,
                            errorBorderColor = SBColor.Primary_550,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            disabledContainerColor = SBColor.Grey_100,
                            focusedTextColor = SBColor.Grey_700,
                            unfocusedTextColor = SBColor.Grey_700,
                            cursorColor = SBColor.Primary_550
                        )
                    )
                }

                state.errorMessage?.let { error ->
                    SBInlineAlert(message = error, isError = true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        enabled = !state.isSubmitting,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SBColor.Grey_100,
                            contentColor = SBColor.Grey_700
                        )
                    ) {
                        Text(
                            text = "Batal",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                        enabled = !state.isSubmitting && state.email.isNotBlank(),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SBColor.Primary_550,
                            contentColor = Color.White
                        )
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Kirim tautan",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showSystemUi = true, showBackground = true)
@Composable
private fun PrevLogin() {
    com.sudutcorp.sudutbulat.core.ui.theme.SudutBulatTheme {
        LoginContent(
            uiState = AuthUiState(),
            onLoginChange = {},
            onPasswordChange = {},
            onSubmit = {},
            onForgotPasswordClick = {}
        )
    }
}
