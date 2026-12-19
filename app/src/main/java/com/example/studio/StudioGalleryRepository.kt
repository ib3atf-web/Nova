package com.example.studio

import android.content.Context
import android.graphics.Bitmap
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

@Serializable
data class StudioGalleryItem(
    val id: String,
    val title: String,
    val prompt: String,
    val kind: String = "IMAGE", // IMAGE or LOGO
    val filePath: String,
    val modelUsed: String,
    val aspectRatioLabel: String = "1:1",
    val resolutionLabel: String = "1K",
    val paletteHexes: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun toChatArtifact(): ChatArtifact = ChatArtifact(
        id = id,
        kind = ChatArtifactKind.IMAGE,
        fileName = File(filePath).name,
        filePath = filePath,
        mimeType = "image/png",
        sizeBytes = File(filePath).let { if (it.exists()) it.length() else 0L },
        previewNote = "$aspectRatioLabel • $resolutionLabel"
    )
}

class StudioGalleryRepository(private val appContext: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private fun galleryDir(): File = File(appContext.filesDir, "nova_gallery").apply { mkdirs() }
    private fun indexFile(): File = File(galleryDir(), "gallery_index.json")

    private val _items = MutableStateFlow<List<StudioGalleryItem>>(loadFromDisk())
    val items: StateFlow<List<StudioGalleryItem>> = _items.asStateFlow()

    fun saveGeneratedImage(
        bitmap: Bitmap,
        title: String,
        prompt: String,
        kind: String = "IMAGE",
        modelUsed: String,
        aspectRatioLabel: String = "1:1",
        resolutionLabel: String = "1K",
        paletteHexes: List<String> = emptyList()
    ): Result<StudioGalleryItem> {
        return try {
            val id = "gal_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val prefix = if (kind == "LOGO") "NOVA_Logo" else "NOVA_Studio"
            val outFile = File(galleryDir(), "${prefix}_${stamp}_$id.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            val newItem = StudioGalleryItem(
                id = id,
                title = title.trim().ifBlank { if (kind == "LOGO") "شعار NOVA" else "تصميم NOVA" }.take(80),
                prompt = prompt.trim().take(600),
                kind = kind,
                filePath = outFile.absolutePath,
                modelUsed = modelUsed,
                aspectRatioLabel = aspectRatioLabel,
                resolutionLabel = resolutionLabel,
                paletteHexes = paletteHexes,
                createdAtMillis = System.currentTimeMillis()
            )
            val updated = listOf(newItem) + _items.value
            persistIndex(updated)
            _items.value = updated
            Result.success(newItem)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteItem(id: String) {
        val current = _items.value
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        val next = current.filterNot { it.id == id }
        persistIndex(next)
        _items.value = next
    }

    fun saveToDevicePictures(item: StudioGalleryItem): Result<String> =
        DocumentExportEngine.saveArtifactToDeviceDownloads(appContext, item.toChatArtifact())

    fun shareItem(item: StudioGalleryItem): Result<Unit> =
        DocumentExportEngine.shareArtifactIntent(appContext, item.toChatArtifact())

    private fun loadFromDisk(): List<StudioGalleryItem> {
        val file = indexFile()
        if (!file.exists()) return emptyList()
        return runCatching {
            val decoded = json.decodeFromString<List<StudioGalleryItem>>(file.readText(Charsets.UTF_8))
            decoded.filter { File(it.filePath).exists() }
                .sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    private fun persistIndex(list: List<StudioGalleryItem>) {
        runCatching {
            indexFile().writeText(json.encodeToString(list), Charsets.UTF_8)
        }
    }
}
