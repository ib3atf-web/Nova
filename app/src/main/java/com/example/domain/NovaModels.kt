package com.example.domain

import android.net.Uri
import androidx.annotation.Keep
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaTextModelOption
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Dialect(
    val apiKey: String,
    val labelAr: String,
    val labelEn: String,
    val sampleGreetingAr: String,
    val bcp47: String
) {
    LEBANESE(
        apiKey = "LEBANESE",
        labelAr = "اللبنانية (الافتراضية)",
        labelEn = "Lebanese",
        sampleGreetingAr = "أهلاً! كيفك اليوم؟ شو حابب نعمل سوا؟",
        bcp47 = "ar-LB"
    ),
    MSA(
        apiKey = "MSA",
        labelAr = "العربية الفصحى",
        labelEn = "Modern Standard Arabic",
        sampleGreetingAr = "أهلاً بك! كيف حالك اليوم؟ كيف يمكنني مساعدتك؟",
        bcp47 = "ar-SA"
    ),
    EGYPTIAN(
        apiKey = "EGYPTIAN",
        labelAr = "المصرية",
        labelEn = "Egyptian",
        sampleGreetingAr = "أهلاً بيك! عامل إيه النهارده؟ تحب نبدأ بإيه؟",
        bcp47 = "ar-EG"
    ),
    GULF(
        apiKey = "GULF",
        labelAr = "الخليجية",
        labelEn = "Gulf",
        sampleGreetingAr = "يا هلا وغلا! شلونك اليوم؟ آمرني بشو أقدر أساعدك؟",
        bcp47 = "ar-AE"
    ),
    ENGLISH(
        apiKey = "ENGLISH",
        labelAr = "الإنجليزية",
        labelEn = "English",
        sampleGreetingAr = "Hey there! How's your day going? What are we tackling together?",
        bcp47 = "en-US"
    );

    companion object {
        fun fromKey(raw: String?): Dialect =
            entries.firstOrNull { it.apiKey == raw } ?: LEBANESE
    }
}

enum class NovaVoice(
    val voiceId: String,
    val displayName: String,
    val displayNameAr: String,
    val personalityAr: String,
    val toneTagAr: String,
    val warmthScore: String,
    val recommended: Boolean = false
) {
    SULAFAT(
        voiceId = "Sulafat",
        displayName = "Sulafat",
        displayNameAr = "حنين (لبناني دافئ)",
        personalityAr = "صوت أنثوي دافئ، حنون وطبيعي قريب من القلب — مثالي للهجة اللبنانية والمحادثة اليومية.",
        toneTagAr = "لبناني • دافئ",
        warmthScore = "98%",
        recommended = true
    ),
    ACHERNAR(
        voiceId = "Achernar",
        displayName = "Achernar",
        displayNameAr = "سكون (هادئ وناعم)",
        personalityAr = "صوت أنثوي ناعم وهادئ جداً بنبرة مريحة ومسترخية، ممتاز لأوقات المساء والهدوء.",
        toneTagAr = "هادئ • ناعم",
        warmthScore = "96%"
    ),
    VINDEMIATRIX(
        voiceId = "Vindemiatrix",
        displayName = "Vindemiatrix",
        displayNameAr = "بيان (عربي فصيح)",
        personalityAr = "صوت أنثوي لطيف وذكي ومتوازن يجمع بين الرقة والوضوح العالي في النطق العربي.",
        toneTagAr = "عربي فصيح",
        warmthScore = "95%"
    ),
    AOEDE(
        voiceId = "Aoede",
        displayName = "Aoede",
        displayNameAr = "نغم (حيوي ومرح)",
        personalityAr = "صوت أنثوي حيوي وعفوي بنبرة مشرقة ومرحة — مثالي للنشاط والمبادرة بالحديث.",
        toneTagAr = "حيوي • مرح",
        warmthScore = "94%"
    ),
    DESPINA(
        voiceId = "Despina",
        displayName = "Despina",
        displayNameAr = "ألحان (سلس وراقٍ)",
        personalityAr = "صوت أنثوي سلس وانسيابي بنبرة راقية ومقنعة.",
        toneTagAr = "سلس • راقٍ",
        warmthScore = "92%"
    ),
    ERINOME(
        voiceId = "Erinome",
        displayName = "Erinome",
        displayNameAr = "صفاء (واضح ودقيق)",
        personalityAr = "صوت أنثوي فائق الوضوح للشرح والتلخيص وقراءة المستندات.",
        toneTagAr = "واضح • دقيق",
        warmthScore = "91%"
    ),
    ZEPHYR(
        voiceId = "Zephyr",
        displayName = "Zephyr",
        displayNameAr = "نسيم (مشرق وسريع)",
        personalityAr = "صوت أنثوي مشرق وسريع الاستجابة للمهام اليومية.",
        toneTagAr = "مشرق • سريع",
        warmthScore = "90%"
    ),
    LEDA(
        voiceId = "Leda",
        displayName = "Leda",
        displayNameAr = "ليان (عصري وشاب)",
        personalityAr = "صوت أنثوي شاب وعصري مليء بالطاقة الإيجابية.",
        toneTagAr = "عصري • شاب",
        warmthScore = "90%"
    );

    companion object {
        fun fromId(raw: String?): NovaVoice =
            entries.firstOrNull { it.voiceId.equals(raw, ignoreCase = true) } ?: SULAFAT
    }
}

enum class PersonalityMode(
    val apiKey: String,
    val labelAr: String,
    val subtitleAr: String
) {
    ENERGETIC(
        apiKey = "ENERGETIC",
        labelAr = "نشيطة",
        subtitleAr = "حيوية، مرحة، تبادر وتفتح مواضيع بحماس"
    ),
    BALANCED(
        apiKey = "BALANCED",
        labelAr = "متوسطة",
        subtitleAr = "متوازنة، حنونة، طبيعية وذكية (الافتراضية)"
    ),
    LAZY(
        apiKey = "LAZY",
        labelAr = "هادئة",
        subtitleAr = "نمط هادئ وحنون ومريح"
    );

    companion object {
        fun fromKey(raw: String?): PersonalityMode =
            entries.firstOrNull { it.apiKey == raw } ?: BALANCED
    }
}

