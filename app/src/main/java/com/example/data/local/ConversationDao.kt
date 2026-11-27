package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_sessions ORDER BY updatedAt DESC")
    fun observeAllSessions(): Flow<List<ConversationSessionEntity>>

    @Query(
        "SELECT * FROM conversation_sessions WHERE title LIKE '%' || :query || '%' " +
            "OR lastMessagePreview LIKE '%' || :query || '%' ORDER BY updatedAt DESC"
    )
    fun searchSessions(query: String): Flow<List<ConversationSessionEntity>>

    @Query("SELECT * FROM conversation_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ConversationSessionEntity?

    @Query("SELECT * FROM conversation_sessions ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestSession(): ConversationSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ConversationSessionEntity): Long

    @Update
    suspend fun updateSession(session: ConversationSessionEntity)

    @Query("DELETE FROM conversation_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM conversation_sessions")
    suspend fun clearAllSessions()

    @Query("SELECT * FROM translation_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun observeMessagesForSession(sessionId: Long): Flow<List<TranslationMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: TranslationMessageEntity): Long

    @Query("DELETE FROM translation_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)
}
