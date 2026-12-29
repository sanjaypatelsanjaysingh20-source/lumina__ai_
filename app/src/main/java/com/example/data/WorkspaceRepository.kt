package com.example.data

import com.example.data.local.AssistantTaskEntity
import com.example.data.local.CustomPersonaEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.KnowledgeDocEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.WorkspaceDao
import com.example.model.AssistantTask
import com.example.model.CustomPersona
import com.example.model.GeneratedImageRecord
import com.example.model.KnowledgeDoc
import com.example.model.MemoryItem
import com.example.model.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Owner-scoped local Room repository for AI Memory Manager, AI Knowledge Base,
 * and Image Studio Gallery History.
 */
class WorkspaceRepository(private val dao: WorkspaceDao) {

    // Memory Manager
    fun observeMemories(ownerUid: String): Flow<List<MemoryItem>> =
        dao.observeMemories(ownerUid).map { rows -> rows.map { it.toDomain() } }

    suspend fun getMemoriesOnce(ownerUid: String): List<MemoryItem> =
        dao.getMemoriesOnce(ownerUid).map { it.toDomain() }

    suspend fun saveMemory(
        ownerUid: String,
        category: String,
        content: String,
        existingId: String? = null,
        existingCreatedAt: Long? = null
    ): MemoryItem {
        val now = System.currentTimeMillis()
        val item = MemoryItem(
            id = existingId ?: UUID.randomUUID().toString(),
            ownerUid = ownerUid,
            category = category.trim().ifBlank { "Preference" },
            content = content.trim(),
            createdAt = existingCreatedAt ?: now,
            updatedAt = now
        )
        dao.upsertMemory(
            MemoryEntity(
                id = item.id,
                ownerUid = item.ownerUid,
                category = item.category,
                content = item.content,
                createdAt = item.createdAt,
                updatedAt = item.updatedAt
            )
        )
        return item
    }

    suspend fun deleteMemory(ownerUid: String, id: String) {
        dao.deleteMemory(id, ownerUid)
    }

    suspend fun clearMemories(ownerUid: String) {
        dao.clearMemories(ownerUid)
    }

    // Knowledge Base
    fun observeKnowledgeDocs(ownerUid: String): Flow<List<KnowledgeDoc>> =
        dao.observeKnowledgeDocs(ownerUid).map { rows -> rows.map { it.toDomain() } }

    suspend fun getKnowledgeDocsOnce(ownerUid: String): List<KnowledgeDoc> =
        dao.getKnowledgeDocsOnce(ownerUid).map { it.toDomain() }

    suspend fun searchKnowledgeDocs(ownerUid: String, query: String): List<KnowledgeDoc> =
        if (query.isBlank()) getKnowledgeDocsOnce(ownerUid)
        else dao.searchKnowledgeDocs(ownerUid, query.trim()).map { it.toDomain() }

    suspend fun addKnowledgeDoc(
        ownerUid: String,
        title: String,
        mimeType: String,
        sizeBytes: Long,
        extractedText: String,
        localPath: String?
    ): KnowledgeDoc {
        val doc = KnowledgeDoc(
            id = UUID.randomUUID().toString(),
            ownerUid = ownerUid,
            title = title.trim().ifBlank { "Untitled Document" },
            mimeType = mimeType.ifBlank { "text/plain" },
            sizeBytes = sizeBytes,
            extractedText = extractedText,
            localPath = localPath,
            addedAt = System.currentTimeMillis()
        )
        dao.upsertKnowledgeDoc(
            KnowledgeDocEntity(
                id = doc.id,
                ownerUid = doc.ownerUid,
                title = doc.title,
                mimeType = doc.mimeType,
                sizeBytes = doc.sizeBytes,
                extractedText = doc.extractedText,
                localPath = doc.localPath,
                addedAt = doc.addedAt
            )
        )
        return doc
    }

    suspend fun deleteKnowledgeDoc(ownerUid: String, id: String) = withContext(Dispatchers.IO) {
        val existing = dao.getKnowledgeDocById(id, ownerUid)
        existing?.localPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteKnowledgeDoc(id, ownerUid)
    }

    suspend fun clearKnowledgeDocs(ownerUid: String) = withContext(Dispatchers.IO) {
        dao.getKnowledgeDocsOnce(ownerUid).forEach { row ->
            row.localPath?.let { path ->
                runCatching { File(path).delete() }
            }
        }
        dao.clearKnowledgeDocs(ownerUid)
    }

    // Generated Image Gallery History
    fun observeGeneratedImages(ownerUid: String): Flow<List<GeneratedImageRecord>> =
        dao.observeGeneratedImages(ownerUid).map { rows -> rows.map { it.toDomain() } }

