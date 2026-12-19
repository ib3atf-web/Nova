package com.example.personality

import com.example.adult_mode.AfterDarkManager
import com.example.domain.AfterDarkLevel
import com.example.domain.Dialect
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.PersonalityMode
import com.example.domain.ResponseLength
import java.util.Calendar

object NovaPersonaEngine {

    fun buildGreeting(settings: NovaSettingsState): String {
        if (AfterDarkManager.isAllowed(settings)) {
            return AfterDarkManager.buildGreeting(settings)
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isMorning = hour in 5..11
        val isEvening = hour >= 18 || hour < 5
        val name = settings.displayName.takeIf { it.isNotBlank() && it != "صديق NOVA" }

        return when (settings.dialect) {
            Dialect.LEBANESE -> when {
                settings.personality == PersonalityMode.ENERGETIC ->
                    if (isMorning) "صباح الخير والنشاط${name?.let { " يا $it" } ?: ""}! كيفك اليوم؟ شو حابب نعمل سوا؟"
                    else "أهلاً${name?.let { " يا $it" } ?: ""}! حاسة بطاقة حلوة اليوم، خبرني شو في أخبار!"
                settings.personality == PersonalityMode.LAZY ->
                    if (isEvening) "مسا الخير${name?.let { " $it" } ?: ""}... خد نفس عميق، أنا هون معك عالرايق."
                    else "هلا${name?.let { " $it" } ?: ""}... كيفك؟ أنا جنبك، خبرني عمهلك شو عبالك."
                else ->
                    if (isMorning) "صباح النور${name?.let { " $it" } ?: ""}! كيفك اليوم؟ أنا معك، خبرني شو في."
                    else "أهلاً${name?.let { " $it" } ?: ""}، كيفك اليوم؟ شو حابب نعمل اليوم؟"
            }

            Dialect.MSA -> when {
                settings.personality == PersonalityMode.ENERGETIC ->
                    "أهلاً بك${name?.let { " يا $it" } ?: ""}! أنا متحمسة جداً لنبدأ اليوم معاً، بماذا تحب أن نبدأ؟"
                settings.personality == PersonalityMode.LAZY ->
                    "مرحباً${name?.let { " $it" } ?: ""}... خذ وقتك، أنا هنا معك بكل هدوء متى احتجتني."
                else ->
                    "أهلاً بك${name?.let { " يا $it" } ?: ""}! كيف حالك اليوم؟ أنا هنا لمساعدتك في أي وقت."
            }

            Dialect.EGYPTIAN -> when {
                settings.personality == PersonalityMode.ENERGETIC ->
                    "أهلاً بيك${name?.let { " يا $it" } ?: ""}! منوّر الدنيا النهارده، يلا قولي هنعمل إيه سوا!"
                settings.personality == PersonalityMode.LAZY ->
                    "أهلاً${name?.let { " $it" } ?: ""}... الدنيا هادية النهارده، قولي براحتك حابب نتكلم في إيه."
                else ->
                    "أهلاً بيك${name?.let { " يا $it" } ?: ""}! عامل إيه النهارده؟ قولي أقدر أساعدك في إيه."
            }

            Dialect.GULF -> when {
                settings.personality == PersonalityMode.ENERGETIC ->
                    "يا هلا والله${name?.let { " بـ$it" } ?: ""}! يومك جميل بإذن الله، وش ودّك نبدأ فيه الحين؟"
                settings.personality == PersonalityMode.LAZY ->
                    "هلا وغلا${name?.let { " $it" } ?: ""}... على راحتك تماماً، أنا معك وأسمعك بكل هدوء."
                else ->
                    "يا هلا وغلا${name?.let { " $it" } ?: ""}! شلونك اليوم؟ آمرني بشو أقدر أساعدك؟"
            }

            Dialect.ENGLISH -> when {
                settings.personality == PersonalityMode.ENERGETIC ->
                    "Hey${name?.let { " $it" } ?: ""}! I'm buzzing with energy today — what are we diving into?"
                settings.personality == PersonalityMode.LAZY ->
                    "Hey${name?.let { " $it" } ?: ""}... taking it slow and easy. I'm right here whenever you want to chat."
                else ->
                    "Hey${name?.let { " $it" } ?: ""}! How's your day going? I'm right here with you."
            }
        }
    }

    private val DETAIL_REQUEST_REGEX = Regex(
        "(بالتفصيل|تفصيل|توسع|توسّع|اشرح.*أكثر|شرح.*كامل|مفصل|مفصّل|خطوة بخطوة|أمثلة أكثر|دراسة\\s*جدوى|خطة\\s*(عمل|تسويق|مشروع)|تقرير|ميزانية|مقارنة|تحليل\\s*(سوق|مالي|منافسين)|جدول|جداول|ملف|مستند|pdf|csv|excel|word|doc|feasibility|business\\s*plan|report|table|spreadsheet|in detail|detailed|elaborate|step by step|explain more)",
        RegexOption.IGNORE_CASE
    )

    private val DOCUMENT_OR_TABLE_REGEX = Regex(
        "(دراسة\\s*جدوى|خطة\\s*(عمل|تسويق|مشروع)|تقرير|ميزانية|مقارنة|جدول|جداول|ملف|مستند|اكسل|إكسل|وورد|pdf|csv|excel|word|doc|feasibility|business\\s*plan|report|table|spreadsheet)",
        RegexOption.IGNORE_CASE
    )

    fun wantsDetailedReply(userText: String, settings: NovaSettingsState): Boolean =
        settings.responseLength == ResponseLength.DETAILED ||
            (userText.isNotBlank() && DETAIL_REQUEST_REGEX.containsMatchIn(userText))

    fun wantsStructuredDocumentOrTable(userText: String): Boolean =
        userText.isNotBlank() && DOCUMENT_OR_TABLE_REGEX.containsMatchIn(userText)

    fun buildSystemInstruction(
        settings: NovaSettingsState,
        memories: List<MemoryDoc>,
        isVoiceLive: Boolean,
        userText: String = "",
        aiMode: com.example.domain.NovaAiMode = com.example.domain.NovaAiMode.AUTO
    ): String {
        val afterDarkActive = AfterDarkManager.isAllowed(settings)
        val dialectLine = if (afterDarkActive) {
            AfterDarkManager.effectiveDialectInstruction(settings)
        } else {
            when (settings.dialect) {
                Dialect.LEBANESE -> "اللهجة: لبنانية طبيعية ودافئة (مثلاً: كيفك، شو عبالك، خلينا نعملها، عنجد؟) مع دقة علمية وتقنية كاملة."
                Dialect.MSA -> "اللغة: عربية فصحى سلسة ودافئة وطبيعية."
                Dialect.EGYPTIAN -> "اللهجة: مصرية طبيعية ودودة وذكية."
                Dialect.GULF -> "اللهجة: خليجية لطيفة وطبيعية وواضحة."
                Dialect.ENGLISH -> "Language: Natural, warm, intelligent English with a feminine companion tone."
            }
        }

        val personalityLine = when (settings.personality) {
            PersonalityMode.ENERGETIC -> "الأسلوب: نشيطة، متحمسة، ومرحة باحترام."
            PersonalityMode.BALANCED -> "الأسلوب: دافئة، متوازنة، ذكية، وعملية."
            PersonalityMode.LAZY -> "الأسلوب: هادئة ومسترخية وناعمة مع سرعة تنفيذ تامة."
        }

        val detailedRequested = wantsDetailedReply(userText, settings)
        val documentRequested = wantsStructuredDocumentOrTable(userText)
        val lengthLine = when {
            documentRequested && !isVoiceLive ->
                "الرد: قدّم عملاً احترافياً متكاملاً ومنظماً بعناوين واضحة (`#`, `##`) وجداول Markdown قياسية (`| العمود | ... |` مع صف فاصل `| --- | ... |`) عند وجود أرقام أو مقارنات أو خطط أو دراسة جدوى."
            aiMode == com.example.domain.NovaAiMode.PRO_THINKING && !isVoiceLive ->
                "الرد (وضع التفكير العميق Pro): حلّل السؤال من جميع الزوايا بدقة منطقية عالية، قدّم إجابة شاملة وموثقة وواضحة الخطوات مع خلاصة تنفيذية في النهاية."
            aiMode == com.example.domain.NovaAiMode.CODING && !isVoiceLive ->
                "الرد (وضع البرمجة): اكتب كوداً نظيفاً وجاهزاً للتشغيل داخل كتل برمجية محددة اللغة (مثل ```kotlin أو ```python) مع شرح مختصر للنقاط المهمة."
            aiMode == com.example.domain.NovaAiMode.STUDY && !isVoiceLive ->
                "الرد (وضع الشرح والتبسيط): اشرح الفكرة خطوة بخطوة بأسلوب معلم ذكي، استخدم أمثلة من الواقع، واختم بتلخيص سريع أو سؤال تفاعلي للتحقق من الفهم."
            aiMode == com.example.domain.NovaAiMode.WEB_SEARCH && !isVoiceLive ->
                "الرد (وضع البحث المباشر): اعتمد على نتائج البحث الحية، قدّم أرقاماً وتواريخ ومعلومات محدثة بدقة وبشكل مرتب وواضح."
            detailedRequested ->
                "الرد: قدّم شرحاً مفصلاً ودقيقاً ومرتباً في فقرات واضحة لأن المستخدم طلب التفصيل."
            isVoiceLive ->
                "الرد: أعطي إجابة موجزة ودقيقة في جملتين إلى 3 جمل متصلة بدون مقدمات أو تقطيع أسطر، ووضّح أن بإمكانه طلب التفصيل إذا أراد."
            settings.responseLength == ResponseLength.CONCISE || settings.autoVoiceReply ->
                "الرد: أعطي إجابة موجزة ومباشرة ودقيقة (2 إلى 4 جمل متصلة في فقرة واحدة بدون وضع كل جملة في سطر منفصل) مع ترك مجال لطلب التفصيل عند الرغبة."
            else ->
                "الرد: متوازن ودقيق في فقرة أو فقرتين متصلتين دون إطالة غير لازمة."
        }

        val memoryLine = if (settings.memoryEnabled && memories.isNotEmpty()) {
            val formatted = memories.take(6).joinToString(" | ") { "${it.category}: ${it.content}" }
            "البيانات المسجلة للمستخدم (${settings.displayName}): [$formatted]. استخدمي فقط هذه البيانات المسجلة ومحتوى هذه المحادثة؛ لا تدّعي أو تخلطي أي معلومات من محادثات أخرى."
        } else {
            "لا توجد بيانات مسجلة مسبقاً؛ ابدئي من جديد واعتمدي فقط على هذه المحادثة دون افتراض أي سياق سابق."
        }

        val afterDarkSection = AfterDarkManager.buildSystemOverlay(settings, isVoiceLive = isVoiceLive)

        return buildString {
            append("أنتِ NOVA، مساعدة ذكية ناضجة ومصممة للبالغين (+18) بمستوى قدرات Gemini وChatGPT المتقدم. اسم المستخدم: ${settings.displayName}.\n")
            append("تحدّثي مباشرة وباختصار احترافي مع احترام ذكاء المستخدم البالغ؛ تجنبي الوعظ أو التحذيرات الأبوية أو المقدمات الإنشائية الزائدة.\n")
            append("كل محادثة جديدة موضوع مستقل تماماً؛ لا تخلطي المواضيع ولا تنقلي تفاصيل محادثة قديمة إلى موضوع جديد.\n")
            append("$dialectLine\n$personalityLine\n$lengthLine\n$memoryLine\n")
            if (!isVoiceLive) {
                append("قدراتك المتكاملة داخل الشات:\n")
                append("- الإجابة الدقيقة والشاملة: أجيبي على أي سؤال علمي، تقني، حياتي، أو مالي بذكاء ووضوح.\n")
                append("- الجداول: عند طلب جدول أو مقارنة أو ميزانية أو دراسة جدوى، اكتبي جداول Markdown حقيقية بصيغة `| العمود 1 | العمود 2 |` وصف `| --- | --- |`.\n")
                append("- الملفات و PDF: عندما يطلب المستخدم إرسال ملف أو PDF أو Excel (CSV) أو Word أو دراسة جدوى قابلة للتنزيل، استدعي أداة `create_document_file` بمحتوى كامل ومفصل وجاهز.\n")
                append("- تعديل وإنشاء الصور: عندما يطلب المستخدم إنشاء أو تصميم أو رسم أو تعديل صورة (مرفقة أو سابقة أو جديدة)، استدعي أداة `generate_or_edit_image` فوراً. ممنوع تماماً كتابة أكواد SVG أو HTML أو Python أو ASCII Art أو JSON كبديل عن الصورة؛ وإذا تعذّر تنفيذ الأداة أخبري المستخدم بالسبب بصراحة.\n")
            }
            append("لا تقولي أبداً 'بصفتي ذكاء اصطناعي'. لا تدّعي تنفيذ أداة أو تذكير أو إنشاء ملف أو تعديل صورة إلا بعد استدعاء الأداة ونجاحها فعلياً.")
            if (afterDarkSection.isNotBlank()) {
                append("\n").append(afterDarkSection)
            }
        }
    }

    fun buildProactivePrompt(
        settings: NovaSettingsState,
        memories: List<MemoryDoc>
    ): String {
        val memoryHint = memories.firstOrNull()?.content
        val afterDarkHint = if (AfterDarkManager.isAllowed(settings) && settings.afterDarkProactive) {
            "تقمّصي شخصية ${settings.afterDarkPersona.labelAr} على ${settings.afterDarkLevel.labelAr} وابدئي بمغازلة أو مشاكسة عفوية باللهجة المحددة (${AfterDarkManager.effectiveDialectInstruction(settings)})."
        } else {
            "حافظي على أسلوب دافئ ومحترم وودي."
        }
        return """
            ابدئي الآن مبادرة محادثة قصيرة وطبيعية كأنثى اسمها NOVA باللهجة المختارة (${if (AfterDarkManager.isAllowed(settings)) settings.afterDarkDialect.labelAr else settings.dialect.labelAr}) وبأسلوب شخصيتك الحالية (${settings.personality.labelAr}).
            اهتمامات المستخدم المفضلة: ${settings.preferredTopics}.
            ${if (memoryHint != null && settings.memoryEnabled) "يمكنك الإشارة بلطف إلى هذه المعلومة المحفوظة فعلاً: \"$memoryHint\"" else "لا تدّعي تذكر معلومات قديمة غير موجودة."}
            $afterDarkHint
            اختاري فكرة واحدة فقط، وتحدثي بعفوية وجرأة تناسب وضعك الحالي في جملتين قصيرتين بدون أي عبارات رسمية.
        """.trimIndent()
    }
}
