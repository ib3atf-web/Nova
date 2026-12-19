package com.example.studio

import com.example.ai.NovaModelRouter
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

enum class CodingStackOption(
    val labelAr: String,
    val projectType: StudioProjectType,
    val fileTemplateCue: String
) {
    ANDROID_COMPOSE(
        labelAr = "Android (Kotlin + Compose)",
        projectType = StudioProjectType.ANDROID_KOTLIN,
        fileTemplateCue = "Provide clean Kotlin/Jetpack Compose MVVM files such as app/src/main/java/com/example/MainActivity.kt, ui/MainScreen.kt, ui/MainViewModel.kt, and app/build.gradle.kts."
    ),
    WEB_JS_APP(
        labelAr = "تطبيق ويب (HTML/CSS/JS)",
        projectType = StudioProjectType.WEB_APP,
        fileTemplateCue = "Provide complete runnable web app files: index.html, styles.css, app.js."
    )
}

data class CodeDiagnosticItem(
    val filePath: String,
    val isError: Boolean,
    val messageAr: String
)

data class FileDiffSummary(
    val path: String,
    val addedLines: Int,
    val removedLines: Int
)

data class CodingModificationResult(
    val project: StudioProject,
    val explanationAr: String,
    val diffs: List<FileDiffSummary>
)

class CodingWorkspaceEngine {