    suspend fun saveGeneratedImageRecord(
        ownerUid: String,
        prompt: String,
        style: String,
        aspectRatio: String,
        localPath: String
    ): GeneratedImageRecord {
        val record = GeneratedImageRecord(
            id = UUID.randomUUID().toString(),
            ownerUid = ownerUid,
            prompt = prompt,
            style = style,
            aspectRatio = aspectRatio,
            localPath = localPath,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertGeneratedImage(
            GeneratedImageEntity(
                id = record.id,
                ownerUid = record.ownerUid,
                prompt = record.prompt,
                style = record.style,
                aspectRatio = record.aspectRatio,
                localPath = record.localPath,
                createdAt = record.createdAt
            )
        )
        return record
    }

    suspend fun deleteGeneratedImage(ownerUid: String, id: String) = withContext(Dispatchers.IO) {
        val existing = dao.getGeneratedImageById(id, ownerUid)
        existing?.localPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteGeneratedImage(id, ownerUid)
    }

    suspend fun clearGeneratedImages(ownerUid: String) = withContext(Dispatchers.IO) {
        dao.getAllGeneratedImagesOnce(ownerUid).forEach { row ->
            runCatching { File(row.localPath).delete() }
        }
        dao.clearGeneratedImages(ownerUid)
    }

    private fun MemoryEntity.toDomain() = MemoryItem(
        id = id,
        ownerUid = ownerUid,
        category = category,
        content = content,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun KnowledgeDocEntity.toDomain() = KnowledgeDoc(
        id = id,
        ownerUid = ownerUid,
        title = title,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        extractedText = extractedText,
        localPath = localPath,
        addedAt = addedAt
    )

    private fun GeneratedImageEntity.toDomain() = GeneratedImageRecord(
        id = id,
        ownerUid = ownerUid,
        prompt = prompt,
        style = style,
        aspectRatio = aspectRatio,
        localPath = localPath,
        createdAt = createdAt
    )

    // Personal Assistant Tasks
    fun observeAssistantTasks(ownerUid: String): Flow<List<AssistantTask>> =
        dao.observeAssistantTasks(ownerUid).map { rows -> rows.map { it.toDomain() } }

    suspend fun saveAssistantTask(
        ownerUid: String,
        title: String,
        notes: String = "",
        dueLabel: String = "",
        priority: TaskPriority = TaskPriority.MEDIUM,
        existingId: String? = null,
        existingCreatedAt: Long? = null,
        completed: Boolean = false
    ): AssistantTask {
        val item = AssistantTask(
            id = existingId ?: UUID.randomUUID().toString(),
            ownerUid = ownerUid,
            title = title.trim().ifBlank { "Untitled task" },
            notes = notes.trim(),
            dueLabel = dueLabel.trim(),
            priority = priority,
            completed = completed,
            createdAt = existingCreatedAt ?: System.currentTimeMillis()
        )
        dao.upsertAssistantTask(
            AssistantTaskEntity(
                id = item.id,
                ownerUid = item.ownerUid,
                title = item.title,
                notes = item.notes,
                dueLabel = item.dueLabel,
                priority = item.priority.id,
                completed = item.completed,
                createdAt = item.createdAt
            )
        )
        return item
    }

    suspend fun setAssistantTaskCompleted(ownerUid: String, id: String, completed: Boolean) {
        dao.setAssistantTaskCompleted(id, ownerUid, completed)
    }

    suspend fun deleteAssistantTask(ownerUid: String, id: String) {
        dao.deleteAssistantTask(id, ownerUid)
    }

    suspend fun clearCompletedAssistantTasks(ownerUid: String) {
        dao.clearCompletedAssistantTasks(ownerUid)
    }

    // Custom AI Personalities
    fun observeCustomPersonas(ownerUid: String): Flow<List<CustomPersona>> =
        dao.observeCustomPersonas(ownerUid).map { rows -> rows.map { it.toDomain() } }

    suspend fun saveCustomPersona(
        ownerUid: String,
        name: String,
        tagline: String,
        systemPrompt: String,
        existingId: String? = null,
        existingCreatedAt: Long? = null
    ): CustomPersona {
        val now = System.currentTimeMillis()
        val item = CustomPersona(
            id = existingId ?: "custom_${UUID.randomUUID()}",
            ownerUid = ownerUid,
            name = name.trim().take(32).ifBlank { "Custom Assistant" },
            tagline = tagline.trim().take(60).ifBlank { "Tailored behavior" },
            systemPrompt = systemPrompt.trim().take(1500),
            createdAt = existingCreatedAt ?: now,
            updatedAt = now
        )
        dao.upsertCustomPersona(
            CustomPersonaEntity(
                id = item.id,
                ownerUid = item.ownerUid,
                name = item.name,
                tagline = item.tagline,
                systemPrompt = item.systemPrompt,
                createdAt = item.createdAt,
                updatedAt = item.updatedAt
            )
        )
        return item
    }

    suspend fun deleteCustomPersona(ownerUid: String, id: String) {
        dao.deleteCustomPersona(id, ownerUid)
    }

    private fun AssistantTaskEntity.toDomain() = AssistantTask(
        id = id,
        ownerUid = ownerUid,
        title = title,
        notes = notes,
        dueLabel = dueLabel,
        priority = TaskPriority.fromId(priority),
        completed = completed,
        createdAt = createdAt
    )

    private fun CustomPersonaEntity.toDomain() = CustomPersona(
        id = id,
        ownerUid = ownerUid,
        name = name,
        tagline = tagline,
        systemPrompt = systemPrompt,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
