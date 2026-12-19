package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.NovaAdminConfig
import com.example.domain.SubscriptionPolicyEngine
import com.example.domain.SupportCategory
import com.example.domain.SupportStatus
import com.example.domain.SupportTicketDoc
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGradientButton
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaColors

@Composable
fun SupportScreen(
    viewModel: NovaViewModel,
    initialCategory: SupportCategory = SupportCategory.FEEDBACK,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val novaColors = LocalNovaColors.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val config by viewModel.platformController.platformConfig.collectAsStateWithLifecycle()
    val entitlement by viewModel.platformController.entitlement.collectAsStateWithLifecycle()
    val myTickets by viewModel.platformController.myTickets.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    val targetEmail = config.supportEmail.ifBlank { NovaAdminConfig.DEFAULT_SUPPORT_EMAIL }

    val launchEmailClient: (String, String) -> Unit = { emailSubj, emailBody ->
        val fullBody = buildString {
            append(emailBody.trim())
            append("\n\n---\n")
            append("الاسم: ${settings.displayName}\n")
            append("البريد: ${viewModel.userEmail.orEmpty()}\n")
            append("معرّف الحساب: ${viewModel.userId}\n")
            append("الخطة الحالية: ${entitlement.effectivePlan.shortBadgeAr}")
        }
        val uriStr = SubscriptionPolicyEngine.buildSupportMailtoUri(
            targetEmail = targetEmail,
            subject = "[NOVA • ${selectedCategory.labelAr}] $emailSubj",
            body = fullBody
        )
        try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(uriStr))
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            clipboard.setText(AnnotatedString(targetEmail))
            Toast.makeText(context, "لا يوجد تطبيق بريد، تم نسخ الإيميل: $targetEmail", Toast.LENGTH_LONG).show()
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("support_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الدعم الفني والملاحظات",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "إرسال ملاحظات، مشاكل تقنية، أو طلب ترقية الاشتراك",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Current Subscription Summary
                GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (entitlement.isAdmin) {
                                        "حساب مسؤول • توكن وأسئلة بلا حدود ∞"
                                    } else {
                                        "خطتك الحالية: ${entitlement.effectivePlan.labelAr}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (entitlement.isAdmin) {
                                        "جميع العمليات والأدوات متاحة بالكامل"
                                    } else if (entitlement.hasUnlimitedQuestions) {
                                        "أسئلة يومية غير محدودة • توكن إضافي: ${entitlement.formattedBonusTokens}"
                                    } else {
                                        "أسئلة اليوم: ${entitlement.dailyQuestionsUsed} / ${entitlement.dailyQuestionsLimit} • توكن إضافي: ${entitlement.formattedBonusTokens}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = entitlement.formattedDataSize,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Direct Email Card
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "بريد التواصل المعتمد من الإدارة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = targetEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(targetEmail))
                                Toast.makeText(context, "تم نسخ البريد الإلكتروني", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("support_copy_email_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الإيميل")
                        }
                    }
                }

                // Form Card
                GlassCard {
                    Text(
                        text = "أرسل رسالة أو ملاحظة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.labelAr) },
                                modifier = Modifier.testTag("support_cat_${cat.apiKey}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = subject,
                        onValueChange = { if (it.length <= 120) subject = it },
                        label = { Text("عنوان الرسالة") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_subject_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = message,
                        onValueChange = { if (it.length <= 2000) message = it },
                        label = { Text("اكتب تفاصيل مشكلتك أو طلبك أو ملاحظتك...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_message_input")
                    )

                    if (feedbackBanner != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (feedbackIsError) novaColors.error.copy(alpha = 0.14f) else EmeraldLive.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackBanner!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (feedbackIsError) novaColors.error else EmeraldLive,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    NovaGradientButton(
                        text = if (isSending) "جارٍ الإرسال..." else "حفظ وإرسال إلى لوحة الإدارة",
                        enabled = !isSending && subject.isNotBlank() && message.isNotBlank(),
                        onClick = {
                            isSending = true
                            feedbackBanner = null
                            val sub = subject.trim()
                            val msg = message.trim()
                            viewModel.platformController.submitSupportTicket(
                                displayName = settings.displayName,
                                category = selectedCategory,
                                subject = sub,
                                message = msg
                            ) { res ->
                                isSending = false
                                if (res.isSuccess) {
                                    feedbackIsError = false
                                    feedbackBanner = "تم استلام رسالتك وحفظها في نظام الدعم (#${res.getOrNull()?.takeLast(6)}). يمكنك أيضاً إرسال نسخة مباشرة بالبريد أدناه."
                                    subject = ""
                                    message = ""
                                } else {
                                    feedbackIsError = true
                                    feedbackBanner = res.exceptionOrNull()?.localizedMessage ?: "تعذّر إرسال الرسالة."
                                }
                            }
                        },
                        leadingContent = {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        },
                        modifier = Modifier.testTag("support_submit_button")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            val sub = subject.ifBlank { selectedCategory.labelAr }
                            val msg = message.ifBlank { "مرحباً، أود التواصل بخصوص حسابي في تطبيق NOVA." }
                            launchEmailClient(sub, msg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("support_send_email_button")
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("إرسال مباشر إلى البريد الإلكتروني ($targetEmail)")
                    }
                }

                // My Tickets History
                if (myTickets.isNotEmpty()) {
                    Text(
                        text = "رسائلك السابقة وردود الإدارة (${myTickets.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    myTickets.forEach { ticket ->
                        UserTicketCard(ticket = ticket)
                    }
                }

                Text(
                    text = config.creatorSignature.ifBlank { NovaAdminConfig.CREATOR_SIGNATURE },
                    style = MaterialTheme.typography.labelMedium,
                    color = novaColors.textTertiary,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun UserTicketCard(ticket: SupportTicketDoc) {
    val novaColors = LocalNovaColors.current
    val status = SupportStatus.fromKey(ticket.status)
    val category = SupportCategory.fromKey(ticket.category)
    val statusColor = when (status) {
        SupportStatus.OPEN -> MaterialTheme.colorScheme.primary
        SupportStatus.IN_REVIEW -> novaColors.warning
        SupportStatus.RESOLVED -> EmeraldLive
    }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = category.labelAr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = statusColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = status.labelAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = ticket.subject,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = ticket.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!ticket.adminReply.isNullOrBlank()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(
                text = "رد الإدارة:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldLive
            )
            Text(
                text = ticket.adminReply,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
