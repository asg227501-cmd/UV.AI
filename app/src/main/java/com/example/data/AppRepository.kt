package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class AppRepository(
    private val db: UvDatabase
) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notifCounter = AtomicLong(1L)

    val chatMessages: Flow<List<ChatMessageEntity>> = db.chatMessageDao().observeAll()
    val memories: Flow<List<MemoryFactEntity>> = db.memoryDao().observeAll()
    val scheduledMessages: Flow<List<ScheduledMessageEntity>> = db.scheduledMessageDao().observeAll()
    val logs: Flow<List<AppLogEntity>> = db.appLogDao().observeRecent()

    private val _notifications = MutableStateFlow<List<AppNotificationItem>>(emptyList())
    val notifications: StateFlow<List<AppNotificationItem>> = _notifications.asStateFlow()

    suspend fun addChatMessage(role: ChatRole, speakerName: String, content: String): Long {
        return db.chatMessageDao().insert(
            ChatMessageEntity(
                role = role.name,
                speakerName = speakerName,
                content = content
            )
        )
    }

    suspend fun updateChatMessage(id: Long, content: String) {
        db.chatMessageDao().updateContent(id, content)
    }

    suspend fun clearChat() {
        db.chatMessageDao().clearAll()
    }

    suspend fun getAllMemories(): List<MemoryFactEntity> = db.memoryDao().getAll()

    suspend fun rememberFact(key: String, value: String): MemoryFactEntity {
        val cleanKey = key.trim()
        val cleanVal = value.trim()
        val existing = db.memoryDao().findByKey(cleanKey)
        return if (existing != null) {
            val updated = existing.copy(factValue = cleanVal, createdAt = System.currentTimeMillis())
            db.memoryDao().update(updated)
            updated
        } else {
            val entity = MemoryFactEntity(factKey = cleanKey, factValue = cleanVal)
            val id = db.memoryDao().insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun deleteMemoryById(id: Long) {
        db.memoryDao().deleteById(id)
    }

    suspend fun forgetFactMatching(query: String): Int {
        return db.memoryDao().deleteMatching(query.trim())
    }

    suspend fun addScheduledMessage(
        contactName: String,
        phoneNumber: String,
        message: String,
        scheduledTimeMillis: Long
    ): ScheduledMessageEntity {
        val entity = ScheduledMessageEntity(
            contactName = contactName,
            phoneNumber = phoneNumber,
            message = message,
            scheduledTimeMillis = scheduledTimeMillis,
            status = "SCHEDULED"
        )
        val id = db.scheduledMessageDao().insert(entity)
        return entity.copy(id = id)
    }

    suspend fun getPendingScheduledMessages(): List<ScheduledMessageEntity> =
        db.scheduledMessageDao().getPending()

    suspend fun getScheduledMessageById(id: Long): ScheduledMessageEntity? =
        db.scheduledMessageDao().getById(id)

    suspend fun updateScheduledStatus(id: Long, status: String) {
        db.scheduledMessageDao().updateStatus(id, status)
    }

    suspend fun deleteScheduledMessage(id: Long) {
        db.scheduledMessageDao().deleteById(id)
    }

    fun log(level: String, tag: String, message: String) {
        ioScope.launch {
            db.appLogDao().insert(
                AppLogEntity(
                    level = level,
                    tag = tag,
                    message = message.take(1200)
                )
            )
        }
    }

    suspend fun clearLogs() {
        db.appLogDao().clearAll()
    }

    fun postNotification(title: String, message: String) {
        val item = AppNotificationItem(
            id = notifCounter.getAndIncrement(),
            title = title,
            message = message,
            isUnread = true
        )
        _notifications.update { listOf(item) + it.take(49) }
    }

    fun markAllNotificationsRead() {
        _notifications.update { list -> list.map { it.copy(isUnread = false) } }
    }

    fun clearNotifications() {
        _notifications.value = emptyList()
    }
}
