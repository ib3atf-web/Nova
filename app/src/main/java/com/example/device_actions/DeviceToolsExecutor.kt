package com.example.device_actions

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.domain.ChatArtifact
import com.example.domain.PendingDeviceAction
import com.example.domain.RepeatRule
import com.example.domain.SearchSource
import com.example.notifications.NotificationBridge
import com.example.notifications.ReminderScheduler
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.search.WebSearchService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

object AccessibilityBridge {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _lastWindowSummary = MutableStateFlow("")
    val lastWindowSummary: StateFlow<String> = _lastWindowSummary.asStateFlow()

    @Volatile
    private var activeService: NovaAccessibilityService? = null

    fun attach(service: NovaAccessibilityService) {
        activeService = service
        _connected.value = true
    }

    fun detach(service: NovaAccessibilityService) {
        if (activeService === service) {
            activeService = null
        }
        _connected.value = false
    }

    fun setConnected(value: Boolean) {
        _connected.value = value
    }

    fun updateSummary(summary: String) {
        _lastWindowSummary.value = summary
    }

    fun performGlobal(action: Int): Boolean {
        val svc = activeService ?: return false
        return svc.performGlobalAction(action)
    }

    fun clickByText(query: String): Boolean {
        val svc = activeService ?: return false
        return svc.clickNodeMatching(query)
    }

    fun typeInFocused(text: String): Boolean {
        val svc = activeService ?: return false
        return svc.typeIntoFocusedNode(text)
    }

    fun scroll(direction: String): Boolean {
        val svc = activeService ?: return false
        return svc.performScrollGesture(direction)
    }

    fun readScreenText(): String {
        val svc = activeService ?: return ""
        return svc.extractVisibleScreenText()
    }
}

class NovaAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root: AccessibilityNodeInfo = rootInActiveWindow ?: return
        val pkg = event?.packageName?.toString().orEmpty()
        val title = root.text?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            AccessibilityBridge.updateSummary("$pkg ${if (title.isNotBlank()) "- $title" else ""}")
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        AccessibilityBridge.detach(this)
        super.onDestroy()
    }

    fun clickNodeMatching(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val targetLower = query.trim().lowercase()
        if (targetLower.isBlank()) return false

        val matched = findNodeRecursive(root) { node ->
            val t = node.text?.toString()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            t.contains(targetLower) || desc.contains(targetLower)
        } ?: return false

        var clickable: AccessibilityNodeInfo? = matched
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }

        // Fallback: tap exact screen center coordinates using dispatchGesture
        val rect = Rect()
        matched.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            val tapPath = Path().apply {
                moveTo(rect.exactCenterX(), rect.exactCenterY())
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(tapPath, 0L, 60L))
                .build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    fun typeIntoFocusedNode(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findNodeRecursive(root) { it.isEditable }
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun performScrollGesture(direction: String): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f

        val path = Path()
        when (direction.uppercase()) {
            "UP" -> {
                path.moveTo(cx, h * 0.30f)
                path.lineTo(cx, h * 0.78f)
            }
            "LEFT" -> {
                path.moveTo(w * 0.80f, cy)
                path.lineTo(w * 0.20f, cy)
            }
            "RIGHT" -> {
                path.moveTo(w * 0.20f, cy)
                path.lineTo(w * 0.80f, cy)
            }
            else -> { // DOWN
                path.moveTo(cx, h * 0.76f)
                path.lineTo(cx, h * 0.28f)
            }
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun extractVisibleScreenText(): String {
        val root = rootInActiveWindow ?: return ""
        val lines = LinkedHashSet<String>()
        collectTextRecursive(root, lines, maxItems = 45)
        return lines.joinToString("\n")
    }

    private fun collectTextRecursive(
        node: AccessibilityNodeInfo?,
        out: MutableSet<String>,
        maxItems: Int
    ) {
        if (node == null || out.size >= maxItems) return
        node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            collectTextRecursive(node.getChild(i), out, maxItems)
        }
    }

    private fun findNodeRecursive(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) {
            val found = findNodeRecursive(node.getChild(i), predicate)
            if (found != null) return found
        }
        return null
    }
}

