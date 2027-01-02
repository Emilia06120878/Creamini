package com.creamini.core.data.sync

import android.os.Build
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.data.db.NoteEntity
import com.creamini.core.data.db.SyncStateEntity
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.repo.SearchRepository
import com.creamini.core.model.NoteType
import com.creamini.core.model.SyncMode
import com.creamini.core.model.newUuid
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ManifestEntry(
    val id: String,
    val noteType: String,
    val hash: String,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val deviceName: String = "Android"
)

@Serializable
data class SyncManifest(
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis(),
    val notes: Map<String, ManifestEntry> = emptyMap(),
    val structuredHash: String = ""
)

@Serializable
data class SyncNotePayload(
    val id: String,
    val type: String,
    val title: String,
    val contentRaw: String,
    val folderId: String? = null,
    val colorKey: String = "DEFAULT",
    val aiModelTag: String? = null,
    val readProgress: Float = 0f,
    val isPinned: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isPrivate: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

enum class MergeDecision {
    NOOP,
    PUSH_LOCAL,
    PULL_REMOTE,
    CONFLICT_KEEP_BOTH
}

data class SyncReport(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val conflictCount: Int = 0,
    val uploadedMediaCount: Int = 0,
    val message: String = "OK"
)

object ThreeWayMergeLogic {
    fun decide(baseHash: String?, localHash: String?, remoteHash: String?): MergeDecision {
        if (localHash == remoteHash) return MergeDecision.NOOP
        if (localHash == null && remoteHash != null) return MergeDecision.PULL_REMOTE
        if (localHash != null && remoteHash == null) return MergeDecision.PUSH_LOCAL
        // Both exist and differ:
        return when {
            baseHash == localHash -> MergeDecision.PULL_REMOTE
            baseHash == remoteHash -> MergeDecision.PUSH_LOCAL
            else -> MergeDecision.CONFLICT_KEEP_BOTH
        }
    }
}

@Singleton
class ThreeWaySyncEngine @Inject constructor(
    private val database: CreaminiDatabase,
    private val webDavClient: WebDavClient,
    private val searchRepository: SearchRepository,
    private val bodyStorage: NoteBodyStorage,
    private val json: Json
) {
    private val deviceLabel: String
        get() = "${Build.MANUFACTURER ?: "Android"} ${Build.MODEL ?: ""}".trim()

    suspend fun syncNow(
        config: WebDavConfig,
        mode: SyncMode,
        e2ePassphrase: String = ""
    ): SyncReport {
        val ext = if (mode == SyncMode.E2E_ENCRYPTED) ".enc" else ""
        webDavClient.ensureDirectory(config, "notes")
        webDavClient.ensureDirectory(config, "ai_chats")
        webDavClient.ensureDirectory(config, "structured")
        webDavClient.ensureDirectory(config, "media")

        val manifestPath = "sync_manifest.json$ext"
        val remoteManifestBytes = webDavClient.getBytes(config, manifestPath)
        val remoteManifest = if (remoteManifestBytes != null) {
            val plain = decodePayload(remoteManifestBytes, mode, e2ePassphrase)
            json.decodeFromString<SyncManifest>(plain.toString(Charsets.UTF_8))
        } else {
            SyncManifest()
        }

        val localNotes = database.noteDao().getAllRaw().associateBy { it.id }
        val syncStates = database.syncStateDao().getAll().associateBy { it.entityKey }
        val allIds = localNotes.keys + remoteManifest.notes.keys

        var pushed = 0
        var pulled = 0
        var conflicts = 0
        val newManifestNotes = remoteManifest.notes.toMutableMap()
        val now = System.currentTimeMillis()

        for (id in allIds) {
            val local = localNotes[id]
            val remoteEntry = remoteManifest.notes[id]
            val stateKey = "NOTE:$id"
            val baseHash = syncStates[stateKey]?.lastSyncedHash

            val localHash = local?.let { computeNoteSyncHash(it) }
            val remoteHash = remoteEntry?.hash

            when (ThreeWayMergeLogic.decide(baseHash, localHash, remoteHash)) {
                MergeDecision.NOOP -> Unit
                MergeDecision.PUSH_LOCAL -> {
                    if (local != null && localHash != null) {
                        val path = remoteNotePath(local.type, local.id, mode)
                        val bytes = encodeNoteBytes(local, mode, e2ePassphrase)
                        webDavClient.putBytes(config, path, bytes, "text/markdown; charset=utf-8")
                        newManifestNotes[id] = ManifestEntry(
                            id = local.id,
                            noteType = local.type,
                            hash = localHash,
                            updatedAt = local.updatedAt,
                            deletedAt = local.deletedAt,
                            deviceName = deviceLabel
                        )
                        database.syncStateDao().upsert(SyncStateEntity(stateKey, localHash, local.updatedAt, now))
                        pushed++
                    }
                }
                MergeDecision.PULL_REMOTE -> {
                    if (remoteEntry != null) {
                        val path = remoteNotePath(remoteEntry.noteType, remoteEntry.id, mode)
                        val raw = webDavClient.getBytes(config, path)
                        if (raw != null) {
                            val entity = decodeNoteBytes(raw, mode, e2ePassphrase)
                            database.noteDao().upsert(entity)
                            database.syncStateDao().upsert(
                                SyncStateEntity(stateKey, remoteEntry.hash, entity.updatedAt, now)
                            )
                            pulled++
                        }
                    }
                }
                MergeDecision.CONFLICT_KEEP_BOTH -> {
                    if (local != null && remoteEntry != null && localHash != null) {
                        // Never overwrite silently: keep local latest, create a clearly labeled conflict copy from remote!
                        val path = remoteNotePath(remoteEntry.noteType, remoteEntry.id, mode)
                        val raw = webDavClient.getBytes(config, path)
                        if (raw != null) {
                            val conflictId = newUuid()
                            val remoteEntity = decodeNoteBytes(raw, mode, e2ePassphrase, targetNoteId = conflictId)
                            val stamp = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(remoteEntity.updatedAt))
                            val conflictCopy = remoteEntity.copy(
                                title = "[冲突副本 · ${remoteEntry.deviceName} $stamp] ${remoteEntity.title}",
                                isConflictCopy = true,
                                updatedAt = now
                            )
                            database.noteDao().upsert(conflictCopy)
                            // Also push local as current canonical version so both devices converge without data loss
                            val localPath = remoteNotePath(local.type, local.id, mode)
                            webDavClient.putBytes(config, localPath, encodeNoteBytes(local, mode, e2ePassphrase))
                            newManifestNotes[id] = ManifestEntry(
                                id = local.id,
                                noteType = local.type,
                                hash = localHash,
                                updatedAt = local.updatedAt,
                                deletedAt = local.deletedAt,
                                deviceName = deviceLabel
                            )
                            database.syncStateDao().upsert(SyncStateEntity(stateKey, localHash, local.updatedAt, now))
                            conflicts++
                        }
                    }
                }
            }
        }

        // Upload content-addressed media assets deduplicated by SHA-256
        var uploadedMedia = 0
        for (asset in database.mediaAssetDao().getAll()) {
            val file = File(asset.localPath)
            if (!file.exists()) continue
            val fileExt = file.extension.ifBlank { "bin" }
            val mediaKey = "MEDIA:${asset.sha256}"
            if (syncStates[mediaKey] == null) {
                val remoteMediaPath = "media/${asset.sha256}.$fileExt$ext"
                val bytes = encodePayload(file.readBytes(), mode, e2ePassphrase)
                webDavClient.putBytes(config, remoteMediaPath, bytes)
                database.syncStateDao().upsert(SyncStateEntity(mediaKey, asset.sha256, asset.createdAt, now))
                uploadedMedia++
            }
        }

        // Write updated manifest
        val nextManifest = SyncManifest(
            version = 1,
            updatedAt = now,
            notes = newManifestNotes
        )
        val manifestBytes = encodePayload(json.encodeToString(nextManifest).toByteArray(Charsets.UTF_8), mode, e2ePassphrase)
        webDavClient.putBytes(config, manifestPath, manifestBytes, "application/json")

        if (pulled > 0 || conflicts > 0) {
            runCatching { searchRepository.rebuildSearchIndex() }
        }

        return SyncReport(
            pushedCount = pushed,
            pulledCount = pulled,
            conflictCount = conflicts,
            uploadedMediaCount = uploadedMedia,
            message = "Synced: ↑$pushed ↓$pulled ⚠$conflicts"
        )
    }

    private fun remoteNotePath(type: String, id: String, mode: SyncMode): String {
        val folder = if (type == NoteType.AI_CHAT.name) "ai_chats" else "notes"
        return if (mode == SyncMode.E2E_ENCRYPTED) "$folder/$id.enc" else "$folder/$id.md"
    }

    private fun computeNoteSyncHash(note: NoteEntity): String {
        val resolvedRaw = bodyStorage.resolveContent(note.contentRaw)
        val canonical = "${note.title}|$resolvedRaw|${note.folderId}|${note.colorKey}|" +
            "${note.isPinned}|${note.isStarred}|${note.isArchived}|${note.isPrivate}|${note.deletedAt}"
        return RichDocConverter.sha256(canonical)
    }

    private fun encodePayload(plain: ByteArray, mode: SyncMode, passphrase: String): ByteArray {
        return if (mode == SyncMode.E2E_ENCRYPTED) SyncCrypto.encrypt(plain, passphrase) else plain
    }

    private fun decodePayload(raw: ByteArray, mode: SyncMode, passphrase: String): ByteArray {
        return if (mode == SyncMode.E2E_ENCRYPTED) SyncCrypto.decrypt(raw, passphrase) else raw
    }

    private fun encodeNoteBytes(note: NoteEntity, mode: SyncMode, passphrase: String): ByteArray {
        val resolvedRaw = bodyStorage.resolveContent(note.contentRaw)
        val payload = SyncNotePayload(
            id = note.id,
            type = note.type,
            title = note.title,
            contentRaw = resolvedRaw,
            folderId = note.folderId,
            colorKey = note.colorKey,
            aiModelTag = note.aiModelTag,
            readProgress = note.readProgress,
            isPinned = note.isPinned,
            isStarred = note.isStarred,
            isArchived = note.isArchived,
            isPrivate = note.isPrivate,
            createdAt = note.createdAt,
            updatedAt = note.updatedAt,
            deletedAt = note.deletedAt
        )
        val body = if (mode == SyncMode.PLAINTEXT_READABLE) {
            val readableMd = if (note.type == NoteType.MEMO_RICH.name) {
                RichDocConverter.toMarkdown(note.title, RichDocConverter.decode(resolvedRaw))
            } else {
                resolvedRaw
            }
            val metaJson = json.encodeToString(payload)
            buildString {
                append("---\n")
                append("creamini_id: ${note.id}\n")
                append("type: ${note.type}\n")
                append("title: ${note.title.replace("\n", " ")}\n")
                append("updated_at: ${note.updatedAt}\n")
                append("---\n\n")
                append(readableMd)
                append("\n\n<!-- CREAMINI_META_JSON:")
                append(metaJson)
                append(" -->\n")
            }.toByteArray(Charsets.UTF_8)
        } else {
            json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        }
        return encodePayload(body, mode, passphrase)
    }

    private fun decodeNoteBytes(
        raw: ByteArray,
        mode: SyncMode,
        passphrase: String,
        targetNoteId: String? = null
    ): NoteEntity {
        val text = decodePayload(raw, mode, passphrase).toString(Charsets.UTF_8)
        val metaMatch = Regex("<!-- CREAMINI_META_JSON:([\\s\\S]+?) -->").find(text)
        val jsonStr = metaMatch?.groupValues?.get(1) ?: text
        val payload = json.decodeFromString<SyncNotePayload>(jsonStr)
        val effectiveId = targetNoteId ?: payload.id
        val typeEnum = runCatching { NoteType.valueOf(payload.type) }.getOrDefault(NoteType.MEMO_MD)
        val actualRaw = bodyStorage.resolveContent(payload.contentRaw)
        val fullPlain = RichDocConverter.extractPlainText(typeEnum, actualRaw)
        val prepared = bodyStorage.prepareNoteForDb(effectiveId, actualRaw, fullPlain)
        return NoteEntity(
            id = effectiveId,
            type = payload.type,
            title = payload.title,
            contentRaw = prepared.dbContentRaw,
            plainText = prepared.dbPlainText,
            folderId = payload.folderId,
            colorKey = payload.colorKey,
            aiModelTag = payload.aiModelTag,
            readProgress = payload.readProgress,
            isPinned = payload.isPinned,
            isStarred = payload.isStarred,
            isArchived = payload.isArchived,
            isPrivate = payload.isPrivate,
            contentHash = RichDocConverter.sha256(actualRaw),
            createdAt = payload.createdAt,
            updatedAt = payload.updatedAt,
            deletedAt = payload.deletedAt
        )
    }
}
