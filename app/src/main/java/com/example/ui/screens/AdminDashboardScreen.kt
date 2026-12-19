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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.NovaAdminConfig
import com.example.domain.PlatformConfigDoc
import com.example.domain.SubscriptionPlan
import com.example.domain.SubscriptionPolicyEngine
import com.example.domain.SubscriptionStatus
import com.example.domain.SupportCategory
import com.example.domain.SupportStatus
import com.example.domain.SupportTicketDoc
import com.example.domain.UserProfileDoc
import com.example.domain.UserRole
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGradientButton
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaColors

@Composable
fun AdminDashboardScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    val ctrl = viewModel.platformController

    val entitlement by ctrl.entitlement.collectAsStateWithLifecycle()
    val users by ctrl.allUsersForAdmin.collectAsStateWithLifecycle()
    val tickets by ctrl.allTicketsForAdmin.collectAsStateWithLifecycle()
    val summary by ctrl.adminSummary.collectAsStateWithLifecycle()
    val config by ctrl.platformConfig.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val inspectedUserId by ctrl.adminInspectedUserId.collectAsStateWithLifecycle()
    val inspectedConversations by ctrl.adminInspectedConversations.collectAsStateWithLifecycle()
    val contentLoading by ctrl.adminContentLoading.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var userFilter by remember { mutableStateOf("ALL") }
    var ticketFilter by remember { mutableStateOf("ALL") }

    var planDialogUser by remember { mutableStateOf<UserProfileDoc?>(null) }
    var tokenDialogUser by remember { mutableStateOf<UserProfileDoc?>(null) }
    var customTokenInput by remember { mutableStateOf("25000") }
    var replyDialogTicket by remember { mutableStateOf<SupportTicketDoc?>(null) }
    var replyDraft by remember { mutableStateOf("") }
    var replyStatus by remember { mutableStateOf(SupportStatus.RESOLVED) }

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
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "لوحة إدارة المنصة والمسؤول",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "إدارة الحسابات، برو/ألترا، التوكن الإضافي، حجم الداتا والدعم",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(24.dp)
                    )
                }
            }

            if (!entitlement.isAdmin) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassCard(accentBorder = CoralError) {
                        Text(
                            text = "هذه الصفحة مخصصة لحساب المسؤول الأساسي فقط.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CoralError
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "الحساب الحالي: ${viewModel.userEmail ?: "غير محدد"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onBack) { Text("رجوع") }
                    }
                }
                return@Column
            }

            if (!statusBanner.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            TabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("الإدارة", maxLines = 1) },
                    modifier = Modifier.testTag("admin_tab_overview")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("الحسابات (${users.size})", maxLines = 1) },
                    modifier = Modifier.testTag("admin_tab_users")
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = {
                        val openCount = summary.openTicketsCount
                        Text(if (openCount > 0) "الدعم ($openCount)" else "الدعم", maxLines = 1)
                    },
                    modifier = Modifier.testTag("admin_tab_support")
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("الخطط", maxLines = 1) },
                    modifier = Modifier.testTag("admin_tab_config")
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 900.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        // Overview KPIs
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpiTile("إجمالي الحسابات", summary.totalUsers.toString(), "مسؤول: ${summary.adminUsers}", Modifier.weight(1f))
                            AdminKpiTile("حجم الداتا الكلي", SubscriptionPolicyEngine.formatBytesAr(summary.totalDataBytes), "سحابي + محلي مسجل", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpiTile("مجاني / برو / ألترا", "${summary.freeUsers} / ${summary.proUsers} / ${summary.ultraUsers}", "موقوف: ${summary.suspendedUsers}", Modifier.weight(1f))
                            AdminKpiTile("إجمالي الأسئلة", summary.totalRequests.toString(), "التوكن: ${SubscriptionPolicyEngine.formatTokens(summary.totalTokensUsed)}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpiTile("توكن إضافي ممنوح", SubscriptionPolicyEngine.formatTokens(summary.totalBonusTokensGranted), "رصيد نشط للمستخدمين", Modifier.weight(1f))
                            AdminKpiTile("تذاكر الدعم المفتوحة", summary.openTicketsCount.toString(), "الإيميل: ${config.supportEmail}", Modifier.weight(1f))
                        }

                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                            Text("اختصارات الإدارة السريعة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { activeTab = 1 },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("إدارة الحسابات", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { activeTab = 2 },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("رسائل الدعم", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { activeTab = 3 },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("حدود الخطط", maxLines = 1)
                                }
                            }
                        }

                        GlassCard {
                            Text("ملخص الخطط الحالية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("• الخطة المجانية: ${config.freeDailyQuestions} أسئلة/يوم • ${config.freeDailyImages} صورة/يوم • حد داتا ${config.freeMaxDataMb} م.ب", style = MaterialTheme.typography.bodySmall)
                            Text("• خطة برو (PRO): ${if (config.proDailyQuestions <= 0) "غير محدود" else "${config.proDailyQuestions} سؤال/يوم"} • ${config.proDailyImages} صورة/يوم • حد داتا ${config.proMaxDataMb} م.ب", style = MaterialTheme.typography.bodySmall)
                            Text("• خطة ألترا (ULTRA): ${if (config.ultraDailyQuestions <= 0) "غير محدود" else "${config.ultraDailyQuestions} سؤال/يوم"} • ${if (config.ultraDailyImages <= 0) "غير محدود" else "${config.ultraDailyImages} صورة/يوم"} • حد داتا ${config.ultraMaxDataMb} م.ب", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    1 -> {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث بالاسم أو البريد أو المعرّف...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_users_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("ALL" to "الكل", "FREE" to "مجاني", "PRO" to "برو", "ULTRA" to "ألترا", "SUSPENDED" to "موقوف", "ADMIN" to "مسؤول").forEach { (key, label) ->
                                FilterChip(
                                    selected = userFilter == key,
                                    onClick = { userFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }

                        val filtered = users.filter { u ->
                            val matchesSearch = searchQuery.isBlank() ||
                                u.displayName.contains(searchQuery, ignoreCase = true) ||
                                u.email.orEmpty().contains(searchQuery, ignoreCase = true) ||
                                u.userId.contains(searchQuery, ignoreCase = true)
                            val matchesFilter = when (userFilter) {
                                "FREE" -> SubscriptionPlan.fromKey(u.plan) == SubscriptionPlan.FREE
                                "PRO" -> SubscriptionPlan.fromKey(u.plan) == SubscriptionPlan.PRO
                                "ULTRA" -> SubscriptionPlan.fromKey(u.plan) == SubscriptionPlan.ULTRA
                                "SUSPENDED" -> u.suspended
                                "ADMIN" -> SubscriptionPolicyEngine.isUserAdmin(u, u.email)
                                else -> true
                            }
                            matchesSearch && matchesFilter
                        }

                        if (filtered.isEmpty()) {
                            GlassCard {
                                Text("لا توجد حسابات مطابقة للبحث حالياً.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            filtered.forEach { user ->
                                AdminUserCard(
                                    user = user,
                                    onChangePlan = { planDialogUser = user },
                                    onGrantTokens = {
                                        customTokenInput = "25000"
                                        tokenDialogUser = user
                                    },
                                    onResetDaily = { ctrl.resetUserDailyQuestions(user) },
                                    onInspectContent = { ctrl.inspectUserConversations(user.userId) },
                                    onToggleSuspend = { ctrl.toggleUserSuspension(user) },
                                    onToggleRole = { ctrl.toggleUserAdminRole(user) }
                                )
                            }
                        }
                    }

                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("ALL" to "الكل", "OPEN" to "جديد", "IN_REVIEW" to "قيد المراجعة", "RESOLVED" to "تم الحل").forEach { (key, label) ->
                                FilterChip(
                                    selected = ticketFilter == key,
                                    onClick = { ticketFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }

                        val filteredTickets = tickets.filter { t ->
                            ticketFilter == "ALL" || t.status == ticketFilter
                        }
                        if (filteredTickets.isEmpty()) {
                            GlassCard {
                                Text("لا توجد رسائل دعم حالياً.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            filteredTickets.forEach { ticket ->
                                AdminTicketCard(
                                    ticket = ticket,
                                    onReply = {
                                        replyDialogTicket = ticket
                                        replyDraft = ticket.adminReply.orEmpty()
                                        replyStatus = SupportStatus.RESOLVED
                                    },
                                    onEmailReply = {
                                        if (ticket.userEmail.isNotBlank()) {
                                            val uri = SubscriptionPolicyEngine.buildSupportMailtoUri(
                                                targetEmail = ticket.userEmail,
                                                subject = "رد فريق دعم NOVA: ${ticket.subject}",
                                                body = "مرحباً ${ticket.userDisplayName}،\n\nبخصوص رسالتك: ${ticket.subject}\n"
                                            )
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(uri)))
                                            } catch (_: ActivityNotFoundException) {
                                                Toast.makeText(context, "لا يوجد تطبيق بريد على الجهاز.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onMarkResolved = {
                                        ctrl.updateTicketAsAdmin(ticket.id, SupportStatus.RESOLVED, ticket.adminReply)
                                    },
                                    onDelete = { ctrl.deleteTicketAsAdmin(ticket.id) }
                                )
                            }
                        }
                    }

                    3 -> {
                        AdminPlatformConfigTab(
                            config = config,
                            onSave = { updated -> ctrl.savePlatformConfig(updated) }
                        )
                    }
                }

                Text(
                    text = config.creatorSignature.ifBlank { NovaAdminConfig.CREATOR_SIGNATURE },
                    style = MaterialTheme.typography.labelMedium,
                    color = novaColors.textTertiary,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 10.dp)
                )
            }
        }
    }

    // Plan / Renewal Dialog
    planDialogUser?.let { target ->
        AlertDialog(
            onDismissRequest = { planDialogUser = null },
            title = { Text("إدارة اشتراك ${target.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الخطة الحالية: ${SubscriptionPlan.fromKey(target.plan).labelAr} • الانتهاء: ${SubscriptionPolicyEngine.formatExpiryDateAr(target.subscriptionExpiresAtMillis)}", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { ctrl.renewUserPlan(target, SubscriptionPlan.FREE, 0); planDialogUser = null },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تحويل إلى الخطة المجانية (Free)") }
                    Button(
                        onClick = { ctrl.renewUserPlan(target, SubscriptionPlan.PRO, 30); planDialogUser = null },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تفعيل / تجديد برو PRO (+30 يوم)") }
                    OutlinedButton(
                        onClick = { ctrl.renewUserPlan(target, SubscriptionPlan.PRO, 365); planDialogUser = null },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تجديد برو PRO (+سنة كاملة)") }
                    Button(
                        onClick = { ctrl.renewUserPlan(target, SubscriptionPlan.ULTRA, 30); planDialogUser = null },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تفعيل / تجديد ألترا ULTRA (+30 يوم)") }
                    OutlinedButton(
                        onClick = { ctrl.renewUserPlan(target, SubscriptionPlan.ULTRA, 365); planDialogUser = null },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تجديد ألترا ULTRA (+سنة كاملة)") }
                }
            },
            confirmButton = {
                TextButton(onClick = { planDialogUser = null }) { Text("إغلاق") }
            }
        )
    }

    // Grant Bonus Tokens Dialog
    tokenDialogUser?.let { target ->
        AlertDialog(
            onDismissRequest = { tokenDialogUser = null },
            title = { Text("منح توكن إضافي لـ ${target.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الرصيد الإضافي الحالي: ${SubscriptionPolicyEngine.formatTokens(target.bonusTokens)}", style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10_000L to "+10K", 50_000L to "+50K", 200_000L to "+200K").forEach { (amt, lbl) ->
                            OutlinedButton(
                                onClick = { ctrl.grantBonusTokens(target, amt); tokenDialogUser = null },
                                modifier = Modifier.weight(1f)
                            ) { Text(lbl, maxLines = 1) }
                        }
                    }
                    OutlinedTextField(
                        value = customTokenInput,
                        onValueChange = { customTokenInput = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = { Text("أو أدخل عدداً مخصصاً") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = customTokenInput.toLongOrNull() ?: 0L
                        if (amt > 0L) {
                            ctrl.grantBonusTokens(target, amt)
                            tokenDialogUser = null
                        }
                    }
                ) { Text("إضافة التوكن") }
            },
            dismissButton = {
                TextButton(onClick = { tokenDialogUser = null }) { Text("إلغاء") }
            }
        )
    }

    // Inspect User Content Dialog
    if (inspectedUserId != null) {
        val targetId = inspectedUserId!!
        AlertDialog(
            onDismissRequest = { ctrl.clearInspectedUser() },
            title = { Text("محتويات الحساب (${inspectedConversations.size} محادثة)", fontWeight = FontWeight.Bold) },
            text = {
                if (contentLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("جارٍ تحميل المحادثات...")
                    }
                } else if (inspectedConversations.isEmpty()) {
                    Text("لا توجد محادثات سحابية محفوظة لهذا الحساب.")
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        inspectedConversations.forEach { conv ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(conv.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${conv.messageCount} رسالة • ${conv.dialect}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { ctrl.deleteUserConversationAsAdmin(targetId, conv.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المحادثة", tint = CoralError)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { ctrl.clearInspectedUser() }) { Text("إغلاق") }
            }
        )
    }

    // Ticket Reply Dialog
    replyDialogTicket?.let { ticket ->
        AlertDialog(
            onDismissRequest = { replyDialogTicket = null },
            title = { Text("الرد على تذكرة الدعم", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${ticket.userDisplayName}: ${ticket.subject}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SupportStatus.IN_REVIEW, SupportStatus.RESOLVED).forEach { st ->
                            FilterChip(
                                selected = replyStatus == st,
                                onClick = { replyStatus = st },
                                label = { Text(st.labelAr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { if (it.length <= 1500) replyDraft = it },
                        label = { Text("رد الإدارة (يظهر للمستخدم داخل التطبيق)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    ctrl.updateTicketAsAdmin(ticket.id, replyStatus, replyDraft)
                    replyDialogTicket = null
                }) { Text("حفظ الرد") }
            },
            dismissButton = {
                TextButton(onClick = { replyDialogTicket = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun AdminKpiTile(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    LiquidGlassSurface(shape = RoundedCornerShape(18.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AdminUserCard(
    user: UserProfileDoc,
    onChangePlan: () -> Unit,
    onGrantTokens: () -> Unit,
    onResetDaily: () -> Unit,
    onInspectContent: () -> Unit,
    onToggleSuspend: () -> Unit,
    onToggleRole: () -> Unit
) {
    val plan = SubscriptionPlan.fromKey(user.plan)
    val isAdmin = SubscriptionPolicyEngine.isUserAdmin(user, user.email)
    val isPrimaryAdmin = NovaAdminConfig.isBootstrapAdminEmail(user.email)
    val status = if (user.suspended) SubscriptionStatus.SUSPENDED else SubscriptionStatus.fromKey(user.subscriptionStatus)
    val accent = when {
        user.suspended -> CoralError
        isAdmin -> EmeraldLive
        plan == SubscriptionPlan.ULTRA -> EmeraldLive
        plan == SubscriptionPlan.PRO -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    GlassCard(accentBorder = accent.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(user.email ?: user.userId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.16f), border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))) {
                Text(
                    text = if (isAdmin) "مسؤول • بلا حدود ∞" else plan.shortBadgeAr,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isAdmin) {
                "الحالة: نشط (دائم) • الصلاحية: توكن وجميع العمليات بلا حدود ∞"
            } else {
                "الحالة: ${status.labelAr} • الانتهاء: ${SubscriptionPolicyEngine.formatExpiryDateAr(user.subscriptionExpiresAtMillis)}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (isAdmin) {
                "أسئلة اليوم: ${user.requestsToday} / ∞ • الإجمالي: ${user.requestsTotal} • الداتا: ${SubscriptionPolicyEngine.formatBytesAr(user.estimatedDataBytes)}"
            } else {
                "أسئلة اليوم: ${user.requestsToday} • الإجمالي: ${user.requestsTotal} • الداتا: ${SubscriptionPolicyEngine.formatBytesAr(user.estimatedDataBytes)}"
            },
            style = MaterialTheme.typography.labelSmall
        )
        Text(
            text = if (isAdmin) {
                "رصيد التوكن: بلا حدود ∞ • مستخدم: ${SubscriptionPolicyEngine.formatTokens(user.tokensUsedTotal)} • محادثات: ${user.conversationsCount}"
            } else {
                "التوكن المستخدم: ${SubscriptionPolicyEngine.formatTokens(user.tokensUsedTotal)} • توكن إضافي: ${SubscriptionPolicyEngine.formatTokens(user.bonusTokens)} • محادثات: ${user.conversationsCount}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = onChangePlan, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("الاشتراك")
            }
            OutlinedButton(onClick = onGrantTokens, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("توكن +")
            }
            OutlinedButton(onClick = onResetDaily, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("تصفير اليوم")
            }
            OutlinedButton(onClick = onInspectContent, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("المحتوى")
            }
            if (!isPrimaryAdmin) {
                OutlinedButton(onClick = onToggleSuspend, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (user.suspended) EmeraldLive else CoralError)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (user.suspended) "تفعيل" else "إيقاف")
                }
                OutlinedButton(onClick = onToggleRole, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (UserRole.fromKey(user.role) == UserRole.ADMIN) "إزالة الإشراف" else "ترقية لمسؤول")
                }
            }
        }
    }
}

@Composable
private fun AdminTicketCard(
    ticket: SupportTicketDoc,
    onReply: () -> Unit,
    onEmailReply: () -> Unit,
    onMarkResolved: () -> Unit,
    onDelete: () -> Unit
) {
    val status = SupportStatus.fromKey(ticket.status)
    val category = SupportCategory.fromKey(ticket.category)
    GlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${ticket.userDisplayName} (${SubscriptionPlan.fromKey(ticket.userPlan).shortBadgeAr})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Text("${ticket.userEmail} • ${category.labelAr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(status.labelAr, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (status == SupportStatus.RESOLVED) EmeraldLive else MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(ticket.subject, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        Text(ticket.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!ticket.adminReply.isNullOrBlank()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Text("الرد المحفوظ: ${ticket.adminReply}", style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onReply, modifier = Modifier.heightIn(min = 48.dp)) { Text("رد وتحديث") }
            if (ticket.userEmail.isNotBlank()) {
                OutlinedButton(onClick = onEmailReply, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("رد بالإيميل")
                }
            }
            if (status != SupportStatus.RESOLVED) {
                OutlinedButton(onClick = onMarkResolved, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تم الحل")
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف التذكرة", tint = CoralError)
            }
        }
    }
}

@Composable
private fun AdminPlatformConfigTab(
    config: PlatformConfigDoc,
    onSave: (PlatformConfigDoc) -> Unit
) {
    var supportEmail by remember(config) { mutableStateOf(config.supportEmail) }
    var signature by remember(config) { mutableStateOf(config.creatorSignature) }
    var freeDaily by remember(config) { mutableStateOf(config.freeDailyQuestions.toString()) }
    var freeImgs by remember(config) { mutableStateOf(config.freeDailyImages.toString()) }
    var freeDataMb by remember(config) { mutableStateOf(config.freeMaxDataMb.toString()) }
    var proDaily by remember(config) { mutableStateOf(config.proDailyQuestions.toString()) }
    var proImgs by remember(config) { mutableStateOf(config.proDailyImages.toString()) }
    var proDataMb by remember(config) { mutableStateOf(config.proMaxDataMb.toString()) }
    var ultraDaily by remember(config) { mutableStateOf(config.ultraDailyQuestions.toString()) }
    var ultraImgs by remember(config) { mutableStateOf(config.ultraDailyImages.toString()) }
    var ultraDataMb by remember(config) { mutableStateOf(config.ultraMaxDataMb.toString()) }
    var maintenanceMsg by remember(config) { mutableStateOf(config.maintenanceMessage) }

    GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
        Text("إعدادات الدعم والتوقيع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = supportEmail,
            onValueChange = { supportEmail = it },
            label = { Text("الإيميل الشخصي لاستقبال رسائل الدعم والملاحظات") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_support_email_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = signature,
            onValueChange = { if (it.length <= 100) signature = it },
            label = { Text("توقيع البرنامج") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_signature_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = maintenanceMsg,
            onValueChange = { if (it.length <= 300) maintenanceMsg = it },
            label = { Text("رسالة إشعار/صيانة عامة (اختياري)") },
            modifier = Modifier.fillMaxWidth()
        )
    }

    GlassCard {
        Text("حدود الخطة المجانية (Free)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("أسئلة/يوم", freeDaily, { freeDaily = it }, Modifier.weight(1f))
            NumField("صور/يوم", freeImgs, { freeImgs = it }, Modifier.weight(1f))
            NumField("داتا MB", freeDataMb, { freeDataMb = it }, Modifier.weight(1f))
        }
    }

    GlassCard {
        Text("حدود خطة برو (PRO) — ضع 0 لغير محدود", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("أسئلة/يوم", proDaily, { proDaily = it }, Modifier.weight(1f))
            NumField("صور/يوم", proImgs, { proImgs = it }, Modifier.weight(1f))
            NumField("داتا MB", proDataMb, { proDataMb = it }, Modifier.weight(1f))
        }
    }

    GlassCard {
        Text("حدود خطة ألترا (ULTRA) — ضع 0 لغير محدود", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("أسئلة/يوم", ultraDaily, { ultraDaily = it }, Modifier.weight(1f))
            NumField("صور/يوم", ultraImgs, { ultraImgs = it }, Modifier.weight(1f))
            NumField("داتا MB", ultraDataMb, { ultraDataMb = it }, Modifier.weight(1f))
        }
    }

    NovaGradientButton(
        text = "حفظ إعدادات المنصة والخطط في السحابة",
        onClick = {
            onSave(
                config.copy(
                    supportEmail = supportEmail.trim(),
                    creatorSignature = signature.trim().ifBlank { NovaAdminConfig.CREATOR_SIGNATURE },
                    maintenanceMessage = maintenanceMsg.trim(),
                    freeDailyQuestions = freeDaily.toLongOrNull() ?: 5L,
                    freeDailyImages = freeImgs.toLongOrNull() ?: 1L,
                    freeMaxDataMb = (freeDataMb.toLongOrNull() ?: 5L).coerceAtLeast(1L),
                    proDailyQuestions = proDaily.toLongOrNull() ?: 100L,
                    proDailyImages = proImgs.toLongOrNull() ?: 25L,
                    proMaxDataMb = (proDataMb.toLongOrNull() ?: 100L).coerceAtLeast(1L),
                    ultraDailyQuestions = ultraDaily.toLongOrNull() ?: 0L,
                    ultraDailyImages = ultraImgs.toLongOrNull() ?: 0L,
                    ultraMaxDataMb = (ultraDataMb.toLongOrNull() ?: 1024L).coerceAtLeast(1L)
                )
            )
        },
        leadingContent = {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        },
        modifier = Modifier.testTag("admin_save_config_button")
    )
}

@Composable
private fun NumField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter { ch -> ch.isDigit() }.take(7)) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}