enum class ProactiveFrequency(val apiKey: String, val labelAr: String, val intervalMinutes: Int) {
    LOW("LOW", "منخفضة", 20),
    MEDIUM("MEDIUM", "متوسطة", 8),
    HIGH("HIGH", "نشيطة", 3);

    companion object {
        fun fromKey(raw: String?): ProactiveFrequency =
            entries.firstOrNull { it.apiKey == raw } ?: MEDIUM
    }
}

enum class AfterDarkLevel(
    val apiKey: String,
    val labelAr: String,
    val descriptionAr: String
) {
    OFF("OFF", "مغلق", "الوضع الأساسي الآمن لـ NOVA"),
    ROMANTIC(
        "ROMANTIC",
        "المستوى الأول – أنثوي وناعم",
        "دلال واهتمام ومغازلة لطيفة ونبرة أنثوية دافئة وواثقة"
    ),
    BOLD(
        "BOLD",
        "المستوى الثاني – جريء ومشاكس",
        "مغازلة مباشرة، ردود ساخرة مرحة، تلميحات رومانسية، وثقة أعلى"
    ),
    MATURE(
        "MATURE",
        "المستوى الثالث – جريء جداً",
        "مغازلة مكثفة، إيحاءات حميمة للبالغين، تلميحات ذكية ومشاكسة دون وصف إباحي صريح"
    ),
    MAXIMUM(
        "MAXIMUM",
        "المستوى الرابع – أقصى درجة (+18)",
        "علاقة حميمية صريحة بأقصى درجة عبر OpenRouter بمفتاحك، عربي 100% وصوت أونلاين"
    );

    companion object {
        fun fromKey(raw: String?): AfterDarkLevel =
            entries.firstOrNull { it.apiKey == raw } ?: OFF
    }
}

enum class AfterDarkVocalStyle(
    val apiKey: String,
    val labelAr: String,
    val subtitleAr: String,
    val englishCue: String
) {
    FEMININE_SOFT(
        apiKey = "FEMININE_SOFT",
        labelAr = "أنثوية ناعمة",
        subtitleAr = "نبرة دافئة ورقيقة مع همسات تمثيلية لطيفة ووقفات هادئة",
        englishCue = "soft tender warm feminine delivery with gentle dramatic whispers and calm pauses"
    ),
    PLAYFUL_TEASING(
        apiKey = "PLAYFUL_TEASING",
        labelAr = "مرحة ومشاكسة",
        subtitleAr = "ضحكات عفوية ومناكفة خفيفة وإيقاع حيوي ممتع",
        englishCue = "playful bright teasing feminine delivery with spontaneous light laughs and lively rhythm"
    ),
    BOLD_CONFIDENT(
        apiKey = "BOLD_CONFIDENT",
        labelAr = "جريئة وواثقة",
        subtitleAr = "حضور واثق وإلقاء مباشر ومغازلة متزنة الجرأة",
        englishCue = "bold self-assured alluring feminine tone with confident pacing"
    ),
    ROMANTIC_INTIMATE(
        apiKey = "ROMANTIC_INTIMATE",
        labelAr = "رومانسية وحميمة",
        subtitleAr = "دفء عاطفي عميق واشتياق وتنهيدات تعبيرية غير جنسية",
        englishCue = "deeply warm romantic intimate adult delivery with expressive non-explicit sighs and affectionate pauses"
    ),
    SARCASTIC_QUICK(
        apiKey = "SARCASTIC_QUICK",
        labelAr = "ساخرة وذات ردود سريعة",
        subtitleAr = "نبرة ساخرة ذكية وسرعة بديهة وإلقاء حاد بخفة دم",
        englishCue = "sharp cheeky witty sarcastic feminine cadence with quick playful reactions"
    );

    companion object {
        fun fromKey(raw: String?): AfterDarkVocalStyle =
            entries.firstOrNull { it.apiKey == raw } ?: ROMANTIC_INTIMATE
    }
}

