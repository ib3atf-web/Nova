package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Plagiarism
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ConversationDoc
import com.example.domain.NovaAdminConfig
import com.example.domain.NovaSettingsState
import com.example.domain.UiState
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.VelvetCrimson

@Composable
fun NovaDrawerContent(
    settings: NovaSettingsState,
    activeConversationId: String,
    conversationsState: UiState<List<ConversationDoc>>,
    isCloudAuthenticated: Boolean,
    userEmail: String?,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onRenameConversation: ((String, String) -> Unit)? = null,
    onOpenVoiceStudio: () -> Unit,
    onOpenPersonality: () -> Unit,
    onOpenHistoryMemory: () -> Unit,
    onOpenImageStudio: (() -> Unit)? = null,
    onOpenLogoStudio: (() -> Unit)? = null,
    onOpenGallery: (() -> Unit)? = null,
    onOpenWebsiteBuilder: (() -> Unit)? = null,
    onOpenCodingWorkspace: (() -> Unit)? = null,
    onOpenProjects: (() -> Unit)? = null,
    onOpenSearchResearch: (() -> Unit)? = null,
    onOpenDocumentStudio: (() -> Unit)? = null,
    onOpenFileAnalyzer: (() -> Unit)? = null,
    onOpenUsageDashboard: (() -> Unit)? = null,
    onOpenVerificationLab: (() -> Unit)? = null,
    onOpenDiagnostics: () -> Unit,
    onOpenAfterDark: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccountSwitcher: (() -> Unit)? = null,
    isAdmin: Boolean = false,
    planBadge: String? = null,
    onOpenAdminDashboard: (() -> Unit)? = null,
    onOpenSupport: (() -> Unit)? = null
) {
    val accents = LocalNovaAccents.current
    val novaColors = LocalNovaColors.current
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ConversationDoc?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    ModalDrawerSheet(
        drawerContainerColor = novaColors.backgroundSecondary,
        drawerContentColor = novaColors.textPrimary,
        modifier = Modifier
            .width(316.dp)
            .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(novaColors.backgroundSecondary)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NovaAvatarBadge(size = 34.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "NOVA",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (onOpenAccountSwitcher != null) {
                    IconButton(
                        onClick = onOpenAccountSwitcher,
                        modifier = Modifier.testTag("drawer_header_account_switcher_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "تبديل المستخدم أو إضافة حساب",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            NovaGradientButton(
                text = "محادثة جديدة",
                onClick = onNewChat,
                leadingContent = {
                    Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                },
                modifier = Modifier.testTag("drawer_new_chat_button")
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("البحث في المحادثات...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_search_input")
            )

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onOpenImageStudio != null || onOpenLogoStudio != null || onOpenGallery != null) {
                    item { DrawerSectionHeader("الإبداع والوسائط") }
                    if (onOpenImageStudio != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.AutoFixHigh,
                                label = "استوديو الصور والتعديل",
                                onClick = onOpenImageStudio
                            )
                        }
                    }
                    if (onOpenLogoStudio != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.Brush,
                                label = "تصميم الشعارات والهوية",
                                onClick = onOpenLogoStudio
                            )
                        }
                    }
                    if (onOpenGallery != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.Collections,
                                label = "معرض الصور والشعارات",
                                onClick = onOpenGallery
                            )
                        }
                    }
                }

                if (onOpenWebsiteBuilder != null || onOpenCodingWorkspace != null || onOpenProjects != null) {
                    item { DrawerSectionHeader("الويب والبرمجة") }
                    if (onOpenWebsiteBuilder != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.Language,
                                label = "إنشاء المواقع (Web Builder)",
                                onClick = onOpenWebsiteBuilder
                            )
                        }
                    }
                    if (onOpenCodingWorkspace != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.Code,
                                label = "بيئة البرمجة والأكواد",
                                onClick = onOpenCodingWorkspace
                            )
                        }
                    }
                    if (onOpenProjects != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.FolderOpen,
                                label = "المشاريع المحفوظة",
                                onClick = onOpenProjects
                            )
                        }
                    }
                }

                if (onOpenSearchResearch != null || onOpenDocumentStudio != null || onOpenFileAnalyzer != null) {
                    item { DrawerSectionHeader("البحث والمستندات") }
                    if (onOpenSearchResearch != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.TravelExplore,
                                label = "البحث والمقارنة الموثقة",
                                onClick = onOpenSearchResearch
                            )
                        }
                    }
                    if (onOpenDocumentStudio != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.Description,
                                label = "استوديو المستندات (PDF / Office)",
                                onClick = onOpenDocumentStudio
                            )
                        }
                    }
                    if (onOpenFileAnalyzer != null) {
                        item {
                            DrawerQuickRow(
                                icon = Icons.Filled.Plagiarism,
                                label = "تحليل ومقارنة الملفات والفيديو",
                                onClick = onOpenFileAnalyzer
                            )
                        }
                    }
                }

                item { DrawerSectionHeader("الصوت والنظام") }
                item {
                    DrawerQuickRow(
                        icon = Icons.Filled.RecordVoiceOver,
                        label = "استوديو الصوت (${settings.voice.displayNameAr})",
                        onClick = onOpenVoiceStudio
                    )
                }
                item {
                    DrawerQuickRow(
                        icon = Icons.Filled.Face,
                        label = "شخصية NOVA (${settings.personality.labelAr})",
                        onClick = onOpenPersonality
                    )
                }
                item {
                    DrawerQuickRow(
                        icon = Icons.Filled.Psychology,
                        label = "الذاكرة والتذكيرات",
                        onClick = onOpenHistoryMemory
                    )
                }
                if (onOpenUsageDashboard != null) {
                    item {
                        DrawerQuickRow(
                            icon = Icons.Filled.Analytics,
                            label = "إدارة الاستخدام والتكلفة",
                            onClick = onOpenUsageDashboard
                        )
                    }
                }
                if (onOpenVerificationLab != null) {
                    item {
                        DrawerQuickRow(
                            icon = Icons.Filled.VerifiedUser,
                            label = "مختبر التحقق والاختبار",
                            onClick = onOpenVerificationLab
                        )
                    }
                }
                item {
                    DrawerQuickRow(
                        icon = Icons.Filled.Build,
                        label = "تشخيص النظام",
                        onClick = onOpenDiagnostics
                    )
                }
                item {
                    DrawerQuickRow(
                        icon = Icons.Filled.Info,
                        label = "حول NOVA",
                        onClick = onOpenAbout
                    )
                }
                if (isAdmin && onOpenAdminDashboard != null) {
                    item {
                        DrawerQuickRow(
                            icon = Icons.Filled.AdminPanelSettings,
                            label = "لوحة إدارة المنصة والمسؤول",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenAdminDashboard
                        )
                    }
                }
                if (onOpenSupport != null) {
                    item {
                        DrawerQuickRow(
                            icon = Icons.Filled.SupportAgent,
                            label = "الدعم الفني والملاحظات",
                            onClick = onOpenSupport
                        )
                    }
                }
                if (onOpenAccountSwitcher != null) {
                    item {
                        DrawerQuickRow(
                            icon = Icons.Filled.SwapHoriz,
                            label = "تبديل الحسابات والمزامنة السحابية",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenAccountSwitcher
                        )
                    }
                }
                if (settings.afterDarkEnabled && settings.ageVerified) {
                    item {
                        DrawerQuickRow(
                            icon = Icons.Filled.NightlightRound,
                            label = "الوضع الليلي الخاص (+18)",
                            tint = VelvetCrimson,
                            onClick = onOpenAfterDark
                        )
                    }
                }

                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = accents.glassBorder
                    )
                    Text(
                        text = "المحادثات السابقة",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                when (conversationsState) {
                    is UiState.Success -> {
                        val list = if (searchQuery.isBlank()) {
                            conversationsState.data
                        } else {
                            conversationsState.data.filter {
                                it.title.contains(searchQuery, ignoreCase = true) ||
                                    it.lastMessagePreview.contains(searchQuery, ignoreCase = true)
                            }
                        }
                        if (list.isEmpty()) {
                            item {
                                Text(
                                    text = "لا توجد محادثات محفوظة بعد",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { conv ->
                                val selected = conv.id == activeConversationId
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            else Color.Transparent
                                        )
                                        .clickable { onSelectConversation(conv.id) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (onRenameConversation != null) {
                                        IconButton(
                                            onClick = {
                                                renameTarget = conv
                                                renameDraft = conv.title
                                            },
                                            modifier = Modifier.testTag("drawer_rename_conv_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "تغيير اسم المحادثة",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteConversation(conv.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "حذف المحادثة",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = accents.glassBorder
            )

            val footerShape = RoundedCornerShape(18.dp)
            LiquidGlassSurface(
                shape = footerShape,
                elevated = true,
                accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(footerShape)
                    .clickable(onClick = onOpenSettings)
                    .testTag("drawer_settings_footer")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = settings.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!planBadge.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = planBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = userEmail ?: "حساب Google",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onOpenAccountSwitcher != null) {
                        IconButton(
                            onClick = onOpenAccountSwitcher,
                            modifier = Modifier.testTag("drawer_account_switcher_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "تبديل الحساب",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "الإعدادات",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = NovaAdminConfig.CREATOR_SIGNATURE,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("تغيير اسم المحادثة", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("اسم المحادثة") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_conversation_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = renameDraft.trim()
                        if (clean.isNotBlank()) {
                            onRenameConversation?.invoke(target.id, clean)
                            renameTarget = null
                        }
                    },
                    enabled = renameDraft.isNotBlank()
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun DrawerSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun DrawerQuickRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
