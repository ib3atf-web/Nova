package com.example.studio

import com.example.ai.NovaModelRouter
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

enum class WebsiteTemplatePreset(
    val labelAr: String,
    val promptHint: String
) {
    SAAS("شركة / منصة SaaS", "modern SaaS landing page with hero, features grid, pricing cards, testimonials, FAQ accordion, and contact form"),
    STORE("متجر إلكتروني", "e-commerce storefront with interactive product category filter, search, working shopping cart drawer, and checkout modal"),
    PORTFOLIO("معرض أعمال", "creative portfolio with project showcase cards, filterable gallery, skills timeline, and interactive contact modal"),
    LANDING("صفحة هبوط إعلانية", "high-converting product launch landing page with animated stats counter, benefits section, and lead capture form"),
    DASHBOARD("لوحة تحكم تفاعلية", "interactive analytics dashboard with KPI cards, filterable data table, SVG charts, and dark/light theme toggle")
}

data class WebsiteGenerationResult(
    val project: StudioProject,
    val changedPaths: List<String>
)

class WebsiteBuilderEngine {

    suspend fun generateWebsite(
        prompt: String,
        template: WebsiteTemplatePreset,
        arabicRtl: Boolean,
        projectId: String
    ): Result<WebsiteGenerationResult> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى وصف الموقع المطلوب أولاً."))
        }
        val dirSpec = if (arabicRtl) "Arabic RTL (`dir=\"rtl\" lang=\"ar\"`) using clean Arabic system/web-safe typography" else "English LTR (`dir=\"ltr\" lang=\"en\"`)"

        val systemInstruction = """
            You are a senior full-stack front-end engineer building complete, responsive, production-grade static websites using pure HTML5, modern CSS3, and vanilla JavaScript.
            Never use placeholders like TODO or "..." or unfinished stub functions. Every interactive button, modal, tab, menu, and form must actually work in JavaScript inside the browser.
            Keep external network dependencies optional (gracefully use CSS gradients, inline SVG icons, and system fonts so preview renders reliably offline/sandboxed).
            Link CSS as `<link rel="stylesheet" href="styles.css">` and JS as `<script src="app.js" defer></script>` in `index.html`.
        """.trimIndent()

        val fullPrompt = """
            Build a complete multi-file website for: $cleanPrompt
            Template style: ${template.promptHint}
            Language & layout direction: $dirSpec
            
            Output strictly using this exact file marker format without extra prose outside the markers:
            ===PROJECT_TITLE===
            <short title>
            ===PROJECT_SUMMARY===
            <one short Arabic sentence describing what was built>
            ===FILE: index.html===
            <complete HTML5 document>
            ===END_FILE===
            ===FILE: styles.css===
            <complete modern responsive CSS including mobile media queries and glass/modern polish>
            ===END_FILE===
            ===FILE: app.js===
            <complete interactive JavaScript handling UI state, forms, filters, theme toggle, modals>
            ===END_FILE===
        """.trimIndent()

        return runGeneration(
            systemInstruction = systemInstruction,
            userPrompt = fullPrompt,
            projectId = projectId,
            originalPrompt = cleanPrompt,
            existingProject = null
        )
    }

    suspend fun refineWebsite(
        existingProject: StudioProject,
        refinementInstruction: String
    ): Result<WebsiteGenerationResult> {
        val cleanEdit = refinementInstruction.trim()
        if (cleanEdit.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة التعديل المطلوب على الموقع."))
        }
        val filesContext = existingProject.files.joinToString("\n\n") { f ->
            "===EXISTING_FILE: ${f.path}===\n${f.content}\n===END_EXISTING==="
        }
        val systemInstruction = """
            You are a senior front-end engineer updating an existing multi-file website cleanly.
            Preserve working sections and only upgrade/modify what the user asked for. Output the full updated content of every file in the project using the ===FILE: ...=== markers.
        """.trimIndent()

        val fullPrompt = """
            Existing website files:
            $filesContext
            
            User modification request:
            $cleanEdit
            
            Return updated project using the exact format:
            ===PROJECT_TITLE===
            ${existingProject.title}
            ===PROJECT_SUMMARY===
            <Arabic summary of modifications applied>
            ===FILE: index.html===
            ...
            ===END_FILE===
            ===FILE: styles.css===
            ...
            ===END_FILE===
            ===FILE: app.js===
            ...
            ===END_FILE===
        """.trimIndent()

        return runGeneration(
            systemInstruction = systemInstruction,
            userPrompt = fullPrompt,
            projectId = existingProject.id,
            originalPrompt = existingProject.prompt,
            existingProject = existingProject
        )
    }

    private suspend fun runGeneration(
        systemInstruction: String,
        userPrompt: String,
        projectId: String,
        originalPrompt: String,
        existingProject: StudioProject?
    ): Result<WebsiteGenerationResult> {
        val candidates = listOf(
            NovaModelRouter.MODEL_HYDROGEN to ThinkingLevel.MEDIUM,
            NovaModelRouter.MODEL_FLASH_3_8 to ThinkingLevel.LOW,
            NovaModelRouter.MODEL_FLASH_LITE to ThinkingLevel.MINIMAL
        )
        var lastError: Exception? = null
        for ((modelId, thinking) in candidates) {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelId,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = thinking }
                        temperature = 0.45f
                        maxOutputTokens = 8192
                    },
                    systemInstruction = com.google.firebase.ai.type.content { text(systemInstruction) }
                )
                val response = withTimeout(55_000L) { model.generateContent(userPrompt) }
                val raw = response.text.orEmpty()
                val parsed = parseMultiFileProjectOutput(
                    raw = raw,
                    projectId = projectId,
                    prompt = originalPrompt,
                    modelUsed = modelId,
                    existingProject = existingProject
                )
                if (parsed.files.isNotEmpty()) {
                    val prevMap = existingProject?.files?.associateBy { it.path }.orEmpty()
                    val changed = parsed.files.filter { prevMap[it.path]?.content != it.content }.map { it.path }
                    return Result.success(WebsiteGenerationResult(project = parsed, changedPaths = changed))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        return Result.failure(lastError ?: IllegalStateException("تعذّر إنشاء ملفات الموقع."))
    }

    companion object {
        private val FILE_BLOCK_REGEX = Regex(
            pattern = "===FILE:\\s*([^=\\r\\n]+?)===\\s*\\n([\\s\\S]*?)===END_FILE===",
            options = setOf(RegexOption.MULTILINE)
        )
        private val CODE_FENCE_FILE_REGEX = Regex(
            pattern = "```(html|css|js|javascript)\\s*\\n([\\s\\S]*?)```",
            options = setOf(RegexOption.IGNORE_CASE)
        )

        fun parseMultiFileProjectOutput(
            raw: String,
            projectId: String,
            prompt: String,
            modelUsed: String,
            existingProject: StudioProject? = null
        ): StudioProject {
            val titleMatch = Regex("===PROJECT_TITLE===\\s*\\n([^\\r\\n=]+)").find(raw)?.groupValues?.getOrNull(1)?.trim()
            val summaryMatch = Regex("===PROJECT_SUMMARY===\\s*\\n([^\\r\\n=]+)").find(raw)?.groupValues?.getOrNull(1)?.trim()

            val extracted = mutableListOf<StudioProjectFile>()
            FILE_BLOCK_REGEX.findAll(raw).forEach { m ->
                val path = m.groupValues[1].trim().removePrefix("./")
                val body = stripOuterCodeFence(m.groupValues[2].trim())
                if (path.isNotBlank() && body.isNotBlank()) {
                    extracted.add(StudioProjectFile(path = path, content = body))
                }
            }

            if (extracted.isEmpty()) {
                CODE_FENCE_FILE_REGEX.findAll(raw).forEach { m ->
                    val lang = m.groupValues[1].lowercase()
                    val body = m.groupValues[2].trim()
                    val path = when (lang) {
                        "html" -> "index.html"
                        "css" -> "styles.css"
                        else -> "app.js"
                    }
                    if (body.isNotBlank() && extracted.none { it.path == path }) {
                        extracted.add(StudioProjectFile(path = path, content = body))
                    }
                }
            }

            // Merge with existing files if refining and a file wasn't touched
            val finalFiles = if (existingProject != null && extracted.isNotEmpty()) {
                val updatedMap = existingProject.files.associateBy { it.path }.toMutableMap()
                extracted.forEach { updatedMap[it.path] = it }
                updatedMap.values.toList()
            } else {
                extracted
            }

            val entry = finalFiles.firstOrNull { it.path.equals("index.html", ignoreCase = true) }?.path
                ?: finalFiles.firstOrNull()?.path
                ?: "index.html"

            return StudioProject(
                id = projectId,
                title = titleMatch ?: existingProject?.title ?: prompt.take(40).ifBlank { "موقع NOVA" },
                prompt = prompt,
                type = StudioProjectType.WEBSITE,
                files = finalFiles,
                entryFilePath = entry,
                summaryAr = summaryMatch ?: existingProject?.summaryAr ?: "تم بناء مشروع ويب متكامل متعدد الملفات.",
                modelUsed = modelUsed,
                updatedAtMillis = System.currentTimeMillis()
            )
        }

        private fun stripOuterCodeFence(text: String): String {
            val trimmed = text.trim()
            if (!trimmed.startsWith("```")) return trimmed
            val lines = trimmed.lines()
            if (lines.size >= 2 && lines.last().trim().startsWith("```")) {
                return lines.drop(1).dropLast(1).joinToString("\n").trim()
            }
            return trimmed
        }
    }
}
