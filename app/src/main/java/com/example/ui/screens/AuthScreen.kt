package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.AuthController
import com.example.domain.SavedAccountRecord
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaBrandLogo
import com.example.ui.components.NovaGradientButton
import com.example.ui.components.NovaWordmark
import com.example.ui.theme.LocalNovaColors

@Composable
fun AuthScreen(
    savedAccounts: List<SavedAccountRecord> = emptyList(),
    onRemoveSavedAccount: (String) -> Unit = {},
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val novaColors = LocalNovaColors.current
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (savedAccounts.isEmpty()) {
            AuthController.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val launchGoogleAccountPicker: () -> Unit = {
        errorMessage = null
        isLoading = true
        AuthController.switchOrAddGoogleAccount(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NovaBrandLogo(size = 96.dp, animated = false)
                Spacer(modifier = Modifier.height(10.dp))
                NovaWordmark(fontSizeSp = 34f)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "مساعد ذكاء اصطناعي متكامل",
                    style = MaterialTheme.typography.titleMedium,
                    color = novaColors.purplePrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "منصة ذكاء اصطناعي متكاملة للمحادثة والصوت المباشر والبحث وتحليل الملفات. تسجيل الدخول بحساب Google إلزامي للحصول على المساعدة وتفعيل خطتك المجانية وحفظ بياناتك سحابياً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = novaColors.textSecondary,
                    textAlign = TextAlign.Center
                )

                if (savedAccounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "الحسابات المحفوظة على هذا الجهاز",
                        style = MaterialTheme.typography.labelLarge,
                        color = novaColors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedAccounts.forEach { account ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = novaColors.surface,
                                border = BorderStroke(1.dp, novaColors.borderPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !isLoading) { launchGoogleAccountPicker() }
                                    .testTag("auth_saved_account_${account.uid}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(novaColors.activeSurface)
                                    ) {
                                        Text(
                                            text = account.displayName.trim().firstOrNull()?.uppercase() ?: "N",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = novaColors.purplePrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = account.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = novaColors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = account.email ?: "حساب Google",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = novaColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.CloudDone,
                                        contentDescription = "محفوظ سحابياً",
                                        tint = novaColors.success,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    IconButton(
                                        onClick = { onRemoveSavedAccount(account.uid) },
                                        modifier = Modifier.testTag("auth_remove_account_${account.uid}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "إزالة من هذا الجهاز",
                                            tint = novaColors.textTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                NovaGradientButton(
                    text = when {
                        isLoading -> "جاري تسجيل الدخول..."
                        savedAccounts.isNotEmpty() -> "إضافة أو اختيار حساب Google"
                        else -> "تسجيل الدخول عبر Google"
                    },
                    enabled = !isLoading,
                    onClick = launchGoogleAccountPicker,
                    leadingContent = {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "Google",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    },
                    modifier = Modifier.testTag("google_sign_in_button")
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    GlassCard(accentBorder = novaColors.error) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = novaColors.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                GlassCard {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = novaColors.purplePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "يجب تسجيل الدخول بحساب Google للوصول إلى جميع خدمات NOVA. يحصل كل حساب جديد على خطة مجانية يومية ويمكن ترقيتها إلى برو أو ألترا من الدعم الفني.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = novaColors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                TextButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.testTag("auth_privacy_policy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PrivacyTip,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = novaColors.purplePrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "سياسة الخصوصية وشروط الاستخدام (+18)",
                        color = novaColors.purplePrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = com.example.domain.NovaAdminConfig.CREATOR_SIGNATURE,
                    style = MaterialTheme.typography.labelMedium,
                    color = novaColors.textTertiary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("auth_creator_signature")
                )
            }
        }
    }

    if (showPrivacyDialog) {
        NovaPrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
fun NovaPrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("سياسة الخصوصية وشروط الاستخدام", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "1. الفئة العمرية (+18): تطبيق NOVA موجه للمستخدمين البالغين (18 عاماً فأكثر) بنبرة احترافية ناضجة وواضحة.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "2. الخصوصية والتخزين: في وضع الضيف، تُحفظ المحادثات والتفضيلات محلياً على جهازك فقط. عند تسجيل الدخول عبر Google، تُزامن بياناتك بأمان إلى حسابك الشخصي في Cloud Firestore دون مشاركة مع أطراف ثالثة.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "3. الأذونات والبطارية: الميكروفون والكاميرا ومشاركة الشاشة وإمكانية الوصول لا تُفعّل إلا بأمرك الصريح وأثناء فتح التطبيق فقط، وتُغلق فوراً عند الخروج للخلفية.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "4. حذف البيانات: يمكنك في أي وقت تصدير بياناتك أو حذف حسابك ومحادثاتك بالكامل من الإعدادات ← الخصوصية والحساب.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("فهمت") }
        }
    )
}