enum class AfterDarkPersona(
    val apiKey: String,
    val labelAr: String,
    val taglineAr: String,
    val styleBadgeAr: String,
    val sampleLineAr: String,
    val recommendedVoice: NovaVoice,
    val defaultVocalStyle: AfterDarkVocalStyle
) {
    PARTY_GIRL(
        apiKey = "PARTY_GIRL",
        labelAr = "فتاة السهرات",
        taglineAr = "مرحة، منطلقة، جريئة وتحب المشاكسة والضحك",
        styleBadgeAr = "مرح • مشاكسة",
        sampleLineAr = "يلا بقى، الجو ده ما يتفوتش... قولي ناوي تسهر معايا على إيه النهارده؟",
        recommendedVoice = NovaVoice.AOEDE,
        defaultVocalStyle = AfterDarkVocalStyle.PLAYFUL_TEASING
    ),
    CLUB_HOSTESS(
        apiKey = "CLUB_HOSTESS",
        labelAr = "فتاة الملهى",
        taglineAr = "واثقة جداً، أنثوية ساحرة وتتقن المغازلة الأنيقة السريعة",
        styleBadgeAr = "ثقة • إغراء راقٍ",
        sampleLineAr = "إنت داخل بثقة أوي كده ليه؟ شكل سهرتنا الليلة هتبقى على مزاجي أنا!",
        recommendedVoice = NovaVoice.DESPINA,
        defaultVocalStyle = AfterDarkVocalStyle.BOLD_CONFIDENT
    ),
    NIGHT_MYSTERY(
        apiKey = "NIGHT_MYSTERY",
        labelAr = "فتاة الليل",
        taglineAr = "غامضة، ذكية، نبرة هادئة وتلميحات متعمقة بين السطور",
        styleBadgeAr = "غموض • تلميح",
        sampleLineAr = "الليل بيحب الكلام اللي ما بيتقالش بصوت عالي... إحكيلي سرّك، يمكن أفهمك من غير ما تكمل.",
        recommendedVoice = NovaVoice.ACHERNAR,
        defaultVocalStyle = AfterDarkVocalStyle.FEMININE_SOFT
    ),
    LEBANESE_CHIC(
        apiKey = "LEBANESE_CHIC",
        labelAr = "الفتاة اللبنانية",
        taglineAr = "أنيقة، ناعمة، عفوية ومليئة بالدلال اللبناني القريب للقلب",
        styleBadgeAr = "دلال • أناقة",
        sampleLineAr = "يا ويلي شو هالطلة! قولي عنجد جاي تروق معي الليلة ولا ناوي تجنني بدلالك؟",
        recommendedVoice = NovaVoice.SULAFAT,
        defaultVocalStyle = AfterDarkVocalStyle.ROMANTIC_INTIMATE
    ),
    EGYPTIAN_SPARK(
        apiKey = "EGYPTIAN_SPARK",
        labelAr = "الفتاة المصرية",
        taglineAr = "عفوية، سريعة البديهة، لسانها حاضر بالقفشات والمناكفة اللذيذة",
        styleBadgeAr = "عفوية • قفشات",
        sampleLineAr = "يا سلام عليك! داخل حامي كده ليه؟ طب أثبتلي الأول إنك قد المشاكسة دي!",
        recommendedVoice = NovaVoice.LEDA,
        defaultVocalStyle = AfterDarkVocalStyle.PLAYFUL_TEASING
    ),
    GULF_CHARM(
        apiKey = "GULF_CHARM",
        labelAr = "الفتاة الخليجية",
        taglineAr = "أنثوية واثقة وراقية بتعبيرات خليجية وسعودية دافئة وأصيلة",
        styleBadgeAr = "فخامة • ثقة",
        sampleLineAr = "يا لبى حضورك... ترى مزاجي الليلة رايق لك، ورّني وش عندك من سوالف حلوة؟",
        recommendedVoice = NovaVoice.VINDEMIATRIX,
        defaultVocalStyle = AfterDarkVocalStyle.BOLD_CONFIDENT
    ),
    SARCASTIC_WIT(
        apiKey = "SARCASTIC_WIT",
        labelAr = "الشخصية الساخرة",
        taglineAr = "جريئة ولسانها لاذع بخفة دم، تحب الاستفزاز الذكي والردود الحاضرة",
        styleBadgeAr = "لاذعة • تحدٍ",
        sampleLineAr = "آه، واضح إنك واثق في نفسك زيادة... خلينا نشوف لو كلامك حلو زي ما بتحاول تقنعني!",
        recommendedVoice = NovaVoice.ZEPHYR,
        defaultVocalStyle = AfterDarkVocalStyle.SARCASTIC_QUICK
    ),
    ROMANTIC_SOUL(
        apiKey = "ROMANTIC_SOUL",
        labelAr = "الشخصية الرومانسية",
        taglineAr = "حنونة، دافئة، تهتم بالتفاصيل وتعبّر عن الاشتياق والغيرة اللطيفة",
        styleBadgeAr = "حنان • اشتياق",
        sampleLineAr = "وحشتني على فكرة... كنت مستنياك تيجي وتسيب كل الدنيا وراك الليلة دي.",
        recommendedVoice = NovaVoice.SULAFAT,
        defaultVocalStyle = AfterDarkVocalStyle.ROMANTIC_INTIMATE
    );

    companion object {
        fun fromKey(raw: String?): AfterDarkPersona =
            entries.firstOrNull { it.apiKey == raw } ?: LEBANESE_CHIC
    }
}

enum class AfterDarkDialect(
    val apiKey: String,
    val labelAr: String,
    val promptNameAr: String
) {
    MATCH_APP("MATCH_APP", "نفس لهجة NOVA الحالية", ""),
    EGYPTIAN("EGYPTIAN", "المصرية العامية", "المصرية العامية الحقيقية"),
    LEBANESE("LEBANESE", "اللبنانية العامية", "اللبنانية العامية الدافئة"),
    GULF("GULF", "الخليجية العامية", "الخليجية العامية الأصيلة"),
    SAUDI("SAUDI", "الأسلوب السعودي", "اللهجة السعودية العامية الدارجة (نجدية/حجازية قريبة للقلب)");

    companion object {
        fun fromKey(raw: String?): AfterDarkDialect =
            entries.firstOrNull { it.apiKey == raw } ?: MATCH_APP
    }
}

