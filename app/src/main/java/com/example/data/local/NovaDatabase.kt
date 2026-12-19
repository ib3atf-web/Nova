package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversations")
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val dialect: String,
    val lastMessagePreview: String,
    val messageCount: Long,
    val archived: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "messages")
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val conversationId: String,
    val role: String,
    val text: String,
    val modality: String,
    val attachmentSummary: String? = null,
    val sensitive: Boolean = false,
    val artifactsJson: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "memories")
data class LocalMemoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val content: String,
    val source: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "reminders")
data class LocalReminderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val notes: String? = null,
    val dueAtMillis: Long,
    val repeatRule: String,
    val completed: Boolean = false,
    val calendarSynced: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface NovaDao {
    @Query("SELECT * FROM conversations WHERE userId = :userId AND archived = 0 ORDER BY updatedAtMillis DESC")
    fun observeConversations(userId: String): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM conversations WHERE userId = :userId AND archived = 0 ORDER BY updatedAtMillis DESC")
    suspend fun getConversationsOnce(userId: String): List<LocalConversationEntity>

    @Query("SELECT * FROM conversations WHERE userId = :userId AND (title LIKE '%' || :query || '%' OR lastMessagePreview LIKE '%' || :query || '%') ORDER BY updatedAtMillis DESC")
    fun searchConversations(userId: String, query: String): Flow<List<LocalConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: LocalConversationEntity)

    @Query("UPDATE conversations SET title = :title, updatedAtMillis = :updatedAt WHERE id = :id AND userId = :userId")
    suspend fun renameConversation(userId: String, id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM conversations WHERE id = :id AND userId = :userId")
    suspend fun deleteConversation(userId: String, id: String)

    @Query("SELECT * FROM messages WHERE userId = :userId AND conversationId = :conversationId ORDER BY createdAtMillis ASC")
    fun observeMessages(userId: String, conversationId: String): Flow<List<LocalMessageEntity>>

    @Query("SELECT * FROM messages WHERE userId = :userId AND conversationId = :conversationId ORDER BY createdAtMillis ASC")
    suspend fun getMessagesOnce(userId: String, conversationId: String): List<LocalMessageEntity>

    @Query("SELECT COUNT(*) FROM messages WHERE userId = :userId AND conversationId = :conversationId")
    suspend fun countMessages(userId: String, conversationId: String): Long

    @Query("SELECT text FROM messages WHERE userId = :userId AND conversationId = :conversationId AND role = 'user' ORDER BY createdAtMillis ASC LIMIT 1")
    suspend fun getFirstUserMessageText(userId: String, conversationId: String): String?

    @Query("SELECT createdAtMillis FROM messages WHERE userId = :userId AND conversationId = :conversationId ORDER BY createdAtMillis ASC LIMIT 1")
    suspend fun getFirstMessageTimestamp(userId: String, conversationId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: LocalMessageEntity)

    @Query("UPDATE messages SET text = :newText, updatedAtMillis = :updatedAt WHERE id = :messageId AND userId = :userId")
    suspend fun updateMessageText(userId: String, messageId: String, newText: String, updatedAt: Long)

    @Query("UPDATE messages SET text = :newText, modality = :modality, updatedAtMillis = :updatedAt WHERE id = :messageId AND userId = :userId")
    suspend fun updateMessageTextAndModality(userId: String, messageId: String, newText: String, modality: String, updatedAt: Long)

    @Query("DELETE FROM messages WHERE userId = :userId AND conversationId = :conversationId AND createdAtMillis > :afterMillis")
    suspend fun deleteMessagesAfter(userId: String, conversationId: String, afterMillis: Long)

    @Query("DELETE FROM messages WHERE userId = :userId AND id IN (:messageIds)")
    suspend fun deleteMessagesByIds(userId: String, messageIds: List<String>)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun deleteMessagesForConversation(userId: String, conversationId: String)

    @Query("SELECT * FROM memories WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeMemories(userId: String): Flow<List<LocalMemoryEntity>>

    @Query("SELECT * FROM memories WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    suspend fun getMemoriesOnce(userId: String): List<LocalMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(entity: LocalMemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id AND userId = :userId")
    suspend fun deleteMemory(userId: String, id: String)

    @Query("DELETE FROM memories WHERE userId = :userId")
    suspend fun clearMemories(userId: String)

    @Query("SELECT * FROM reminders WHERE userId = :userId ORDER BY completed ASC, dueAtMillis ASC")
    fun observeReminders(userId: String): Flow<List<LocalReminderEntity>>

    @Query("SELECT * FROM reminders WHERE userId = :userId ORDER BY completed ASC, dueAtMillis ASC")
    suspend fun getRemindersOnce(userId: String): List<LocalReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(entity: LocalReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id AND userId = :userId")
    suspend fun deleteReminder(userId: String, id: String)

    @Query("DELETE FROM conversations WHERE userId = :userId")
    suspend fun clearConversations(userId: String)

    @Query("DELETE FROM messages WHERE userId = :userId")
    suspend fun clearMessages(userId: String)

    @Query("DELETE FROM reminders WHERE userId = :userId")
    suspend fun clearReminders(userId: String)
}

@Database(
    entities = [
        LocalConversationEntity::class,
        LocalMessageEntity::class,
        LocalMemoryEntity::class,
        LocalReminderEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NovaDatabase : RoomDatabase() {
    abstract fun novaDao(): NovaDao

    companion object {
        @Volatile
        private var instance: NovaDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN artifactsJson TEXT")
            }
        }

        fun getInstance(context: Context): NovaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaDatabase::class.java,
                    "nova_ai_local.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