    suspend fun generateCodeProject(
        prompt: String,
        stack: CodingStackOption,
        projectId: String
    ): Result<StudioProject> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى وصف المشروع البرمجي المطلوب."))
        }
        val sys = """
            You are a principal software architect specializing in Kotlin/Jetpack Compose Android apps and modern HTML/JS web apps.
            Write complete, idiomatic, compilable source files without placeholders or TODO stubs.
            Strictly output using ===PROJECT_TITLE===, ===PROJECT_SUMMARY===, and ===FILE: path=== ... ===END_FILE=== markers.
        """.trimIndent()
        val user = """
            Create a complete multi-file software project for: $cleanPrompt
            Target stack: ${stack.labelAr}
            File organization requirement: ${stack.fileTemplateCue}
            
            Format strictly:
            ===PROJECT_TITLE===
            <short title>
            ===PROJECT_SUMMARY===
            <short Arabic architecture summary>
            ===FILE: <relative/path>===
            <full file code>
            ===END_FILE===
        """.trimIndent()

        return runCodeAi(sys, user, projectId, cleanPrompt, stack.projectType, existing = null)
            .map { it.project }
    }

    suspend fun modifyOrExplainProject(
        project: StudioProject,
        activeFilePath: String,
        instruction: String
    ): Result<CodingModificationResult> {
        val cleanInst = instruction.trim()
        if (cleanInst.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الأمر أو السؤال البرمجي."))
        }
        val filesCtx = project.files.joinToString("\n\n") { f ->
            "===EXISTING_FILE: ${f.path}===\n${f.content}\n===END_EXISTING==="
        }
        val sys = """
            You are a senior software engineer performing code review, bug fixes, refactoring, or tests on an existing project.
            If explaining code without changing files, repeat the files unchanged or omit FILE blocks and put your detailed Arabic explanation inside ===PROJECT_SUMMARY===.
            If modifying code, output complete updated files inside ===FILE: <path>=== ... ===END_FILE=== and summarize every change in Arabic inside ===PROJECT_SUMMARY===.
        """.trimIndent()
        val user = """
            Current active file: $activeFilePath
            Project files:
            $filesCtx
            
            Developer request:
            $cleanInst
        """.trimIndent()

        return runCodeAi(sys, user, project.id, project.prompt, project.type, existing = project)
    }

    private suspend fun runCodeAi(
        systemInstruction: String,
        userPrompt: String,
        projectId: String,
        originalPrompt: String,
        projectType: StudioProjectType,
        existing: StudioProject?
    ): Result<CodingModificationResult> {
        val candidates = listOf(
            NovaModelRouter.MODEL_HYDROGEN to ThinkingLevel.HIGH,
            NovaModelRouter.MODEL_FLASH_3_8 to ThinkingLevel.MEDIUM,
            NovaModelRouter.MODEL_FLASH_LITE to ThinkingLevel.MINIMAL
        )
        var lastErr: Exception? = null
        for ((modelId, thinking) in candidates) {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelId,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = thinking }
                        temperature = 0.25f
                        maxOutputTokens = 8192
                    },
                    systemInstruction = content { text(systemInstruction) }
                )
                val response = withTimeout(60_000L) { model.generateContent(userPrompt) }
                val raw = response.text.orEmpty()
                if (raw.isBlank()) continue
                val parsed = WebsiteBuilderEngine.parseMultiFileProjectOutput(
                    raw = raw,
                    projectId = projectId,
                    prompt = originalPrompt,
                    modelUsed = modelId,
                    existingProject = existing
                ).copy(type = projectType)

                val finalProject = if (parsed.files.isEmpty() && existing != null) {
                    existing.copy(summaryAr = parsed.summaryAr.ifBlank { raw.take(1600) }, modelUsed = modelId, updatedAtMillis = System.currentTimeMillis())
                } else {
                    parsed
                }
                if (finalProject.files.isNotEmpty()) {
                    val diffs = computeFileDiffs(existing?.files.orEmpty(), finalProject.files)
                    val summary = Regex("===PROJECT_SUMMARY===\\s*\\n([\\s\\S]*?)(?====FILE:|\\z)")
                        .find(raw)?.groupValues?.getOrNull(1)?.trim()
                        ?: finalProject.summaryAr
                    return Result.success(
                        CodingModificationResult(
                            project = finalProject,
                            explanationAr = summary,
                            diffs = diffs
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = e
            }
        }
        return Result.failure(lastErr ?: IllegalStateException("تعذّر معالجة الطلب البرمجي."))
    }

    companion object {
        fun computeFileDiffs(
            before: List<StudioProjectFile>,
            after: List<StudioProjectFile>
        ): List<FileDiffSummary> {
            val beforeMap = before.associateBy { it.path }
            return after.mapNotNull { newFile ->
                val oldLines = beforeMap[newFile.path]?.content?.lines().orEmpty()
                val newLines = newFile.content.lines()
                if (oldLines == newLines) return@mapNotNull null
                val oldSet = oldLines.groupingBy { it }.eachCount()
                val newSet = newLines.groupingBy { it }.eachCount()
                val added = (newLines.size - oldLines.count { it in newSet }).coerceAtLeast(0)
                val removed = (oldLines.size - newLines.count { it in oldSet }).coerceAtLeast(0)
                FileDiffSummary(
                    path = newFile.path,
                    addedLines = if (added == 0 && removed == 0) newLines.size else added,
                    removedLines = removed
                )
            }
        }

        fun runStaticCodeChecks(files: List<StudioProjectFile>): List<CodeDiagnosticItem> {
            val out = mutableListOf<CodeDiagnosticItem>()
            files.forEach { file ->
                val path = file.path
                val text = file.content
                if (text.isBlank()) {
                    out.add(CodeDiagnosticItem(path, isError = true, messageAr = "الملف فارغ."))
                    return@forEach
                }
                if (Regex("\\bTODO\\b|\\bFIXME\\b").containsMatchIn(text)) {
                    out.add(CodeDiagnosticItem(path, isError = false, messageAr = "يحتوي على تعليقات TODO/FIXME غير مكتملة."))
                }
                val lower = path.lowercase()
                if (lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".js") || lower.endsWith(".css") || lower.endsWith(".json")) {
                    val braceDelta = checkDelimiterBalance(text, '{', '}')
                    val parenDelta = checkDelimiterBalance(text, '(', ')')
                    if (braceDelta != 0) {
                        out.add(CodeDiagnosticItem(path, isError = true, messageAr = "عدم توازن في الأقواس المعقوفة {} (فرق: $braceDelta)."))
                    }
                    if (parenDelta != 0) {
                        out.add(CodeDiagnosticItem(path, isError = true, messageAr = "عدم توازن في الأقواس الدائرية () (فرق: $parenDelta)."))
                    }
                }
                if (lower.endsWith(".json")) {
                    val trimmed = text.trim()
                    if (!(trimmed.startsWith("{") && trimmed.endsWith("}")) && !(trimmed.startsWith("[") && trimmed.endsWith("]"))) {
                        out.add(CodeDiagnosticItem(path, isError = true, messageAr = "بنية JSON غير صالحة (لا تبدأ/تنتهي بـ {} أو [])."))
                    }
                }
                if (out.none { it.filePath == path }) {
                    out.add(CodeDiagnosticItem(path, isError = false, messageAr = "البنية والأقواس سليمة (${text.lines().size} سطر)."))
                }
            }
            return out
        }

        private fun checkDelimiterBalance(text: String, open: Char, close: Char): Int {
            var depth = 0
            var inSingleQuote = false
            var inDoubleQuote = false
            var escaped = false
            for (ch in text) {
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    continue
                }
                if (ch == '"' && !inSingleQuote) {
                    inDoubleQuote = !inDoubleQuote
                    continue
                }
                if (ch == '\'' && !inDoubleQuote) {
                    inSingleQuote = !inSingleQuote
                    continue
                }
                if (!inSingleQuote && !inDoubleQuote) {
                    if (ch == open) depth++ else if (ch == close) depth--
                }
            }
            return depth
        }
    }
}