class DeviceToolsExecutor(
    private val context: Context,
    private val webSearchService: WebSearchService,
    private val isAutoExecuteEnabled: () -> Boolean,
    private val onSaveReminder: suspend (title: String, delayMinutes: Long, repeatRule: RepeatRule) -> Result<String>,
    private val onSaveMemory: suspend (category: String, content: String) -> Result<String>,
    private val onSearchResults: (List<SearchSource>) -> Unit,
    private val onRequestScreenFrameAnalysis: ((focus: String) -> Unit)? = null,
    private val onStatusNotice: ((String) -> Unit)? = null,
    private val onCreateDocumentFile: (suspend (title: String, format: String, content: String) -> Result<ChatArtifact>)? = null,
    private val onGenerateOrEditImage: (suspend (instruction: String, useAttachedImage: Boolean) -> Result<ChatArtifact>)? = null,
    private val onQueueConfirmation: (PendingDeviceAction) -> Unit
) {

    suspend fun handleToolCall(name: String, args: Map<String, String>): JsonObject {
        return when (name) {
            "create_reminder" -> {
                val title = args["title"]?.trim().orEmpty()
                val delayMinutes = args["delayMinutes"]?.toLongOrNull()?.coerceAtLeast(1L) ?: 10L
                val repeat = RepeatRule.fromKey(args["repeatRule"])
                if (title.isBlank()) {
                    return errorJson("عنوان التذكير غير محدد")
                }
                val result = onSaveReminder(title, delayMinutes, repeat)
                if (result.isSuccess) {
                    val reminderId = result.getOrThrow()
                    val dueAt = System.currentTimeMillis() + delayMinutes * 60_000L
                    ReminderScheduler.schedule(context, reminderId, title, null, dueAt)
                    successJson("تم حفظ التذكير بنجاح: $title (بعد $delayMinutes دقيقة)")
                } else {
                    errorJson(result.exceptionOrNull()?.localizedMessage ?: "فشل حفظ التذكير")
                }
            }

            "save_memory" -> {
                val cat = args["category"] ?: "FACT"
                val content = args["content"]?.trim().orEmpty()
                if (content.isBlank()) {
                    return errorJson("النص المطلوب حفظه فارغ")
                }
                val result = onSaveMemory(cat, content)
                if (result.isSuccess) {
                    successJson("تم حفظ المعلومة في الذاكرة بنجاح.")
                } else {
                    errorJson(result.exceptionOrNull()?.localizedMessage ?: "تعذّر حفظ الذاكرة")
                }
            }

            "web_search" -> {
                val query = args["query"]?.trim().orEmpty()
                val res = webSearchService.search(query)
                if (res.isSuccess) {
                    val list = res.getOrThrow()
                    onSearchResults(list)
                    val summary = list.joinToString("\n") { "- ${it.title}: ${it.snippet} (${it.url})" }
                    JsonObject(
                        mapOf(
                            "success" to JsonPrimitive(true),
                            "results" to JsonPrimitive(summary)
                        )
                    )
                } else {
                    errorJson(res.exceptionOrNull()?.localizedMessage ?: "فشل البحث في الإنترنت")
                }
            }

            "analyze_screen" -> {
                val focus = args["focus"]?.trim().orEmpty()
                val uiText = AccessibilityBridge.readScreenText()
                val isSharing = ScreenCaptureHolder.isSharing.value
                val hasFrame = ScreenCaptureHolder.latestFrame.value != null
                if (isSharing && hasFrame) {
                    onRequestScreenFrameAnalysis?.invoke(focus)
                    successJson(
                        buildString {
                            append("مشاركة الشاشة نشطة وتم التقاط أحدث إطار للشاشة بنجاح.")
                            if (uiText.isNotBlank()) {
                                append("\nالنصوص الظاهرة على الشاشة:\n")
                                append(uiText.take(1800))
                            }
                        }
                    )
                } else if (uiText.isNotBlank()) {
                    successJson("محتوى الشاشة المقروء عبر خدمة التحكم:\n${uiText.take(2000)}")
                } else {
                    errorJson("مشاركة الشاشة غير مفعّلة حالياً وخدمة قراءة الشاشة غير متصلة. فعّل مشاركة الشاشة أو صلاحية التحكم لقراءة الشاشة.")
                }
            }

            "read_notifications" -> {
                val limit = args["limit"]?.toIntOrNull()?.coerceIn(1, 15) ?: 5
                val list = NotificationBridge.recentNotifications.value.take(limit)
                if (list.isEmpty()) {
                    if (!NotificationBridge.connected.value) {
                        errorJson("خدمة قراءة الإشعارات غير مفعّلة في الصلاحيات.")
                    } else {
                        successJson("لا توجد إشعارات حديثة مسجلة حالياً.")
                    }
                } else {
                    val summary = list.joinToString("\n") { "- [${it.appName}] ${it.title}: ${it.text}" }
                    successJson(summary)
                }
            }

            "set_alarm" -> handleControllableAction(
                PendingDeviceAction(
                    id = UUID.randomUUID().toString(),
                    toolName = "set_alarm",
                    titleAr = "ضبط منبه على الساعة %02d:%02d".format(
                        args["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: 8,
                        args["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    ),
                    descriptionAr = "سيتم ضبط المنبه مباشرة: ${args["label"] ?: "منبه NOVA"}",
                    args = mapOf(
                        "hour" to (args["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: 8).toString(),
                        "minute" to (args["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0).toString(),
                        "label" to (args["label"] ?: "منبه NOVA")
                    )
                )
            )

            "add_calendar_event" -> {
                val title = args["title"] ?: "حدث NOVA"
                val desc = args["description"] ?: ""
                val delayMinutes = args["delayMinutes"]?.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "add_calendar_event",
                        titleAr = "إضافة حدث للتقويم: $title",
                        descriptionAr = "فتح التقويم لإضافة الموعد بعد $delayMinutes دقيقة.",
                        args = mapOf("title" to title, "description" to desc, "delayMinutes" to delayMinutes.toString())
                    )
                )
            }

            "open_app" -> {
                val appName = args["appName"]?.trim().orEmpty()
                if (appName.isBlank()) return errorJson("اسم التطبيق غير محدد")
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "open_app",
                        titleAr = "فتح تطبيق $appName",
                        descriptionAr = "فتح التطبيق على هاتفك مباشرة.",
                        args = mapOf("appName" to appName)
                    )
                )
            }

            "open_website" -> {
                val url = args["url"]?.trim().orEmpty()
                if (!url.startsWith("https://") && !url.startsWith("http://")) {
                    return errorJson("الرابط غير صالح")
                }
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "open_website",
                        titleAr = "فتح موقع إلكتروني",
                        descriptionAr = url,
                        args = mapOf("url" to url)
                    )
                )
            }

            "dial_number" -> {
                val phone = args["phoneNumber"]?.trim().orEmpty()
                if (phone.isBlank()) return errorJson("رقم الهاتف فارغ")
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "dial_number",
                        titleAr = "الاتصال بالرقم $phone",
                        descriptionAr = "فتح شاشة الاتصال بالرقم $phone.",
                        args = mapOf("phoneNumber" to phone)
                    )
                )
            }

            "draft_message" -> {
                val recipient = args["recipient"]?.trim().orEmpty()
                val body = args["body"]?.trim().orEmpty()
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "draft_message",
                        titleAr = "إنشاء مسودة رسالة",
                        descriptionAr = body.take(140),
                        args = mapOf("recipient" to recipient, "body" to body)
                    )
                )
            }

            "control_device_ui" -> {
                val actionKey = args["action"]?.trim().orEmpty().uppercase()
                val target = args["target"]?.trim().orEmpty()
                val text = args["text"]?.trim().orEmpty()
                if (actionKey == "READ_SCREEN") {
                    val txt = AccessibilityBridge.readScreenText()
                    return if (txt.isNotBlank()) successJson(txt) else errorJson("خدمة التحكم بالشاشة غير مفعّلة في إعدادات إمكانية الوصول.")
                }
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "control_device_ui",
                        titleAr = "التحكم بشاشة الهاتف ($actionKey)",
                        descriptionAr = target.ifBlank { text.ifBlank { "تنفيذ إجراء التحكم بالنظام" } },
                        args = mapOf("action" to actionKey, "target" to target, "text" to text)
                    )
                )
            }

            "device_shortcut" -> {
                val shortcut = args["shortcut"]?.trim().orEmpty().uppercase()
                handleControllableAction(
                    PendingDeviceAction(
                        id = UUID.randomUUID().toString(),
                        toolName = "device_shortcut",
                        titleAr = "اختصار نظام ($shortcut)",
                        descriptionAr = "تنفيذ الاختصار على الجهاز مباشرة.",
                        args = mapOf("shortcut" to shortcut)
                    )
                )
            }

            "create_document_file" -> {
                val title = args["title"]?.trim().orEmpty().ifBlank { "مستند NOVA" }
                val format = args["format"]?.trim().orEmpty().ifBlank { "PDF" }
                val content = args["content"]?.trim().orEmpty()
                if (content.isBlank()) {
                    return errorJson("محتوى الملف فارغ")
                }
                val callback = onCreateDocumentFile
                    ?: return errorJson("خدمة إنشاء الملفات غير متاحة في هذه الشاشة.")
                val res = callback(title, format, content)
                if (res.isSuccess) {
                    val artifact = res.getOrThrow()
                    successJson("تم إنشاء ملف ${artifact.kind.badgeLabel} بنجاح (${artifact.fileName}) وإرساله داخل المحادثة.")
                } else {
                    errorJson(res.exceptionOrNull()?.localizedMessage ?: "تعذّر إنشاء الملف المطلوب.")
                }
            }

            "generate_or_edit_image" -> {
                val instruction = args["instruction"]?.trim().orEmpty()
                val useAttached = args["useAttachedImage"]?.equals("true", ignoreCase = true) ?: true
                if (instruction.isBlank()) {
                    return errorJson("وصف الصورة أو التعديل المطلوب غير محدد")
                }
                val callback = onGenerateOrEditImage
                    ?: return errorJson("خدمة توليد وتعديل الصور غير متاحة في هذه الشاشة.")
                val res = callback(instruction, useAttached)
                if (res.isSuccess) {
                    val artifact = res.getOrThrow()
                    successJson("تم تجهيز الصورة (${artifact.fileName}) وإرفاقها بنجاح داخل المحادثة.")
                } else {
                    errorJson(res.exceptionOrNull()?.localizedMessage ?: "تعذّر معالجة الصورة المطلوبة.")
                }
            }

            else -> errorJson("الأداة غير معروفة: $name")
        }
    }

    private fun handleControllableAction(action: PendingDeviceAction): JsonObject {
        if (isAutoExecuteEnabled()) {
            val res = executeConfirmedAction(action)
            return if (res.isSuccess) {
                val msg = res.getOrThrow()
                onStatusNotice?.invoke(msg)
                successJson(msg)
            } else {
                errorJson(res.exceptionOrNull()?.localizedMessage ?: "تعذّر تنفيذ الإجراء على الهاتف")
            }
        }
        onQueueConfirmation(action)
        return successJson("بانتظار موافقتك لمرة واحدة لتنفيذ: ${action.titleAr}")
    }

    fun executeConfirmedAction(action: PendingDeviceAction): Result<String> {
        return try {
            when (action.toolName) {
                "set_alarm" -> {
                    val hour = action.args["hour"]?.toIntOrNull() ?: 8
                    val minute = action.args["minute"]?.toIntOrNull() ?: 0
                    val label = action.args["label"] ?: "NOVA"
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    Result.success("تم ضبط المنبه على %02d:%02d بنجاح.".format(hour, minute))
                }

                "add_calendar_event" -> {
                    val title = action.args["title"] ?: "حدث NOVA"
                    val desc = action.args["description"] ?: ""
                    val delayMin = action.args["delayMinutes"]?.toLongOrNull() ?: 60L
                    val startMs = System.currentTimeMillis() + delayMin * 60_000L
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        data = CalendarContract.Events.CONTENT_URI
                        putExtra(CalendarContract.Events.TITLE, title)
                        putExtra(CalendarContract.Events.DESCRIPTION, desc)
                        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
                        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 3600_000L)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    Result.success("تم فتح التقويم لإضافة الحدث.")
                }

                "open_app" -> {
                    val query = action.args["appName"].orEmpty().trim()
                    val queryLower = query.lowercase()
                    val knownPkg = resolveKnownPackage(queryLower)
                    if (knownPkg == "settings") {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        })
                        return Result.success("تم فتح الإعدادات.")
                    }

                    val targetPkg = knownPkg ?: findInstalledPackageByName(queryLower)
                    val launchIntent = targetPkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        Result.success("تم فتح تطبيق $query بنجاح.")
                    } else {
                        Result.failure(IllegalStateException("لم أجد تطبيقاً باسم $query مثبتاً على الهاتف."))
                    }
                }

                "open_website" -> {
                    val url = action.args["url"].orEmpty()
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    Result.success("تم فتح الرابط في المتصفح.")
                }

                "dial_number" -> {
                    val phone = action.args["phoneNumber"].orEmpty()
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    Result.success("تم فتح شاشة الاتصال بالرقم $phone.")
                }

                "draft_message" -> {
                    val recipient = action.args["recipient"].orEmpty()
                    val body = action.args["body"].orEmpty()
                    val intent = if (recipient.isNotBlank()) {
                        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$recipient")).apply {
                            putExtra("sms_body", body)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                    }.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                    context.startActivity(intent)
                    Result.success("تم تجهيز الرسالة وفتحها بنجاح.")
                }

                "control_device_ui" -> executeUiControl(action.args)

                "device_shortcut" -> executeShortcut(action.args["shortcut"].orEmpty())

                else -> Result.failure(IllegalArgumentException("أداة غير مدعومة"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeUiControl(args: Map<String, String>): Result<String> {
        if (!AccessibilityBridge.connected.value) {
            return Result.failure(IllegalStateException("يرجى تفعيل خدمة التحكم بالهاتف (إمكانية الوصول) مرة واحدة من الصلاحيات."))
        }
        val act = args["action"].orEmpty().uppercase()
        val ok = when (act) {
            "HOME" -> AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_HOME)
            "BACK" -> AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_BACK)
            "RECENTS" -> AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_RECENTS)
            "NOTIFICATIONS" -> AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            "QUICK_SETTINGS" -> AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            "SCREENSHOT" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                AccessibilityBridge.performGlobal(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            } else false
            "SCROLL_DOWN" -> AccessibilityBridge.scroll("DOWN")
            "SCROLL_UP" -> AccessibilityBridge.scroll("UP")
            "CLICK_TEXT" -> AccessibilityBridge.clickByText(args["target"].orEmpty())
            "TYPE_TEXT" -> AccessibilityBridge.typeInFocused(args["text"].orEmpty())
            else -> false
        }
        return if (ok) {
            Result.success("تم تنفيذ أمر التحكم ($act) بنجاح.")
        } else {
            Result.failure(IllegalStateException("تعذّر تنفيذ ($act) على الشاشة الحالية."))
        }
    }

    private fun executeShortcut(shortcut: String): Result<String> {
        return when (shortcut.uppercase()) {
            "FLASHLIGHT_ON", "FLASHLIGHT_OFF" -> {
                val turnOn = shortcut.uppercase() == "FLASHLIGHT_ON"
                val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val camId = cm.cameraIdList.firstOrNull { id ->
                    cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } ?: return Result.failure(IllegalStateException("لا يوجد فلاش متاح على هذا الجهاز"))
                cm.setTorchMode(camId, turnOn)
                Result.success(if (turnOn) "تم تشغيل الكشاف." else "تم إطفاء الكشاف.")
            }
            "WIFI_SETTINGS" -> {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                Result.success("تم فتح إعدادات الشبكة (Wi-Fi).")
            }
            "BLUETOOTH_SETTINGS" -> {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                Result.success("تم فتح إعدادات البلوتوث.")
            }
            "DISPLAY_SETTINGS" -> {
                context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                Result.success("تم فتح إعدادات الشاشة والسطوع.")
            }
            "SOUND_SETTINGS" -> {
                context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                Result.success("تم فتح إعدادات الصوت.")
            }
            "MEDIA_PLAY_PAUSE" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "تم تشغيل/إيقاف الوسائط.")
            "MEDIA_NEXT" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "تم الانتقال للمقطع التالي.")
            "MEDIA_PREV" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "تم الرجوع للمقطع السابق.")
            "VOLUME_UP" -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                Result.success("تم رفع مستوى الصوت.")
            }
            "VOLUME_DOWN" -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                Result.success("تم خفض مستوى الصوت.")
            }
            else -> Result.failure(IllegalArgumentException("اختصار غير معروف: $shortcut"))
        }
    }

    private fun dispatchMediaKey(keyCode: Int, successMsg: String): Result<String> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return Result.success(successMsg)
    }

    @Suppress("DEPRECATION")
    private fun findInstalledPackageByName(queryLower: String): String? {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val exact = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label == queryLower || info.activityInfo.packageName.lowercase() == queryLower
        }
        if (exact != null) return exact.activityInfo.packageName

        val contains = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label.contains(queryLower) || info.activityInfo.packageName.lowercase().contains(queryLower)
        }
        return contains?.activityInfo?.packageName
    }

    private fun resolveKnownPackage(name: String): String? = when {
        "whatsapp" in name || "واتساب" in name || "واتس" in name -> "com.whatsapp"
        "youtube" in name || "يوتيوب" in name -> "com.google.android.youtube"
        "telegram" in name || "تيليجرام" in name || "تلغرام" in name -> "org.telegram.messenger"
        "instagram" in name || "انستغرام" in name || "انستا" in name -> "com.instagram.android"
        "facebook" in name || "فيسبوك" in name -> "com.facebook.katana"
        "tiktok" in name || "تيك توك" in name -> "com.zhiliaoapp.musically"
        "snapchat" in name || "سناب" in name -> "com.snapchat.android"
        "spotify" in name || "سبوتيفاي" in name -> "com.spotify.music"
        "chrome" in name || "كروم" in name || "متصفح" in name -> "com.android.chrome"
        "maps" in name || "خرائط" in name -> "com.google.android.apps.maps"
        "gmail" in name || "جيميل" in name || "بريد" in name -> "com.google.android.gm"
        "calendar" in name || "تقويم" in name -> "com.google.android.calendar"
        "clock" in name || "ساعة" in name || "منبه" in name -> "com.google.android.deskclock"
        "calculator" in name || "حاسبة" in name -> "com.google.android.calculator"
        "play store" in name || "متجر" in name -> "com.android.vending"
        "settings" in name || "إعدادات" in name || "الاعدادات" in name -> "settings"
        else -> null
    }

    private fun successJson(msg: String) = JsonObject(
        mapOf("success" to JsonPrimitive(true), "message" to JsonPrimitive(msg))
    )

    private fun errorJson(msg: String) = JsonObject(
        mapOf("success" to JsonPrimitive(false), "error" to JsonPrimitive(msg))
    )
}
