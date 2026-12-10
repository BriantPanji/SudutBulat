package com.sudutcorp.sudutbulat.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBAvatar
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBLabeledTextField
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileBottomSheet(
    state: EditProfileUiState,
    identity: ProfileIdentityUi,
    assignedOutletName: String?,
    isPhotoUpdating: Boolean,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onChangePhotoClick: () -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val phoneFocus = remember { FocusRequester() }
    val canSubmit = !state.isSubmitting && state.hasChanges && state.name.trim().length >= 2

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
                            painter = painterResource(id = R.drawable.ic_user),
                            contentDescription = null,
                            tint = SBColor.Primary_550,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Edit profil",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "Perbarui nama tampilan, nomor HP, atau foto profil Anda.",
                        fontSize = 13.sp,
                        color = SBColor.Grey_500
                    )
                }
            }

            // Ringkasan Foto Profil (pakai alur foto profil yang sudah ada)
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SBAvatar(
                            initials = identity.initials,
                            photoUrl = identity.photoUrl,
                            size = 44.dp,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            isLoading = isPhotoUpdating,
                            contentDescription = "Foto profil ${identity.displayName}"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Foto profil",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Grey_700
                            )
                            Text(
                                text = if (identity.photoUrl.isNullOrBlank()) {
                                    "Menggunakan inisial ${identity.initials}"
                                } else {
                                    "Foto profil aktif"
                                },
                                fontSize = 12.sp,
                                color = SBColor.Grey_500
                            )
                        }
                    }

                    TextButton(
                        onClick = onChangePhotoClick,
                        enabled = !state.isSubmitting && !isPhotoUpdating,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Ubah foto",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550
                        )
                    }
                }
            }

            SBLabeledTextField(
                label = "Nama lengkap",
                value = state.name,
                placeholder = "Masukkan nama lengkap",
                leadingIconRes = R.drawable.ic_user,
                onValueChange = { if (!state.isSubmitting) onNameChange(it) },
                imeAction = ImeAction.Next,
                onImeAction = { phoneFocus.requestFocus() }
            )

            SBLabeledTextField(
                label = "Nomor HP (opsional)",
                value = state.phone,
                placeholder = "Contoh: 081234567890",
                leadingIconRes = R.drawable.ic_info,
                onValueChange = { if (!state.isSubmitting) onPhoneChange(it) },
                modifier = Modifier.focusRequester(phoneFocus),
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
                onImeAction = {
                    if (canSubmit) {
                        focusManager.clearFocus()
                        onSubmit()
                    }
                }
            )

            // Data Akun Terkunci (Read-only)
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = SBColor.Grey_100.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_lock),
                            contentDescription = null,
                            tint = SBColor.Grey_500,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Data akun terkunci (tidak dapat diubah)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_600
                        )
                    }

                    SBKeyValueRow(
                        label = "Kode login",
                        value = if (identity.userId.isNotBlank()) "@${identity.userId}" else "-",
                        labelColor = SBColor.Grey_500
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_200.copy(alpha = 0.7f))
                    SBKeyValueRow(
                        label = "Email",
                        value = identity.email.ifBlank { "-" },
                        labelColor = SBColor.Grey_500
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_200.copy(alpha = 0.7f))
                    SBKeyValueRow(
                        label = "Peran",
                        value = identity.roleLabel,
                        labelColor = SBColor.Grey_500
                    )
                    if (!assignedOutletName.isNullOrBlank()) {
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_200.copy(alpha = 0.7f))
                        SBKeyValueRow(
                            label = "Outlet penugasan",
                            value = assignedOutletName,
                            labelColor = SBColor.Grey_500
                        )
                    }
                }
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
                    enabled = canSubmit,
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
                            text = "Simpan perubahan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
