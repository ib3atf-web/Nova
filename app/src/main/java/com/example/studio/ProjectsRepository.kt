package com.example.studio

import android.content.Context
import com.example.domain.ChatArtifact
import com.example.domain.ChatArtifactKind
import com.example.file_analysis.DocumentExportEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Serializable
enum class StudioProjectType(val labelAr: String) {
    WEBSITE("موقع ويب تفاعلي"),
    ANDROID_KOTLIN("مشروع أندرويد Kotlin/Compose"),
    WEB_APP("تطبيق ويب JS/HTML")
}

@Serializable
data class StudioProjectFile(
    val path: String,
    val content: String
)

@Serializable
data class StudioProject(
    val id: String,
    val title: String,
    val prompt: String,
    val type: StudioProjectType,
    val files: List<StudioProjectFile>,
    val entryFilePath: String = "index.html",
    val summaryAr: String = "",
    val modelUsed: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

class ProjectsRepository(private val appContext: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private fun projectsDir(): File = File(appContext.filesDir, "nova_projects").apply { mkdirs() }
    private fun indexFile(): File = File(projectsDir(), "projects_index.json")

    private val _projects = MutableStateFlow<List<StudioProject>>(loadFromDisk())
    val projects: StateFlow<List<StudioProject>> = _projects.asStateFlow()

    fun saveOrUpdateProject(project: StudioProject): StudioProject {
        val clean = project.copy(
            title = project.title.trim().ifBlank { "مشروع NOVA" }.take(80),
            updatedAtMillis = System.currentTimeMillis()
        )
        val without = _projects.value.filterNot { it.id == clean.id }
        val updated = listOf(clean) + without
        persist(updated)
        _projects.value = updated
        return clean
    }

    fun deleteProject(projectId: String) {
        val next = _projects.value.filterNot { it.id == projectId }
        persist(next)
        _projects.value = next
    }

    fun getProject(projectId: String): StudioProject? =
        _projects.value.firstOrNull { it.id == projectId }

    fun newProjectId(prefix: String = "proj"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    fun exportProjectAsZipArtifact(project: StudioProject): Result<ChatArtifact> {
        return try {
            val exportsDir = File(appContext.filesDir, "exports").apply { mkdirs() }
            val safeName = project.title
                .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
                .trim('_')
                .ifBlank { "NOVA_Project" }
                .take(36)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val zipName = "${safeName}_$stamp.zip"
            val zipFile = File(exportsDir, zipName)

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                project.files.forEach { file ->
                    val entryPath = file.path.trimStart('/').ifBlank { "file.txt" }
                    zos.putNextEntry(ZipEntry(entryPath))
                    zos.write(file.content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            Result.success(
                ChatArtifact(
                    id = "zip_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    kind = ChatArtifactKind.DOC,
                    fileName = zipName,
                    filePath = zipFile.absolutePath,
                    mimeType = "application/zip",
                    sizeBytes = zipFile.length(),
                    previewNote = "${project.files.size} ملفات مضغوطة (ZIP)"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveZipToDeviceDownloads(artifact: ChatArtifact): Result<String> =
        DocumentExportEngine.saveArtifactToDeviceDownloads(appContext, artifact)

    fun shareZipArtifact(artifact: ChatArtifact): Result<Unit> =
        DocumentExportEngine.shareArtifactIntent(appContext, artifact)

    private fun loadFromDisk(): List<StudioProject> {
        val file = indexFile()
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<StudioProject>>(file.readText(Charsets.UTF_8))
                .sortedByDescending { it.updatedAtMillis }
        }.getOrDefault(emptyList())
    }

    private fun persist(list: List<StudioProject>) {
        runCatching {
            indexFile().writeText(json.encodeToString(list), Charsets.UTF_8)
        }
    }
}
