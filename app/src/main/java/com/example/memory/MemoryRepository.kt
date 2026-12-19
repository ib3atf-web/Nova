package com.example.memory

import com.example.data.local.LocalMemoryEntity
import com.example.data.local.NovaDao
import com.example.data.remote.FirestoreRepository
import com.example.domain.MemoryCategory
import com.example.domain.MemoryDoc
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MemoryRepository(
    private val dao: NovaDao,
    private val firestore: FirestoreRepository?,
    private val userId: String,
    private val isCloudAuthenticated: Boolean
) {
    fun observeMemories(): Flow<List<MemoryDoc>> {
        return if (isCloudAuthenticated && firestore != null) {
            firestore.observeMemories(userId)
        } else {
            dao.observeMemories(userId).map { list ->
                list.map {
                    MemoryDoc(
                        id = it.id,
                        userId = it.userId,
                        category = it.category,
                        content = it.content,
                        source = it.source
                    )
                }
            }
        }
    }

    suspend fun getMemoriesSnapshot(): List<MemoryDoc> {
        return dao.getMemoriesOnce(userId).map {
            MemoryDoc(
                id = it.id,
                userId = it.userId,
                category = it.category,
                content = it.content,
                source = it.source
            )
        }
    }

    suspend fun saveMemory(
        category: MemoryCategory,
        content: String,
        source: String = "USER_REQUEST",
        existingId: String? = null,
        memoryEnabled: Boolean = true,
        afterDarkActive: Boolean = false
    ): Result<String> {
        if (!memoryEnabled) {
            return Result.failure(IllegalStateException("الذاكرة طويلة الأمد معطلة في الإعدادات."))
        }
        if (afterDarkActive) {
            return Result.failure(IllegalStateException("لحماية خصوصيتك، لا يتم حفظ محتوى وضع After Dark تلقائياً في الذاكرة."))
        }
        val clean = content.trim().take(1000)
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("محتوى الذاكرة فارغ."))
        }
        val id = existingId ?: "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        dao.upsertMemory(
            LocalMemoryEntity(
                id = id,
                userId = userId,
                category = category.apiKey,
                content = clean,
                source = source,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        if (isCloudAuthenticated && firestore != null) {
            val remote = firestore.saveMemory(id, category, clean, source)
            if (remote.isFailure) return Result.failure(remote.exceptionOrNull()!!)
        }
        return Result.success(id)
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        dao.deleteMemory(userId, memoryId)
        if (isCloudAuthenticated && firestore != null) {
            return firestore.deleteMemory(memoryId)
        }
        return Result.success(Unit)
    }

    suspend fun clearAllMemories(): Result<Unit> {
        val current = dao.getMemoriesOnce(userId)
        dao.clearMemories(userId)
        if (isCloudAuthenticated && firestore != null) {
            current.forEach { firestore.deleteMemory(it.id) }
        }
        return Result.success(Unit)
    }
}
