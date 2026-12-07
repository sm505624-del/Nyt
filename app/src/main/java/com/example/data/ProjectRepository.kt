package com.example.data

import com.example.model.CartoonProjectData
import com.example.model.createDefaultStarterProject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class ProjectSummary(
    val id: String,
    val name: String,
    val characterCount: Int,
    val durationSec: Float,
    val backgroundId: String,
    val updatedAt: Long
)

class ProjectRepository(
    private val dao: CartoonProjectDao,
    private val mediaStorage: MediaStorageHelper? = null
) {
    val allProjectSummaries: Flow<List<ProjectSummary>> = dao.observeAllProjects().map { list ->
        list.map {
            ProjectSummary(
                id = it.id,
                name = it.name,
                characterCount = it.characterCount,
                durationSec = it.durationSec,
                backgroundId = it.backgroundId,
                updatedAt = it.updatedAt
            )
        }
    }

    suspend fun saveProject(project: CartoonProjectData): CartoonProjectData {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        val json = ProjectSerializer.toJson(updated)
        dao.upsertProject(
            CartoonProjectEntity(
                id = updated.id,
                name = updated.name,
                characterCount = updated.characters.size,
                durationSec = updated.durationSec,
                backgroundId = updated.background.templateId,
                payloadJson = json,
                updatedAt = updated.updatedAt
            )
        )
        return updated
    }

    suspend fun loadOrCreateInitialProject(): CartoonProjectData {
        val existing = dao.getAllProjectsOnce().firstOrNull()
        if (existing != null) {
            ProjectSerializer.fromJson(existing.payloadJson)?.let { return it }
        }
        val starter = createDefaultStarterProject()
        saveProject(starter)
        return starter
    }

    suspend fun loadProjectById(id: String): CartoonProjectData? {
        val entity = dao.getProjectById(id) ?: return null
        return ProjectSerializer.fromJson(entity.payloadJson)
    }

    suspend fun renameProject(id: String, newName: String): CartoonProjectData? {
        val loaded = loadProjectById(id) ?: return null
        val trimmed = newName.trim().ifEmpty { "Untitled Cartoon" }
        return saveProject(loaded.copy(name = trimmed))
    }

    suspend fun duplicateProject(id: String): CartoonProjectData? {
        val loaded = loadProjectById(id) ?: return null
        val copy = loaded.copy(
            id = UUID.randomUUID().toString(),
            name = "${loaded.name} (Copy)",
            updatedAt = System.currentTimeMillis()
        )
        return saveProject(copy)
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }

    fun exportPortableJson(project: CartoonProjectData): String {
        val packedBackground = if (project.background.isCustomImage && project.background.customImagePath != null) {
            project.background.copy(
                customImageBase64 = mediaStorage?.encodeFileToBase64(project.background.customImagePath)
            )
        } else project.background

        val packedChars = project.characters.map { char ->
            if (char.isCustomImage && char.customImagePath != null) {
                char.copy(customImageBase64 = mediaStorage?.encodeFileToBase64(char.customImagePath))
            } else char
        }
        return ProjectSerializer.toJson(
            project.copy(
                background = packedBackground,
                characters = packedChars
            )
        )
    }

    suspend fun importPortableJson(jsonText: String): CartoonProjectData? {
        val parsed = ProjectSerializer.fromJson(jsonText) ?: return null
        val unpackedBg = if (parsed.background.isCustomImage && parsed.background.customImageBase64 != null) {
            val path = mediaStorage?.decodeBase64ToFile(parsed.background.customImageBase64, "bg_import")
            parsed.background.copy(customImagePath = path ?: parsed.background.customImagePath, customImageBase64 = null)
        } else parsed.background

        val unpackedChars = parsed.characters.map { ch ->
            if (ch.isCustomImage && ch.customImageBase64 != null) {
                val path = mediaStorage?.decodeBase64ToFile(ch.customImageBase64, "char_import")
                ch.copy(customImagePath = path ?: ch.customImagePath, customImageBase64 = null)
            } else ch
        }
        val imported = parsed.copy(
            id = UUID.randomUUID().toString(),
            name = "${parsed.name} (Imported)",
            background = unpackedBg,
            characters = unpackedChars,
            updatedAt = System.currentTimeMillis()
        )
        return saveProject(imported)
    }
}
