package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AuthController
import com.example.domain.CloudSyncStatus
import com.example.domain.SavedAccountRecord
import com.example.ui.NovaViewModel
import com.example.ui.theme.LocalNovaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaAccountSwitcherSheet(
    viewModel: NovaViewModel,
    onDismiss: () -> Unit,
    onSwitchToGuestMode: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val novaColors = LocalNovaColors.current
    val credentialManager = remember { CredentialManager.create(context) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val syncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()

    var isAuthBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val launchGoogleSwitch: () -> Unit = {
        authError = null
        isAuthBusy = true
        AuthController.switchOrAddGoogleAccount(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAuthBusy = false
                onDismiss()
            },
            onAuthError = { msg ->
                isAuthBusy = false
                authError = msg
            },
            scope = scope,
            onAuthCancelled = {
                isAuthBusy = false
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = novaColors.backgroundSecondary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "الحسابات والمزامنة السحابية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = novaColors.textPrimary
                    )
                    Text(
                        text = "تبديل المستخدم أو إضافة حساب وحفظ بياناتك للدخول من أي جهاز",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("account_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إغلاق",
                        tint = novaColors.textTertiary
                    )
                }
            }

            // Active Account Summary & Cloud Backup Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = novaColors.surface,
                border = BorderStroke(1.dp, novaColors.purplePrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(novaColors.activeSurface)
                        ) {
                            Text(
                                text = settings.displayName.trim().firstOrNull()?.uppercase() ?: "N",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = novaColors.purplePrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = novaColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (viewModel.isCloudAuthenticated) {
                                    viewModel.userEmail ?: "حساب Google"
                                } else {
                                    "وضع الضيف (محفوظ على هذا الجهاز فقط)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (viewModel.isCloudAuthenticated) {
                                novaColors.success.copy(alpha = 0.14f)
                            } else {
                                novaColors.warning.copy(alpha = 0.14f)
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = if (viewModel.isCloudAuthenticated) {
                                        Icons.Filled.CloudDone
                                    } else {
                                        Icons.Filled.PhoneAndroid
                                    },
                                    contentDescription = null,
                                    tint = if (viewModel.isCloudAuthenticated) novaColors.success else novaColors.warning,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (viewModel.isCloudAuthenticated) "سحابي" else "محلي",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (viewModel.isCloudAuthenticated) novaColors.success else novaColors.warning
                                )
                            }
                        }
                    }

                    if (viewModel.isCloudAuthenticated) {
                        val lastSyncLabel = formatSyncTime(syncState)
                        Text(
                            text = syncState.statusMessageAr ?: lastSyncLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = novaColors.textSecondary
                        )
                        OutlinedButton(
                            onClick = { viewModel.syncAccountNow() },
                            enabled = !syncState.isSyncing && !isAuthBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("account_sync_now_button")
                        ) {
                            if (syncState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جارٍ الحفظ والمزامنة...")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CloudSync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("حفظ ومزامنة بيانات الحساب في السحابة")
                            }
                        }
                    } else {
                        Button(
                            onClick = launchGoogleSwitch,
                            enabled = !isAuthBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = novaColors.purplePrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("account_link_google_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تسجيل الدخول بـ Google لحفظ بياناتك سحابياً")
                        }
                    }
                }
            }

            // Migrate Local Guest Data Card when signed in with Google and guest rows exist
            if (viewModel.isCloudAuthenticated && syncState.pendingGuestItemsCount > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = novaColors.elevatedSurface,
                    border = BorderStroke(1.dp, novaColors.borderPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "توجد ${syncState.pendingGuestItemsCount} عناصر محفوظة في وضع الضيف على هذا الجهاز",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = novaColors.textPrimary
                        )
                        Text(
                            text = "انقل محادثاتك وذاكرتك وتذكيراتك المحلية إلى حسابك السحابي لتتوفر من أي جهاز.",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary
                        )
                        Button(
                            onClick = { viewModel.migrateGuestDataToCloudAccount() },
                            enabled = !syncState.isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("account_migrate_guest_button")
                        ) {
                            Text("نقل بيانات الضيف إلى هذا الحساب")
                        }
                    }
                }
            }

            if (authError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = novaColors.error.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, novaColors.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = authError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Saved Accounts List on Device
            if (savedAccounts.isNotEmpty()) {
                HorizontalDivider(color = novaColors.borderSecondary)
                Text(
                    text = "الحسابات المسجلة على هذا الجهاز (${savedAccounts.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = novaColors.textPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedAccounts.forEach { record ->
                        val isActive = viewModel.isCloudAuthenticated && record.uid == viewModel.userId
                        SavedAccountRow(
                            record = record,
                            isActive = isActive,
                            enabled = !isAuthBusy,
                            onSelect = {
                                if (!isActive) launchGoogleSwitch()
                            },
                            onRemoveFromDevice = {
                                viewModel.removeSavedAccountFromDevice(record.uid)
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = novaColors.borderSecondary)

            // Add / Switch Account Primary Action
            NovaGradientButton(
                text = if (isAuthBusy) "جاري فتح قائمة الحسابات..." else "إضافة حساب Google جديد أو تبديل الحساب",
                enabled = !isAuthBusy,
                onClick = launchGoogleSwitch,
                leadingContent = {
                    if (isAuthBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                },
                modifier = Modifier.testTag("account_add_or_switch_button")
            )

            if (viewModel.isCloudAuthenticated) {
                TextButton(
                    onClick = {
                        AuthController.signOut(credentialManager, scope) {
                            onDismiss()
                            onSignedOut()
                        }
                    },
                    enabled = !isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("account_sheet_signout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = novaColors.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تسجيل الخروج والعودة لشاشة الدخول", color = novaColors.error)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SavedAccountRow(
    record: SavedAccountRecord,
    isActive: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onRemoveFromDevice: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) novaColors.activeSurface else novaColors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) novaColors.purplePrimary else novaColors.borderPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onSelect() }
            .testTag("saved_account_row_${record.uid}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isActive) novaColors.purplePrimary else novaColors.elevatedSurface)
            ) {
                Text(
                    text = record.displayName.trim().firstOrNull()?.uppercase() ?: "N",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) Color.White else novaColors.purplePrimary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = novaColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = record.email ?: "حساب Google",
                    style = MaterialTheme.typography.bodySmall,
                    color = novaColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isActive) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "الحساب النشط",
                    tint = novaColors.purplePrimary,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(20.dp)
                )
            } else {
                Text(
                    text = "تبديل",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = novaColors.purplePrimary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = onRemoveFromDevice,
                    modifier = Modifier.testTag("remove_saved_account_${record.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إزالة الاختصار من الجهاز",
                        tint = novaColors.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun formatSyncTime(syncState: CloudSyncStatus): String {
    if (syncState.lastSyncedAtMillis <= 0L) {
        return "الحساب متصل بالسحابة — أي محادثة أو ذاكرة تُحفظ تلقائياً."
    }
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return "آخر مزامنة سحابية اليوم الساعة ${formatter.format(Date(syncState.lastSyncedAtMillis))}"
}
