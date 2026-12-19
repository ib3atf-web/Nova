package com.example.ui.screens

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ConversationDoc
import com.example.domain.MemoryCategory
import com.example.domain.MemoryDoc
import com.example.domain.ReminderDoc
import com.example.domain.RepeatRule
import com.example.domain.UiState
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaNeonBrainArt
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.LocalNovaAccents
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryMemoryScreen(
    viewModel: NovaViewModel,
    initialTab: Int = 0,
    onOpenConversation: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var memoryFilterMode by remember { mutableIntStateOf(0) } // 0 = all, 1 = favorites, 2 = notes

    var renameTarget by remember { mutableStateOf<ConversationDoc?>(null) }
    var renameText by remember { mutableStateOf("") }

    var showMemoryDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryDoc?>(null) }
    var memoryContentInput by remember { mutableStateOf("") }
    var memoryCategoryInput by remember { mutableStateOf(MemoryCategory.FACT) }
    var showClearMemoriesConfirm by remember { mutableStateOf(false) }
    var showClearConversationsConfirm by remember { mutableStateOf(false) }

    var showReminderDialog by remember { mutableStateOf(false) }
    var reminderTitleInput by remember { mutableStateOf("") }
    var reminderNotesInput by remember { mutableStateOf("") }
    var reminderDelayMinutes by remember { mutableLongStateOf(30L) }
    var reminderRepeat by remember { mutableStateOf(RepeatRule.NONE) }

    val screenTitle = when (selectedTab) {
        0 -> "المحادثات السابقة"
        1 -> "الذاكرة"
        else -> "التذكيرات"
    }
    val screenTrailingIcon = when (selectedTab) {
        0 -> Icons.Filled.History
        1 -> Icons.Filled.Psychology
        else -> Icons.Filled.EventAvailable
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            topBar = {
                TopAppBar(
                    title = { Text(screenTitle, fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    actions = {
                        Icon(
                            imageVector = screenTrailingIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                    }
                )
            },
            floatingActionButton = {
                if (selectedTab != 0) {
                    FloatingActionButton(
                        onClick = {
                            if (selectedTab == 1) {
                                editingMemory = null
                                memoryContentInput = ""
                                memoryCategoryInput = MemoryCategory.FACT
                                showMemoryDialog = true
                            } else {
                                reminderTitleInput = ""
                                reminderNotesInput = ""
                                reminderDelayMinutes = 30L
                                reminderRepeat = RepeatRule.NONE
                                showReminderDialog = true
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("history_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة جديدة")
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("المحادثات") },
                        modifier = Modifier.testTag("tab_conversations")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("الذاكرة (${memories.size})") },
                        modifier = Modifier.testTag("tab_memory")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("التذكيرات (${reminders.count { !it.completed }})") },
                        modifier = Modifier.testTag("tab_reminders")
                    )
                }

                when (selectedTab) {
                    0 -> ConversationsTab(
                        state = conversationsState,
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        onOpen = onOpenConversation,
                        onRename = { conv ->
                            renameTarget = conv
                            renameText = conv.title
                        },
                        onDelete = { viewModel.deleteConversation(it.id) },
                        onStartNew = {
                            viewModel.startNewConversation()
                            onOpenConversation(viewModel.activeConversationId.value)
                        },
                        onClearAll = { showClearConversationsConfirm = true }
                    )

                    1 -> MemoryTab(
                        memoryEnabled = settings.memoryEnabled,
                        memories = memories,
                        filterMode = memoryFilterMode,
                        onFilterModeChange = { memoryFilterMode = it },
                        onOpenConversations = { selectedTab = 0 },
                        onToggleMemory = { enabled ->
                            viewModel.updateSettings { it.copy(memoryEnabled = enabled) }
                        },
                        onAddMemory = {
                            editingMemory = null
                            memoryContentInput = ""
                            memoryCategoryInput = MemoryCategory.PREFERENCE
                            showMemoryDialog = true
                        },
                        onEdit = { item ->
                            editingMemory = item
                            memoryContentInput = item.content
                            memoryCategoryInput = MemoryCategory.fromKey(item.category)
                            showMemoryDialog = true
                        },
                        onDelete = { viewModel.deleteMemoryItem(it.id) },
                        onClearAll = { showClearMemoriesConfirm = true }
                    )

                    2 -> RemindersTab(
                        reminders = reminders,
                        onToggleDone = { viewModel.toggleReminderCompleted(it) },
                        onDelete = { viewModel.deleteReminder(it.id) },
                        onExportCalendar = { item ->
                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                data = CalendarContract.Events.CONTENT_URI
                                putExtra(CalendarContract.Events.TITLE, item.title)
                                putExtra(CalendarContract.Events.DESCRIPTION, item.notes ?: "تذكير من NOVA")
                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, item.dueAtMillis)
                                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, item.dueAtMillis + 30 * 60_000L)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("إعادة تسمية المحادثة") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("اسم المحادثة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameConversation(target.id, renameText)
                    renameTarget = null
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("إلغاء") }
            }
        )
    }

    if (showMemoryDialog) {
        AlertDialog(
            onDismissRequest = { showMemoryDialog = false },
            title = { Text(if (editingMemory == null) "إضافة للذاكرة" else "تعديل المعلومة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            MemoryCategory.PREFERENCE,
                            MemoryCategory.INTEREST,
                            MemoryCategory.PROJECT,
                            MemoryCategory.FACT
                        ).forEach { cat ->
                            FilterChip(
                                selected = memoryCategoryInput == cat,
                                onClick = { memoryCategoryInput = cat },
                                label = { Text(cat.labelAr, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = memoryContentInput,
                        onValueChange = { memoryContentInput = it },
                        label = { Text("المعلومة أو التفضيل") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveMemoryItem(memoryCategoryInput, memoryContentInput, editingMemory?.id)
                        showMemoryDialog = false
                    },
                    enabled = memoryContentInput.isNotBlank()
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showMemoryDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showClearMemoriesConfirm) {
        AlertDialog(
            onDismissRequest = { showClearMemoriesConfirm = false },
            title = { Text("مسح الذاكرة بالكامل؟") },
            text = { Text("سيتم حذف جميع المعلومات والتفضيلات المحفوظة لدى NOVA بشكل دائم.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllMemories()
                        showClearMemoriesConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("نعم، امسح الكل") }
            },
            dismissButton = {
                TextButton(onClick = { showClearMemoriesConfirm = false }) { Text("تراجع") }
            }
        )
    }

    if (showClearConversationsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConversationsConfirm = false },
            title = { Text("مسح جميع المحادثات؟") },
            text = { Text("سيتم حذف سجل المحادثات السابقة نهائياً من الجهاز والسحابة.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllConversations()
                        showClearConversationsConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("مسح الكل") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConversationsConfirm = false }) { Text("إلغاء") }
            }
        )
    }

    if (showReminderDialog) {
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("تذكير جديد من NOVA") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = reminderTitleInput,
                        onValueChange = { reminderTitleInput = it },
                        label = { Text("عنوان التذكير") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reminderNotesInput,
                        onValueChange = { reminderNotesInput = it },
                        label = { Text("ملاحظات إضافية (اختياري)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("بعد كم دقيقة؟", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5L to "5 د", 30L to "30 د", 60L to "ساعة", 1440L to "غداً").forEach { (mins, lbl) ->
                            FilterChip(
                                selected = reminderDelayMinutes == mins,
                                onClick = { reminderDelayMinutes = mins },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RepeatRule.entries.forEach { rule ->
                            FilterChip(
                                selected = reminderRepeat == rule,
                                onClick = { reminderRepeat = rule },
                                label = { Text(rule.labelAr, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addReminderFromUi(
                            title = reminderTitleInput.trim(),
                            notes = reminderNotesInput.trim().ifBlank { null },
                            delayMinutes = reminderDelayMinutes,
                            repeatRule = reminderRepeat
                        )
                        showReminderDialog = false
                    },
                    enabled = reminderTitleInput.isNotBlank()
                ) { Text("جدولة التذكير") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ConversationsTab(
    state: UiState<List<ConversationDoc>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpen: (String) -> Unit,
    onRename: (ConversationDoc) -> Unit,
    onDelete: (ConversationDoc) -> Unit,
    onStartNew: () -> Unit,
    onClearAll: () -> Unit
) {
    val accents = LocalNovaAccents.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("البحث في المحادثات...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = accents.glassSurface,
                unfocusedContainerColor = accents.glassSurface,
                focusedBorderColor = LavenderGlow,
                unfocusedBorderColor = accents.glassBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("conversations_search_input")
        )
        Spacer(modifier = Modifier.height(12.dp))

        when (state) {
            is UiState.Loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = remember(state.data, searchQuery) {
                    if (searchQuery.isBlank()) state.data
                    else state.data.filter {
                        it.title.contains(searchQuery, ignoreCase = true) ||
                            it.lastMessagePreview.contains(searchQuery, ignoreCase = true)
                    }
                }
                if (filtered.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("لا توجد محادثات محفوظة مطابقة بعد.")
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = onStartNew, modifier = Modifier.fillMaxWidth()) {
                            Text("بدء محادثة جديدة")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            var menuExpanded by remember { mutableStateOf(false) }
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = accents.glassSurface,
                                border = BorderStroke(1.dp, accents.glassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpen(conv.id) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                                contentDescription = null,
                                                tint = LavenderGlow,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${conv.messageCount} رسالة • ${conv.lastMessagePreview.ifBlank { "محادثة صوتية" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Box {
                                        IconButton(onClick = { menuExpanded = true }) {
                                            Icon(Icons.Filled.MoreVert, contentDescription = "خيارات المحادثة")
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("فتح المحادثة") },
                                                onClick = {
                                                    menuExpanded = false
                                                    onOpen(conv.id)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("إعادة تسمية") },
                                                onClick = {
                                                    menuExpanded = false
                                                    onRename(conv)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onDelete(conv)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, accents.glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = onClearAll)
                            .testTag("clear_all_conversations_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = LavenderGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "مسح الكل",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryTab(
    memoryEnabled: Boolean,
    memories: List<MemoryDoc>,
    filterMode: Int,
    onFilterModeChange: (Int) -> Unit,
    onOpenConversations: () -> Unit,
    onToggleMemory: (Boolean) -> Unit,
    onAddMemory: () -> Unit,
    onEdit: (MemoryDoc) -> Unit,
    onDelete: (MemoryDoc) -> Unit,
    onClearAll: () -> Unit
) {
    val accents = LocalNovaAccents.current
    val filteredMemories = remember(memories, filterMode) {
        when (filterMode) {
            1 -> memories.filter {
                it.category == MemoryCategory.PREFERENCE.apiKey ||
                    it.category == MemoryCategory.INTEREST.apiKey
            }
            2 -> memories.filter {
                it.category != MemoryCategory.PREFERENCE.apiKey &&
                    it.category != MemoryCategory.INTEREST.apiKey
            }
            else -> memories
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 84.dp)
        ) {
            // Reference Panel 5: Glowing Brain Hero + Caption + 3 Signature Category Cards
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NovaNeonBrainArt(size = 138.dp)
                    Text(
                        text = "معلومات NOVA المحفوظة",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "لتجربة أكثر تخصيصاً",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            item {
                MemoryCategoryCard(
                    icon = Icons.Filled.Star,
                    title = "المفضلات",
                    subtitle = "اهتماماتك وتفضيلاتك (${memories.count { it.category == MemoryCategory.PREFERENCE.apiKey || it.category == MemoryCategory.INTEREST.apiKey }})",
                    selected = filterMode == 1,
                    onClick = { onFilterModeChange(if (filterMode == 1) 0 else 1) }
                )
            }
            item {
                MemoryCategoryCard(
                    icon = Icons.Filled.Description,
                    title = "الملاحظات",
                    subtitle = "ملاحظاتك الشخصية (${memories.count { it.category != MemoryCategory.PREFERENCE.apiKey && it.category != MemoryCategory.INTEREST.apiKey }})",
                    selected = filterMode == 2,
                    onClick = { onFilterModeChange(if (filterMode == 2) 0 else 2) }
                )
            }
            item {
                MemoryCategoryCard(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = "سجل المحادثات",
                    subtitle = "محادثاتك السابقة",
                    selected = false,
                    onClick = onOpenConversations
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حفظ الذكريات تلقائياً", fontWeight = FontWeight.Bold)
                            Text(
                                text = "تحفظ NOVA تفضيلاتك الحقيقية فقط لتخصيص ردودها",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = memoryEnabled,
                            onCheckedChange = onToggleMemory,
                            modifier = Modifier.testTag("memory_enabled_switch")
                        )
                    }
                }
            }

            if (filteredMemories.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("لا توجد عناصر محفوظة في هذا القسم بعد.")
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = onAddMemory, modifier = Modifier.fillMaxWidth()) {
                            Text("إضافة معلومة جديدة للذاكرة")
                        }
                    }
                }
            } else {
                items(filteredMemories, key = { it.id }) { mem ->
                    val cat = MemoryCategory.fromKey(mem.category)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.labelAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LavenderGlow
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = mem.content, style = MaterialTheme.typography.bodyLarge)
                            }
                            Row {
                                IconButton(onClick = { onEdit(mem) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                                }
                                IconButton(onClick = { onDelete(mem) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (memories.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, accents.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .height(50.dp)
                    .clickable(onClick = onClearAll)
                    .testTag("clear_memories_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = LavenderGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "إدارة الذاكرة (مسح الكل)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalNovaAccents.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else accents.glassSurface,
        border = BorderStroke(1.dp, if (selected) LavenderGlow else accents.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = LavenderGlow, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RemindersTab(
    reminders: List<ReminderDoc>,
    onToggleDone: (ReminderDoc) -> Unit,
    onDelete: (ReminderDoc) -> Unit,
    onExportCalendar: (ReminderDoc) -> Unit
) {
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    if (reminders.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("لا توجد تذكيرات مجدولة. اضغط + أو اطلب من NOVA: 'ذكريني بعد نص ساعة'.")
                }
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        items(reminders, key = { it.id }) { item ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = { onToggleDone(item) }) {
                        Icon(
                            imageVector = if (item.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = "تبديل الإنجاز",
                            tint = if (item.completed) EmeraldLive else MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (!item.notes.isNullOrBlank()) {
                            Text(
                                text = item.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${formatter.format(Date(item.dueAtMillis))} • ${RepeatRule.fromKey(item.repeatRule).labelAr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = { onExportCalendar(item) }) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = "إضافة للتقويم")
                    }
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف")
                    }
                }
            }
        }
    }
}