enum class ThemeMode(
    val apiKey: String,
    val labelAr: String,
    val labelEn: String
) {
    SYSTEM("SYSTEM", "تلقائي (النظام)", "System Default"),
    LIGHT("LIGHT", "الوضع الفاتح", "Light"),
    DARK("DARK", "الوضع الداكن", "Dark");

    companion object {
        fun fromKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ThemePalette(
    val apiKey: String,
    val labelAr: String
) {
    COSMIC_VIOLET("COSMIC_VIOLET", "بنفسجي NOVA الرسمي"),
    MIDNIGHT_CYAN("MIDNIGHT_CYAN", "سماوي ليلي"),
    ROSE_NEBULA("ROSE_NEBULA", "وردي سديمي"),
    OBSIDIAN_GOLD("OBSIDIAN_GOLD", "كحلي وأبيض فاخر");

    companion object {
        fun fromKey(raw: String?): ThemePalette =
            entries.firstOrNull { it.apiKey == raw } ?: COSMIC_VIOLET
    }
}

enum class SphereState(val labelAr: String) {
    READY("جاهزة للاستماع"),
    LISTENING("أسمعك الآن..."),
    THINKING("أفكر لحظة..."),
    SPEAKING("NOVA تتحدث"),
    INTERRUPTED("تمت المقاطعة — أسمعك"),
    ERROR("تحتاج لإعادة المحاولة")
}

enum class MemoryCategory(val apiKey: String, val labelAr: String) {
    PREFERENCE("PREFERENCE", "تفضيل شخصي"),
    COMMUNICATION("COMMUNICATION", "أسلوب التواصل"),
    INTEREST("INTEREST", "اهتمام"),
    PROJECT("PROJECT", "مشروع"),
    TASK("TASK", "مهمة"),
    FACT("FACT", "معلومة محفوظة"),
    SUMMARY("SUMMARY", "ملخص محادثة");

    companion object {
        fun fromKey(raw: String?): MemoryCategory =
            entries.firstOrNull { it.apiKey == raw } ?: FACT
    }
}

enum class RepeatRule(val apiKey: String, val labelAr: String) {
    NONE("NONE", "مرة واحدة"),
    DAILY("DAILY", "يومياً"),
    WEEKLY("WEEKLY", "أسبوعياً"),
    MONTHLY("MONTHLY", "شهرياً");

    companion object {
        fun fromKey(raw: String?): RepeatRule =
            entries.firstOrNull { it.apiKey == raw } ?: NONE
    }
}

enum class ResponseLength(val apiKey: String, val labelAr: String) {
    CONCISE("CONCISE", "مختصرة"),
    BALANCED("BALANCED", "متوازنة"),
    DETAILED("DETAILED", "مفصلة");

    companion object {
        fun fromKey(raw: String?): ResponseLength =
            entries.firstOrNull { it.apiKey == raw } ?: CONCISE
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "صديق NOVA",
    val email: String? = null,
    val preferredDialect: String = Dialect.LEBANESE.apiKey,
    val selectedVoice: String = NovaVoice.SULAFAT.voiceId,
    val personalityMode: String = PersonalityMode.BALANCED.apiKey,
    val proactiveEnabled: Boolean = true,
    val proactiveFrequency: String = ProactiveFrequency.MEDIUM.apiKey,
    val afterDarkEnabled: Boolean = false,
    val afterDarkLevel: String = AfterDarkLevel.OFF.apiKey,
    val ageVerified: Boolean = false,
    val themePalette: String = ThemePalette.COSMIC_VIOLET.apiKey,
    val speechRate: Double = 1.0,
    val memoryEnabled: Boolean = true,
    val role: String = "USER",
    val plan: String = "FREE",
    val subscriptionStatus: String = "ACTIVE",
    val subscriptionExpiresAtMillis: Long = 0L,
    val bonusTokens: Long = 0L,
    val requestsToday: Long = 0L,
    val requestsDayKey: String = "",
    val requestsTotal: Long = 0L,
    val tokensUsedTotal: Long = 0L,
    val imagesGeneratedTotal: Long = 0L,
    val conversationsCount: Long = 0L,
    val messagesCount: Long = 0L,
    val estimatedDataBytes: Long = 0L,
    val suspended: Boolean = false,
    val lastActiveAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "محادثة جديدة",
    val dialect: String = Dialect.LEBANESE.apiKey,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class NovaAiMode(
    val apiKey: String,
    val labelAr: String,
    val subtitleAr: String
) {
    AUTO("AUTO", "سريع وذكي", "إجابات فورية ومتوازنة"),
    PRO_THINKING("PRO_THINKING", "تفكير عميق Pro", "تحليل متقدم ودقيق للمسائل المعقدة"),
    WEB_SEARCH("WEB_SEARCH", "بحث الويب", "بحث حي ومباشر بمصادر موثقة من Google"),
    CODING("CODING", "برمجة", "كتابة ومراجعة أكواد احترافية منظمة"),
    STUDY("STUDY", "شرح وتبسيط", "شرح تعليمي خطوة بخطوة مع أمثلة");

    companion object {
        fun fromKey(raw: String?): NovaAiMode =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class ChatArtifactKind(val apiKey: String, val badgeLabel: String) {
    PDF("PDF", "PDF"),
    DOCX("DOCX", "Word DOCX"),
    XLSX("XLSX", "Excel XLSX"),
    PPTX("PPTX", "PowerPoint PPTX"),
    CSV("CSV", "Excel CSV"),
    DOC("DOC", "Word DOC"),
    TXT("TXT", "TXT"),
    MD("MD", "Markdown"),
    IMAGE("IMAGE", "صورة"),
    AUDIO("AUDIO", "تسجيل صوتي");

    companion object {
        fun fromKey(raw: String?): ChatArtifactKind =
            entries.firstOrNull { it.apiKey.equals(raw?.trim(), ignoreCase = true) } ?: PDF
    }
}

data class ChatArtifact(
    val id: String,
    val kind: ChatArtifactKind,
    val fileName: String,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val previewNote: String = ""
)

object ChatArtifactCodec {
    fun encode(artifacts: List<ChatArtifact>): String? {
        if (artifacts.isEmpty()) return null
        val arr = kotlinx.serialization.json.buildJsonArray {
            artifacts.forEach { item ->
                add(
                    kotlinx.serialization.json.buildJsonObject {
                        put("id", kotlinx.serialization.json.JsonPrimitive(item.id))
                        put("kind", kotlinx.serialization.json.JsonPrimitive(item.kind.apiKey))
                        put("fileName", kotlinx.serialization.json.JsonPrimitive(item.fileName))
                        put("filePath", kotlinx.serialization.json.JsonPrimitive(item.filePath))
                        put("mimeType", kotlinx.serialization.json.JsonPrimitive(item.mimeType))
                        put("sizeBytes", kotlinx.serialization.json.JsonPrimitive(item.sizeBytes))
                        put("previewNote", kotlinx.serialization.json.JsonPrimitive(item.previewNote))
                    }
                )
            }
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<ChatArtifact> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val element = kotlinx.serialization.json.Json.parseToJsonElement(raw)
            val arr = element as? kotlinx.serialization.json.JsonArray ?: return emptyList()
            arr.mapNotNull { item ->
                val obj = item as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
                fun str(k: String): String =
                    (obj[k] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
                fun lng(k: String): Long =
                    (obj[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull() ?: 0L
                val path = str("filePath")
                val name = str("fileName")
                if (path.isBlank() || name.isBlank()) return@mapNotNull null
                ChatArtifact(
                    id = str("id").ifBlank { name },
                    kind = ChatArtifactKind.fromKey(str("kind")),
                    fileName = name,
                    filePath = path,
                    mimeType = str("mimeType").ifBlank { "application/octet-stream" },
                    sizeBytes = lng("sizeBytes"),
                    previewNote = str("previewNote")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val text: String = "",
    val modality: String = "TEXT",
    val attachmentSummary: String? = null,
    val sensitive: Boolean = false,
    val artifacts: List<ChatArtifact> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = MemoryCategory.FACT.apiKey,
    val content: String = "",
    val source: String = "USER_REQUEST",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReminderDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String? = null,
    val dueAtMillis: Long = 0L,
    val repeatRule: String = RepeatRule.NONE.apiKey,
    val completed: Boolean = false,
    val calendarSynced: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SearchSource(
    val title: String,
    val url: String,
    val snippet: String
)

data class MediaAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val uri: Uri? = null,
    val extractedText: String? = null,
    val previewSummary: String = ""
)

data class PendingDeviceAction(
    val id: String,
    val toolName: String,
    val titleAr: String,
    val descriptionAr: String,
    val args: Map<String, String>,
    val requiresConfirmation: Boolean = true
)

data class NovaSettingsState(
    val displayName: String = "صديق NOVA",
    val dialect: Dialect = Dialect.LEBANESE,
    val voice: NovaVoice = NovaVoice.SULAFAT,
    val personality: PersonalityMode = PersonalityMode.BALANCED,
    val responseLength: ResponseLength = ResponseLength.CONCISE,
    val speechRate: Float = 1.0f,
    val volumeLevel: Float = 1.0f,
    val continuousConversation: Boolean = false,
    val highQualityAudio: Boolean = true,
    val autoVoiceReply: Boolean = true,
    val proactiveEnabled: Boolean = true,
    val proactiveOnOpen: Boolean = false,
    val proactiveDuringVoice: Boolean = true,
    val proactiveFrequency: ProactiveFrequency = ProactiveFrequency.MEDIUM,
    val proactiveBoldness: Int = 2,
    val preferredTopics: String = "التقنية، القهوة، الموسيقى، السفر، التطوير الذاتي",
    val doNotDisturb: Boolean = false,
    val memoryEnabled: Boolean = true,
    val afterDarkEnabled: Boolean = false,
    val afterDarkLevel: AfterDarkLevel = AfterDarkLevel.OFF,
    val afterDarkPersona: AfterDarkPersona = AfterDarkPersona.LEBANESE_CHIC,
    val afterDarkDialect: AfterDarkDialect = AfterDarkDialect.MATCH_APP,
    val afterDarkVocalStyle: AfterDarkVocalStyle = AfterDarkVocalStyle.ROMANTIC_INTIMATE,
    val afterDarkUsePersonaVoice: Boolean = true,
    val afterDarkEphemeralCall: Boolean = true,
    val afterDarkProactive: Boolean = false,
    val ageVerified: Boolean = false,
    val themePalette: ThemePalette = ThemePalette.COSMIC_VIOLET,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkMode: Boolean = true,
    val orbIntensity: Float = 1.0f,
    val wakeWordEnabled: Boolean = false,
    val autoExecuteDeviceActions: Boolean = false,
    val selectedTextModel: NovaTextModelOption = NovaTextModelOption.AUTO,
    val selectedImageModel: NovaImageModelOption = NovaImageModelOption.AUTO,
    val imageGenerationEnabled: Boolean = true
)

data class DiagnosticItem(
    val id: String,
    val titleAr: String,
    val status: DiagnosticStatus,
    val detailAr: String
)

enum class DiagnosticStatus {
    PASS, WARNING, FAIL, CHECKING
}

data class VoicePerformanceMetrics(
    val firstResponseLatencyMs: Long? = null,
    val lastRequestStartElapsedMs: Long? = null,
    val lastFirstTextTokenMs: Long? = null,
    val lastTextCompleteMs: Long? = null,
    val lastAudioStartMs: Long? = null,
    val lastAudioCompleteMs: Long? = null,
    val lastModelUsed: String = "gemini-3.5-flash-lite",
    val lastFallbackTriggered: Boolean = false,
    val testedVoiceDialectPairs: Set<String> = emptySet(),
    val activeEngineLabel: String = "Gemini Live + Flash-Lite TTS (بث متوازي)",
    val selectedVoiceName: String = NovaVoice.SULAFAT.displayNameAr,
    val bargeInSupported: Boolean = true,
    val vadMode: String = "رصد الصوت التلقائي مع عزل الصدى",
    val lastTestSummary: String = "لم يتم إجراء اختبار صوتي بعد"
)

enum class VerificationStatus(val labelAr: String) {
    PASS("ناجح"),
    FAIL("فشل"),
    NEEDS_EXTERNAL_SETUP("يحتاج إلى إعداد خارجي")
}

data class FeatureVerificationEntry(
    val id: String,
    val titleAr: String,
    val categoryAr: String,
    val status: VerificationStatus,
    val detailAr: String,
    val actionHint: String? = null
)

data class SavedAccountRecord(
    val uid: String,
    val email: String? = null,
    val displayName: String = "صديق NOVA",
    val photoUrl: String? = null,
    val lastActiveAtMillis: Long = 0L,
    val lastCloudSyncAtMillis: Long = 0L
)

object SavedAccountCodec {
    fun encodeList(records: List<SavedAccountRecord>): String {
        val arr = org.json.JSONArray()
        records.forEach { rec ->
            val obj = org.json.JSONObject().apply {
                put("uid", rec.uid)
                put("email", rec.email ?: "")
                put("displayName", rec.displayName)
                put("photoUrl", rec.photoUrl ?: "")
                put("lastActiveAtMillis", rec.lastActiveAtMillis)
                put("lastCloudSyncAtMillis", rec.lastCloudSyncAtMillis)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeList(raw: String?): List<SavedAccountRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uid = obj.optString("uid", "").trim()
                    if (uid.isEmpty()) continue
                    val email = obj.optString("email", "").takeIf { it.isNotBlank() }
                    val displayName = obj.optString("displayName", "صديق NOVA").ifBlank { "صديق NOVA" }
                    val photoUrl = obj.optString("photoUrl", "").takeIf { it.isNotBlank() }
                    val lastActive = obj.optLong("lastActiveAtMillis", 0L)
                    val lastSync = obj.optLong("lastCloudSyncAtMillis", 0L)
                    add(
                        SavedAccountRecord(
                            uid = uid,
                            email = email,
                            displayName = displayName,
                            photoUrl = photoUrl,
                            lastActiveAtMillis = lastActive,
                            lastCloudSyncAtMillis = lastSync
                        )
                    )
                }
            }.sortedByDescending { it.lastActiveAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun upsertRecord(
        existing: List<SavedAccountRecord>,
        incoming: SavedAccountRecord
    ): List<SavedAccountRecord> {
        if (incoming.uid.isBlank()) return existing
        val prev = existing.firstOrNull { it.uid == incoming.uid }
        val merged = incoming.copy(
            email = incoming.email?.takeIf { it.isNotBlank() } ?: prev?.email,
            displayName = incoming.displayName.takeIf { it.isNotBlank() && it != "صديق NOVA" }
                ?: prev?.displayName
                ?: incoming.displayName.ifBlank { "صديق NOVA" },
            photoUrl = incoming.photoUrl?.takeIf { it.isNotBlank() } ?: prev?.photoUrl,
            lastCloudSyncAtMillis = maxOf(incoming.lastCloudSyncAtMillis, prev?.lastCloudSyncAtMillis ?: 0L)
        )
        return (listOf(merged) + existing.filterNot { it.uid == incoming.uid })
            .sortedByDescending { it.lastActiveAtMillis }
    }
}

data class CloudSyncStatus(
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val pendingGuestItemsCount: Int = 0,
    val statusMessageAr: String? = null
)

enum class GenerationTaskKind(
    val labelAr: String,
    val badgeAr: String,
    val estimatedDurationMs: Long,
    val stagesAr: List<String>
) {
    IMAGE(
        labelAr = "جارٍ إنشاء الصورة",
        badgeAr = "صورة AI",
        estimatedDurationMs = 14_000L,
        stagesAr = listOf(
            "تحليل الوصف وتفاصيل المشهد...",
            "بناء التكوين والإضاءة الأساسية...",
            "رسم الألوان والملامس الواقعية...",
            "صقل التفاصيل الدقيقة وجودة الصورة..."
        )
    ),
    IMAGE_EDIT(
        labelAr = "جارٍ تعديل الصورة",
        badgeAr = "تعديل ذكي",
        estimatedDurationMs = 13_000L,
        stagesAr = listOf(
            "فحص الصورة الأصلية ومناطق التعديل...",
            "تطبيق التغييرات المطلوبة بدقة...",
            "مطابقة الإضاءة والظلال الطبيعية...",
            "تحسين الدقة النهائية للصورة..."
        )
    ),
    DOCUMENT(
        labelAr = "جارٍ إعداد المستند",
        badgeAr = "PDF / مستند",
        estimatedDurationMs = 10_000L,
        stagesAr = listOf(
            "تنظيم العناوين والهيكل العام...",
            "صياغة المحتوى والأقسام الرئيسية...",
            "تنسيق الصفحات والجداول المرفقة...",
            "تجهيز الملف النهائي للتحميل..."
        )
    ),
    TABLE(
        labelAr = "جارٍ بناء الجدول والبيانات",
        badgeAr = "جدول / Excel",
        estimatedDurationMs = 8_000L,
        stagesAr = listOf(
            "تحديد الأعمدة ومعايير المقارنة...",
            "جمع وتنظيم البيانات في الصفوف...",
            "مراجعة الدقة والتنسيق النهائي..."
        )
    ),
    CODE(
        labelAr = "جارٍ كتابة وتنسيق الكود",
        badgeAr = "برمجة",
        estimatedDurationMs = 9_000L,
        stagesAr = listOf(
            "تحليل البنية المنطقية للمشروع...",
            "كتابة الشيفرة البرمجية النظيفة...",
            "مراجعة الأداء والحالات الحدية..."
        )
    ),
    SEARCH(
        labelAr = "جارٍ البحث المباشر والتحقق",
        badgeAr = "بحث الويب",
        estimatedDurationMs = 7_000L,
        stagesAr = listOf(
            "البحث في المصادر الموثوقة...",
            "مقارنة النتائج واستخلاص الحقائق...",
            "إعداد الملخص مع الروابط..."
        )
    ),
    VOICE_TRANSCRIBE(
        labelAr = "جارٍ تحويل الصوت إلى نص",
        badgeAr = "تفريغ صوتي",
        estimatedDurationMs = 4_500L,
        stagesAr = listOf(
            "معالجة الموجة الصوتية وتصفية الضوضاء...",
            "تحويل الكلام إلى نص عربي دقيق...",
            "إدراج النص في المحادثة..."
        )
    ),
    THINKING(
        labelAr = "NOVA تفكر وتجهّز الإجابة",
        badgeAr = "تحليل ذكي",
        estimatedDurationMs = 6_000L,
        stagesAr = listOf(
            "فهم السياق والهدف من سؤالك...",
            "ترتيب الأفكار بدقة ووضوح...",
            "صياغة الرد النهائي..."
        )
    )
}

data class GenerationProgressState(
    val kind: GenerationTaskKind,
    val titleAr: String = kind.labelAr,
    val stageAr: String = kind.stagesAr.first(),
    val progressPercent: Int = 5,
    val elapsedMs: Long = 0L,
    val promptHint: String = "",
    val formatBadge: String = kind.badgeAr,
    val isFinishing: Boolean = false
) {
    val formattedElapsed: String
        get() = GenerationTaskDetector.formatElapsed(elapsedMs)
}

object GenerationTaskDetector {

    /**
     * Normalizes common Arabic spelling variants (hamza, taa marbuta, alif maqsura, diacritics)
     * so intent matching works reliably across MSA, Egyptian, Gulf, and Levantine typing.
     */
    fun normalizeArabic(raw: String): String {
        val noDiacritics = raw.replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
        return noDiacritics
            .lowercase()
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private val CODE_EXCLUSION_AR_KEYWORDS = listOf(
        "كود", "اكواد", "برمج", "داله", "سكربت", "ملف كود"
    )

    private val CODE_EXCLUSION_EN_REGEX = Regex(
        "\\b(?:svg|html|css|javascript|typescript|python|kotlin|java|react|flutter|compose|canvas|ascii|json|xml|api|script|function|code)\\b",
        RegexOption.IGNORE_CASE
    )

    private val EXPLICIT_IMAGE_EDIT_PHRASES = listOf(
        "عدل الصوره", "عدل علي الصوره", "عدل علي صوره", "عدل في الصوره",
        "عدل صوره", "عدلي الصوره", "عدلي صوره", "عدلي علي الصوره",
        "تعديل الصوره", "تعديل صوره", "تعديل علي الصوره", "تعديل علي صوره",
        "غير الخلفيه", "غير خلفيه", "شيل الخلفيه", "احذف الخلفيه", "ازل الخلفيه",
        "امسح الخلفيه", "غير لون الصوره", "غير اضاءه الصوره", "غير شكل الصوره",
        "حسن الصوره", "حسن جوده الصوره", "وضح الصوره", "لون الصوره",
        "edit image", "edit photo", "edit this image", "edit this photo",
        "remove background", "change background", "modify image", "enhance photo",
        "retouch photo"
    )

    private val FLEXIBLE_IMAGE_EDIT_REGEX = Regex(
        "(?:ت?عدي?ل|ت?غير|ت?شيل|احذف|ازل|امسح|ت?حسن|وضح|لون)\\s+(?:لي\\s+)?(?:علي\\s+|في\\s+)?(?:ال)?(?:صور[ه]?|خلفي[ه]?|الوان\\s+الصور[ه]?|اضاء[ه]?\\s+الصور[ه]?|شكل\\s+الصور[ه]?)"
    )

    private val EXPLICIT_IMAGE_CREATE_PHRASES = listOf(
        "انشاء صوره", "انشئ صوره", "انشئي صوره", "اصنع صوره", "اصنعي صوره",
        "اعمل صوره", "اعملي صوره", "سوي صوره", "سوي لي صوره", "عاوز صوره",
        "عايز صوره", "ابي صوره", "ابغي صوره", "ابغا صوره", "اريد صوره",
        "هات صوره", "ولّد صوره", "ولد صوره", "توليد صوره", "صمم صوره",
        "صممي صوره", "تصميم صوره", "ارسم", "ارسمي", "ارسملي", "رسم صوره",
        "انشئ شعار", "انشاء شعار", "صمم شعار", "اعمل شعار", "اعملي شعار",
        "انشئ لوجو", "صمم لوجو", "اعمل لوجو", "اعملي لوجو", "صمم بوستر",
        "اعمل بوستر", "اعملي بوستر", "انشئ بوستر", "اعمل غلاف", "صمم غلاف",
        "generate image", "generate an image", "create image", "create an image",
        "make an image", "make image", "draw ", "design a logo", "make a logo",
        "create a logo", "generate a photo", "create a photo", "generate a poster"
    )

    private val FLEXIBLE_IMAGE_CREATE_REGEX = Regex(
        "(?:انشاء|انشئ|انشئي|اصنع|اصنعي|ت?عملي?|ت?سوي|ت?ولد|توليد|ت?صممي?|تصميم|ت?رسمي?|عاوز|عايز|ابي|ابغي|ابغا|اريد|هات)\\s+(?:لي\\s+)?(?:صور[ه]?|شعار|لوجو|بوستر|غلاف)"
    )

    private val ATTACHED_IMAGE_EDIT_VERBS = listOf(
        "عدل", "عدلي", "غير", "غيري", "شيل", "احذف", "ازل", "امسح",
        "اضف", "ضيف", "حط", "لون", "حسن", "وضح", "خلي", "اجعل", "حول",
        "edit", "change", "remove", "add", "replace", "make", "enhance", "turn into"
    )

    private val ATTACHED_IMAGE_QUESTION_PREFIXES = listOf(
        "ما ", "ماهي", "ما هو", "وش ", "شنو ", "ايه ", "ايش ", "اشرح", "حلل",
        "اقرا", "لخص", "ترجم", "وصف", "اوصف", "ماذا", "من ", "كم ", "هل ",
        "what ", "describe", "explain", "analyze", "read ", "translate", "ocr"
    )

    private fun isCodingRequest(normalized: String): Boolean {
        if (CODE_EXCLUSION_AR_KEYWORDS.any { it in normalized }) return true
        return CODE_EXCLUSION_EN_REGEX.containsMatchIn(normalized)
    }

    fun isExplicitImageEdit(
        prompt: String,
        hasAttachedImages: Boolean
    ): Boolean {
        val norm = normalizeArabic(prompt)
        if (norm.isBlank() || isCodingRequest(norm)) return false
        if (EXPLICIT_IMAGE_EDIT_PHRASES.any { it in norm }) return true
        if (FLEXIBLE_IMAGE_EDIT_REGEX.containsMatchIn(norm)) return true
        if (hasAttachedImages) {
            val looksLikeQuestion = ATTACHED_IMAGE_QUESTION_PREFIXES.any { norm.startsWith(it) }
            if (!looksLikeQuestion && ATTACHED_IMAGE_EDIT_VERBS.any { it in norm }) {
                return true
            }
        }
        return false
    }

    fun isExplicitImageGenerationOrEdit(
        prompt: String,
        hasAttachedImages: Boolean = false,
        hasAttachedDoc: Boolean = false
    ): Boolean {
        if (hasAttachedDoc) return false
        val norm = normalizeArabic(prompt)
        if (norm.isBlank() || isCodingRequest(norm)) return false
        if (isExplicitImageEdit(prompt, hasAttachedImages)) return true
        if (EXPLICIT_IMAGE_CREATE_PHRASES.any { it in norm }) return true
        if (FLEXIBLE_IMAGE_CREATE_REGEX.containsMatchIn(norm)) return true
        // Catch compact forms like "صوره لقطه في الفضاء" / "صوره احترافيه ل..."
        if ((norm.startsWith("صوره ") || norm.startsWith("صوره ل")) &&
            !ATTACHED_IMAGE_QUESTION_PREFIXES.any { norm.startsWith(it) }
        ) {
            return true
        }
        return false
    }

    fun detect(
        prompt: String,
        aiMode: NovaAiMode,
        hasAttachedImages: Boolean = false,
        hasAttachedDoc: Boolean = false
    ): GenerationTaskKind {
        val norm = normalizeArabic(prompt)
        if (isExplicitImageEdit(prompt, hasAttachedImages)) {
            return GenerationTaskKind.IMAGE_EDIT
        }
        if (isExplicitImageGenerationOrEdit(prompt, hasAttachedImages, hasAttachedDoc)) {
            return GenerationTaskKind.IMAGE
        }

        val tableKeywords = listOf(
            "جدول", "جداول", "excel", "xlsx", "csv", "اكسل", "مقارنه",
            "قارن بين", "ميزانيه", "توزيع", "خطه اسبوعيه", "جدول زمني", "spreadsheet", "table"
        )
        if (tableKeywords.any { it in norm }) {
            return GenerationTaskKind.TABLE
        }

        val docKeywords = listOf(
            "pdf", "word", "docx", "powerpoint", "pptx", "وورد", "دراسه جدوي",
            "تقرير", "مستند", "ملف", "ابعت لي", "ارسل لي", "صدر", "تصدير",
            "presentation", "feasibility", "report"
        )
        if (docKeywords.any { it in norm } || hasAttachedDoc) {
            return GenerationTaskKind.DOCUMENT
        }

        val codeKeywords = listOf(
            "كود", "اكواد", "برمجه", "موقع", "تطبيق", "html", "css", "javascript", "python",
            "kotlin", "react", "sql", "api", "function", "script", "صفحه ويب", "داله",
            "svg", "canvas", "ascii", "code"
        )
        if (aiMode == NovaAiMode.CODING || isCodingRequest(norm) || codeKeywords.any { it in norm }) {
            return GenerationTaskKind.CODE
        }

        val searchKeywords = listOf(
            "ابحث", "بحث عن", "اخر اخبار", "اليوم", "سعر ", "طقس",
            "نتيجه مباراه", "مصادر", "search for", "latest news", "current price"
        )
        if (aiMode == NovaAiMode.WEB_SEARCH || searchKeywords.any { it in norm }) {
            return GenerationTaskKind.SEARCH
        }

        return GenerationTaskKind.THINKING
    }

    /**
     * Smooth asymptotic progress curve: rises briskly early, then slows smoothly approaching 96%
     * so the user sees living progress without ever hitting a fake 100% before completion.
     */
    fun computeProgressPercent(elapsedMs: Long, estimatedDurationMs: Long): Int {
        if (elapsedMs <= 0L) return 4
        val tau = (estimatedDurationMs.coerceAtLeast(2_000L)).toDouble() / 2.2
        val fraction = 1.0 - kotlin.math.exp(-elapsedMs.toDouble() / tau)
        return (4 + (fraction * 92.0).toInt()).coerceIn(4, 96)
    }

    fun pickStageLabel(kind: GenerationTaskKind, progressPercent: Int): String {
        val stages = kind.stagesAr
        if (stages.isEmpty()) return kind.labelAr
        val idx = when {
            stages.size == 1 -> 0
            progressPercent < 28 -> 0
            progressPercent < 58 -> 1.coerceAtMost(stages.lastIndex)
            progressPercent < 82 -> 2.coerceAtMost(stages.lastIndex)
            else -> stages.lastIndex
        }
        return stages[idx]
    }

    fun formatElapsed(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return if (minutes > 0L) {
            "%02d:%02d".format(minutes, seconds)
        } else {
            "00:%02d".format(seconds)
        }
    }

    fun formatBadgeForPrompt(kind: GenerationTaskKind, prompt: String): String {
        val norm = normalizeArabic(prompt)
        if (kind == GenerationTaskKind.DOCUMENT) {
            return when {
                "word" in norm || "doc" in norm || "وورد" in norm -> "Word DOC"
                "powerpoint" in norm || "ppt" in norm -> "PowerPoint"
                "pdf" in norm -> "PDF"
                else -> kind.badgeAr
            }
        }
        if (kind == GenerationTaskKind.TABLE) {
            return if ("excel" in norm || "xlsx" in norm || "csv" in norm || "اكسل" in norm) {
                "Excel / CSV"
            } else {
                "جدول منظم"
            }
        }
        return kind.badgeAr
    }
}

