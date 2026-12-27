package com.xos20.launcher

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* =====================================================================================
   XOS DEVICE FILE & MEDIA ADOPTION STORE (Zero-Permission SAF + Android Photo Picker)
   ===================================================================================== */

enum class XosFileCategory {
    FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, CODE, ARCHIVE, APK, OTHER
}

data class XosLinkedFolder(
    val id: String,
    val treeUriString: String,
    val label: String,
    val subtitle: String,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    val treeUri: Uri get() = Uri.parse(treeUriString)
}

data class XosSafCapabilities(
    val canDelete: Boolean,
    val canRename: Boolean,
    val canWrite: Boolean,
    val canCreateDir: Boolean
)

data class XosSafEntry(
    val documentId: String,
    val treeUriString: String,
    val documentUriString: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val isDirectory: Boolean,
    val flags: Int
) {
    val treeUri: Uri get() = Uri.parse(treeUriString)
    val documentUri: Uri get() = Uri.parse(documentUriString)
    val capabilities: XosSafCapabilities get() = parseSafDocumentFlags(flags)
}

data class XosAdoptedFileItem(
    val id: String,
    val name: String,
    val uriString: String,
    val localCachePath: String? = null,
    val mimeType: String = "*/*",
    val sizeBytes: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    fun resolveReadableUri(ctx: Context): Uri {
        val local = localCachePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        if (local != null) {
            return XosFileShareHelper.fileToShareUri(ctx, local) ?: Uri.fromFile(local)
        }
        return Uri.parse(uriString)
    }
}

object XosAdoptionPureLogic {
    private val imageExts = setOf("png", "jpg", "jpeg", "webp", "bmp", "heic", "heif", "gif")
    private val videoExts = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp", "m4v")
    private val audioExts = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")
    private val codeExts = setOf("kt", "java", "xml", "json", "yml", "yaml", "md", "html", "css", "js", "ts", "py", "sh", "properties")
    private val docExts = setOf("txt", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "log", "rtf")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2")

    fun classifyFileCategory(name: String, mimeType: String, isDirectory: Boolean = false): XosFileCategory {
        if (isDirectory || mimeType == DocumentsContract.Document.MIME_TYPE_DIR) return XosFileCategory.FOLDER
        val lowerMime = mimeType.lowercase(Locale.US)
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when {
            lowerMime.startsWith("image/") || ext in imageExts -> XosFileCategory.IMAGE
            lowerMime.startsWith("video/") || ext in videoExts -> XosFileCategory.VIDEO
            lowerMime.startsWith("audio/") || ext in audioExts -> XosFileCategory.AUDIO
            ext == "apk" || lowerMime == "application/vnd.android.package-archive" -> XosFileCategory.APK
            ext in archiveExts || lowerMime.contains("zip") || lowerMime.contains("compressed") -> XosFileCategory.ARCHIVE
            ext in codeExts -> XosFileCategory.CODE
            lowerMime.startsWith("text/") || lowerMime.contains("pdf") || lowerMime.contains("document") || ext in docExts -> XosFileCategory.DOCUMENT
            else -> XosFileCategory.OTHER
        }
    }

    fun parseSafDocumentFlags(flags: Int): XosSafCapabilities = XosSafCapabilities(
        canDelete = (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0,
        canRename = (flags and DocumentsContract.Document.FLAG_SUPPORTS_RENAME) != 0,
        canWrite = (flags and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0,
        canCreateDir = (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0
    )

    fun deriveFriendlyTreeLabel(treeDocumentId: String?, uriLastSegment: String?): String {
        val raw = (treeDocumentId?.takeIf { it.isNotBlank() } ?: uriLastSegment.orEmpty()).trim()
        val afterColon = raw.substringAfter(':', raw)
        val leaf = afterColon.trim('/').substringAfterLast('/', afterColon.trim('/'))
        return when {
            raw.equals("primary:", ignoreCase = true) || raw.equals("primary", ignoreCase = true) -> "Internal Storage"
            raw.contains("downloads", ignoreCase = true) && leaf.isBlank() -> "Downloads"
            leaf.isNotBlank() -> leaf.replaceFirstChar { it.uppercaseChar() }
            afterColon.isNotBlank() -> afterColon
            else -> "Device Folder"
        }
    }

    fun formatYearAndMonth(timestampMs: Long, fallbackNowMs: Long = System.currentTimeMillis()): Pair<String, String> {
        val validMs = if (timestampMs > 946684800_000L) timestampMs else fallbackNowMs // >= year 2000
        val d = Date(validMs)
        val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(d)
        val month = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(d)
        return year to month
    }
}

fun parseSafDocumentFlags(flags: Int): XosSafCapabilities = XosAdoptionPureLogic.parseSafDocumentFlags(flags)

object XosFileShareHelper {
    fun fileToShareUri(ctx: Context, file: File): Uri? = runCatching {
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    }.getOrNull()

    fun openUriExternally(ctx: Context, uri: Uri, mimeType: String?): Boolean {
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: runCatching { ctx.contentResolver.getType(uri) }.getOrNull()
            ?: "*/*"
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, resolvedMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            ctx.startActivity(Intent.createChooser(view, "Open with"))
            true
        }.getOrDefault(false)
    }

    fun shareSingleUri(ctx: Context, uri: Uri, title: String, mimeType: String?): Boolean {
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: runCatching { ctx.contentResolver.getType(uri) }.getOrNull()
            ?: "*/*"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = resolvedMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            ctx.startActivity(Intent.createChooser(send, "Share $title"))
            true
        }.getOrDefault(false)
    }

    fun shareMultipleUris(ctx: Context, uris: List<Uri>, mimeType: String = "*/*", title: String = "Share items"): Boolean {
        if (uris.isEmpty()) return false
        if (uris.size == 1) return shareSingleUri(ctx, uris.first(), title, mimeType)
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            ctx.startActivity(Intent.createChooser(send, title))
            true
        }.getOrDefault(false)
    }
}

object XosDeviceFileAdoptionStore {
    private const val PREFS = "xos_device_adoption"
    private const val KEY_LINKED_FOLDERS = "linked_saf_folders_json"
    private const val KEY_ADOPTED_FILES = "adopted_files_json"
    private const val MAX_MATERIALIZE_BYTES = 64L * 1024L * 1024L
    private const val MAX_ADOPTED_FILES = 500

    fun queryDisplayNameSizeMime(ctx: Context, uri: Uri): Triple<String, Long, String> {
        val cr = ctx.contentResolver
        var name = ""
        var size = 0L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx).orEmpty()
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx).coerceAtLeast(0L)
                }
            }
        }
        if (name.isBlank()) {
            name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "File"
        }
        val mime = cr.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase(Locale.US))
            ?: "*/*"
        return Triple(name, size, mime)
    }

    fun tryTakePersistablePermission(cr: ContentResolver, uri: Uri, includeWrite: Boolean = false): Boolean {
        val flags = if (includeWrite) {
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        } else {
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        val fullOk = runCatching {
            cr.takePersistableUriPermission(uri, flags)
            true
        }.getOrDefault(false)
        if (fullOk) return true
        if (includeWrite) {
            return runCatching {
                cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun hasPersistedReadPermission(ctx: Context, treeUri: Uri): Boolean {
        val target = treeUri.toString()
        return runCatching {
            ctx.contentResolver.persistedUriPermissions.any { it.uri.toString() == target && it.isReadPermission }
        }.getOrDefault(false)
    }

    /* ---------- Linked SAF Folders ---------- */

    fun loadLinkedFolders(ctx: Context): List<XosLinkedFolder> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LINKED_FOLDERS, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val uriStr = o.optString("uri")
                    if (uriStr.isNotBlank()) {
                        add(
                            XosLinkedFolder(
                                id = o.optString("id", "saf_$i"),
                                treeUriString = uriStr,
                                label = o.optString("label", "Device Folder"),
                                subtitle = o.optString("sub", "Device Storage (SAF)"),
                                addedAtMs = o.optLong("added", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveLinkedFolders(ctx: Context, list: List<XosLinkedFolder>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("uri", f.treeUriString)
                    .put("label", f.label)
                    .put("sub", f.subtitle)
                    .put("added", f.addedAtMs)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LINKED_FOLDERS, arr.toString()).apply()
    }

    fun linkDeviceFolder(ctx: Context, treeUri: Uri): XosLinkedFolder {
        tryTakePersistablePermission(ctx.contentResolver, treeUri, includeWrite = true)
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        val label = XosAdoptionPureLogic.deriveFriendlyTreeLabel(docId, treeUri.lastPathSegment)
        val subtitle = docId?.substringBefore(':', "")?.let { vol ->
            if (vol.equals("primary", true) || vol.isBlank()) "Device Folder • SAF" else "Volume $vol • SAF"
        } ?: "Device Folder • SAF"
        val folder = XosLinkedFolder(
            id = "saf_${treeUri.toString().hashCode()}",
            treeUriString = treeUri.toString(),
            label = label,
            subtitle = subtitle,
            addedAtMs = System.currentTimeMillis()
        )
        val current = loadLinkedFolders(ctx).filterNot { it.treeUriString == folder.treeUriString }.toMutableList()
        current.add(0, folder)
        saveLinkedFolders(ctx, current)
        return folder
    }

    fun unlinkDeviceFolder(ctx: Context, treeUriString: String): List<XosLinkedFolder> {
        runCatching {
            ctx.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val next = loadLinkedFolders(ctx).filterNot { it.treeUriString == treeUriString }
        saveLinkedFolders(ctx, next)
        return next
    }

    /* ---------- Adopted Device Files (OpenMultipleDocuments + Materialization) ---------- */

    fun loadAdoptedFiles(ctx: Context): List<XosAdoptedFileItem> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ADOPTED_FILES, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val uri = o.optString("uri")
                    if (uri.isNotBlank()) {
                        add(
                            XosAdoptedFileItem(
                                id = o.optString("id", "file_$i"),
                                name = o.optString("name", "Document"),
                                uriString = uri,
                                localCachePath = o.optString("cache").takeIf { it.isNotBlank() },
                                mimeType = o.optString("mime", "*/*"),
                                sizeBytes = o.optLong("size", 0L),
                                addedAtMs = o.optLong("added", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAdoptedFiles(ctx: Context, list: List<XosAdoptedFileItem>) {
        val arr = JSONArray()
        list.take(MAX_ADOPTED_FILES).forEach { f ->
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("uri", f.uriString)
                    .put("cache", f.localCachePath.orEmpty())
                    .put("mime", f.mimeType)
                    .put("size", f.sizeBytes)
                    .put("added", f.addedAtMs)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ADOPTED_FILES, arr.toString()).apply()
    }

    suspend fun adoptFiles(ctx: Context, uris: List<Uri>): List<XosAdoptedFileItem> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext loadAdoptedFiles(ctx)
        val cacheDir = File(ctx.filesDir, "xos_adopted_files").apply { if (!exists()) mkdirs() }
        val existing = loadAdoptedFiles(ctx).toMutableList()

        uris.forEach { uri ->
            val (name, size, mime) = queryDisplayNameSizeMime(ctx, uri)
            val persisted = tryTakePersistablePermission(ctx.contentResolver, uri, includeWrite = true)
            var localPath: String? = null
            var finalSize = size

            // Materialize into private container if URI isn't persistable or is a small/medium picked file so it stays durable
            if (!persisted || size in 1L..MAX_MATERIALIZE_BYTES) {
                runCatching {
                    val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48).ifBlank { "file" }
                    val target = File(cacheDir, "${System.currentTimeMillis()}_$safeName")
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        var total = 0L
                        val buf = ByteArray(16 * 1024)
                        target.outputStream().use { out ->
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > MAX_MATERIALIZE_BYTES) break
                                out.write(buf, 0, read)
                            }
                        }
                        if (total in 1L..MAX_MATERIALIZE_BYTES) {
                            localPath = target.absolutePath
                            if (finalSize <= 0L) finalSize = total
                        } else {
                            target.delete()
                        }
                    }
                }
            }

            val item = XosAdoptedFileItem(
                id = "af_${System.currentTimeMillis()}_${uri.toString().hashCode()}",
                name = name,
                uriString = uri.toString(),
                localCachePath = localPath,
                mimeType = mime,
                sizeBytes = finalSize,
                addedAtMs = System.currentTimeMillis()
            )
            existing.removeAll { it.uriString == item.uriString }
            existing.add(0, item)
        }
        saveAdoptedFiles(ctx, existing)
        existing
    }

    fun removeAdoptedFile(ctx: Context, id: String): List<XosAdoptedFileItem> {
        val current = loadAdoptedFiles(ctx)
        current.firstOrNull { it.id == id }?.localCachePath?.let { path ->
            runCatching { File(path).delete() }
        }
        val next = current.filterNot { it.id == id }
        saveAdoptedFiles(ctx, next)
        return next
    }

    /* ---------- SAF Tree Queries & Mutations ---------- */

    suspend fun listSafDirectory(
        ctx: Context,
        treeUri: Uri,
        parentDocumentId: String? = null
    ): List<XosSafEntry> = withContext(Dispatchers.IO) {
        val targetDocId = parentDocumentId ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )
        val out = mutableListOf<XosSafEntry>()
        runCatching {
            ctx.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagsCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)
                while (c.moveToNext()) {
                    val docId = if (idCol >= 0) c.getString(idCol).orEmpty() else continue
                    val name = if (nameCol >= 0) c.getString(nameCol).orEmpty().ifBlank { "Unnamed" } else "Unnamed"
                    val mime = if (mimeCol >= 0) c.getString(mimeCol).orEmpty() else "*/*"
                    val size = if (sizeCol >= 0 && !c.isNull(sizeCol)) c.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val modified = if (modCol >= 0 && !c.isNull(modCol)) c.getLong(modCol) else 0L
                    val flags = if (flagsCol >= 0 && !c.isNull(flagsCol)) c.getInt(flagsCol) else 0
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    out.add(
                        XosSafEntry(
                            documentId = docId,
                            treeUriString = treeUri.toString(),
                            documentUriString = docUri.toString(),
                            name = name,
                            mimeType = mime,
                            sizeBytes = size,
                            lastModifiedMs = modified,
                            isDirectory = isDir,
                            flags = flags
                        )
                    )
                }
            }
        }
        out
    }

    suspend fun copyUriToWorkspace(
        ctx: Context,
        sourceUri: Uri,
        fileName: String,
        targetDir: File
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            if (!targetDir.exists()) targetDir.mkdirs()
            val safe = fileName.replace("/", "_").ifBlank { "copied_file" }
            var dest = File(targetDir, safe)
            if (dest.exists()) {
                val base = safe.substringBeforeLast('.', safe)
                val ext = safe.substringAfterLast('.', "")
                val suffix = if (ext.isNotEmpty() && ext != safe) ".$ext" else ""
                dest = File(targetDir, "${base}_${System.currentTimeMillis() % 10000}$suffix")
            }
            ctx.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            dest
        }.getOrNull()
    }

    suspend fun createSafSubfolder(ctx: Context, treeUri: Uri, parentDocId: String, folderName: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                DocumentsContract.createDocument(
                    ctx.contentResolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    folderName
                ) != null
            }.getOrDefault(false)
        }

    suspend fun renameSafEntry(ctx: Context, entry: XosSafEntry, newName: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                DocumentsContract.renameDocument(ctx.contentResolver, entry.documentUri, newName) != null
            }.getOrDefault(false)
        }

    suspend fun deleteSafEntry(ctx: Context, entry: XosSafEntry): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                DocumentsContract.deleteDocument(ctx.contentResolver, entry.documentUri)
            }.getOrDefault(false)
        }

    /**
     * Scans image and video entries inside all linked SAF device folders (up to depth 4, capped per tree)
     * so AI Gallery immediately displays adopted device albums (e.g., Camera, Pictures, Screenshots).
     */
    suspend fun scanMediaInLinkedFolders(
        ctx: Context,
        folders: List<XosLinkedFolder>,
        maxPerFolder: Int = 180
    ): List<XosGalleryPhotoItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<XosGalleryPhotoItem>()
        for (folder in folders) {
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(folder.treeUri) }.getOrNull() ?: continue
            val queue = ArrayDeque<Pair<String, Int>>()
            queue.add(rootDocId to 0)
            var collected = 0
            while (queue.isNotEmpty() && collected < maxPerFolder) {
                val (docId, depth) = queue.removeFirst()
                val children = listSafDirectory(ctx, folder.treeUri, docId)
                for (entry in children) {
                    if (entry.isDirectory) {
                        if (depth < 3 && !entry.name.startsWith(".")) {
                            queue.add(entry.documentId to (depth + 1))
                        }
                    } else {
                        val cat = XosAdoptionPureLogic.classifyFileCategory(entry.name, entry.mimeType, false)
                        if (cat == XosFileCategory.IMAGE || cat == XosFileCategory.VIDEO) {
                            val (year, month) = XosAdoptionPureLogic.formatYearAndMonth(entry.lastModifiedMs)
                            result.add(
                                XosGalleryPhotoItem(
                                    id = "saf_${folder.id}_${entry.documentId.hashCode()}",
                                    title = entry.name.substringBeforeLast('.', entry.name),
                                    resId = null,
                                    uriString = entry.documentUriString,
                                    yearLabel = year,
                                    monthLabel = month,
                                    mimeType = entry.mimeType.ifBlank { if (cat == XosFileCategory.VIDEO) "video/*" else "image/*" },
                                    dateTakenMs = entry.lastModifiedMs,
                                    sourceLabel = folder.label,
                                    albumId = folder.id
                                )
                            )
                            collected++
                            if (collected >= maxPerFolder) break
                        }
                    }
                }
            }
        }
        result.sortedByDescending { it.dateTakenMs }
    }
}

object XosMediaCodecHelper {
    fun extractCaptureTimestampMs(ctx: Context, uri: Uri): Long {
        // 1. Try MediaStore columns first
        runCatching {
            ctx.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATE_TAKEN, MediaStore.MediaColumns.DATE_MODIFIED),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val takenIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
                    if (takenIdx >= 0 && !c.isNull(takenIdx)) {
                        val ms = c.getLong(takenIdx)
                        if (ms > 946684800_000L) return ms
                    }
                    val modIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    if (modIdx >= 0 && !c.isNull(modIdx)) {
                        val sec = c.getLong(modIdx)
                        val ms = if (sec > 10_000_000_000L) sec else sec * 1000L
                        if (ms > 946684800_000L) return ms
                    }
                }
            }
        }
        // 2. Try EXIF timestamp for JPEG/HEIF/PNG images
        runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                val dt = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (!dt.isNullOrBlank()) {
                    val parsed = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(dt)
                    if (parsed != null && parsed.time > 946684800_000L) return parsed.time
                }
            }
        }
        return System.currentTimeMillis()
    }

    fun decodeThumbnail(ctx: Context, item: XosGalleryPhotoItem, maxDim: Int = 360): Bitmap? {
        item.resId?.let { res ->
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            return runCatching { BitmapFactory.decodeResource(ctx.resources, res, opts) }.getOrNull()
        }
        val localFile = item.localCachePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val uri = item.uriString?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        val isVideo = item.mimeType.startsWith("video/", ignoreCase = true)

        if (isVideo) {
            return runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    if (localFile != null) retriever.setDataSource(localFile.absolutePath)
                    else if (uri != null) retriever.setDataSource(ctx, uri)
                    val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxDim, maxDim)
                    } else {
                        retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                    frame
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        }

        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (localFile != null) {
                BitmapFactory.decodeFile(localFile.absolutePath, bounds)
            } else if (uri != null) {
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            var sample = 1
            if (w > maxDim || h > maxDim) {
                while ((w / sample) > maxDim * 2 && (h / sample) > maxDim * 2) {
                    sample *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            if (localFile != null) {
                BitmapFactory.decodeFile(localFile.absolutePath, decodeOpts)
            } else if (uri != null) {
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            } else null
        }.getOrNull()
    }

    fun decodeDetailBitmap(ctx: Context, item: XosGalleryPhotoItem, maxDim: Int = 1600): Bitmap? {
        item.resId?.let { res ->
            return runCatching { BitmapFactory.decodeResource(ctx.resources, res) }.getOrNull()
        }
        return decodeThumbnail(ctx, item, maxDim = maxDim)
    }
}

/* =====================================================================================
   REAL DEVICE MEDIASTORE & EXTERNAL STORAGE REPOSITORY (Opt-in Runtime Permission Flow)
   ===================================================================================== */

data class XosPublicStorageFolder(
    val id: String,
    val label: String,
    val subtitle: String,
    val dir: File
)

object XosDeviceMediaPure {
    fun sanitizeAlbumId(bucketId: String?, bucketName: String?): String {
        val cleanId = bucketId?.trim()?.replace(Regex("[^a-zA-Z0-9_-]"), "").orEmpty()
        if (cleanId.isNotEmpty()) return "device_$cleanId"
        val cleanName = bucketName?.trim()?.lowercase(Locale.US)?.replace(Regex("[^a-z0-9]+"), "_")?.trim('_').orEmpty()
        return if (cleanName.isNotEmpty()) "device_$cleanName" else "device_camera"
    }

    fun normalizeMediaDateMs(dateTakenMs: Long, dateModifiedSec: Long, nowMs: Long = System.currentTimeMillis()): Long {
        if (dateTakenMs > 946684800_000L) return dateTakenMs
        val modMs = if (dateModifiedSec > 10_000_000_000L) dateModifiedSec else dateModifiedSec * 1000L
        return if (modMs > 946684800_000L) modMs else nowMs
    }

    fun buildStorageSummaryLabel(usedBytes: Long, totalBytes: Long): String {
        fun fmt(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", safe / 1_000_000_000.0)
                safe >= 1_000_000L -> String.format(Locale.US, "%.1f MB", safe / 1_000_000.0)
                safe >= 1_000L -> String.format(Locale.US, "%.1f KB", safe / 1_000.0)
                else -> "$safe B"
            }
        }
        if (totalBytes <= 0L) return "Internal Storage"
        return "${fmt(usedBytes.coerceAtMost(totalBytes))} / ${fmt(totalBytes)}"
    }

    fun filterDeviceDirectories(entries: List<File>, showHidden: Boolean = false): List<File> {
        return entries
            .filter { file ->
                if (!showHidden && file.name.startsWith(".")) return@filter false
                true
            }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase(Locale.getDefault()) }))
    }
}

object XosDeviceMediaRepository {
    fun requiredMediaPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun hasMediaReadPermission(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasAllFilesPermission(ctx: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requestAllFilesPermissionIntent(ctx: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun listPublicStorageFolders(ctx: Context): List<XosPublicStorageFolder> {
        val out = mutableListOf<XosPublicStorageFolder>()
        val root = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (root != null && root.exists() && root.canRead()) {
            out.add(XosPublicStorageFolder("ext_root", "Internal Storage", root.absolutePath, root))
            val candidates = listOf(
                Environment.DIRECTORY_DOWNLOADS to "Downloads",
                Environment.DIRECTORY_DOCUMENTS to "Documents",
                Environment.DIRECTORY_PICTURES to "Pictures",
                Environment.DIRECTORY_DCIM to "DCIM / Camera",
                Environment.DIRECTORY_MUSIC to "Music"
            )
            candidates.forEach { (dirType, label) ->
                val sub = File(root, dirType)
                if (sub.exists() && sub.isDirectory && sub.canRead()) {
                    out.add(XosPublicStorageFolder("ext_${dirType.lowercase(Locale.US)}", label, "Device Storage", sub))
                }
            }
        }
        return out
    }

    suspend fun queryDeviceMedia(ctx: Context, limit: Int = 240): List<XosGalleryPhotoItem> = withContext(Dispatchers.IO) {
        if (!hasMediaReadPermission(ctx)) return@withContext emptyList()
        val items = mutableListOf<XosGalleryPhotoItem>()
        val perStoreLimit = (limit / 2).coerceAtLeast(40)

        fun queryCollection(collectionUri: Uri, defaultMime: String, idPrefix: String) {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATE_TAKEN,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
            )
            val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            runCatching {
                ctx.contentResolver.query(collectionUri, projection, null, null, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                    val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    val takenCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
                    val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val bucketIdCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
                    val bucketNameCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)

                    var count = 0
                    while (cursor.moveToNext() && count < perStoreLimit) {
                        val id = if (idCol >= 0) cursor.getLong(idCol) else continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else "Media $id"
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().ifBlank { defaultMime } else defaultMime
                        val dateTaken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else 0L
                        val dateMod = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                        val bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) cursor.getString(bucketIdCol) else null
                        val bucketName = if (bucketNameCol >= 0 && !cursor.isNull(bucketNameCol)) cursor.getString(bucketNameCol).orEmpty() else "Camera Roll"

                        val tsMs = XosDeviceMediaPure.normalizeMediaDateMs(dateTaken, dateMod)
                        val (year, month) = XosAdoptionPureLogic.formatYearAndMonth(tsMs)
                        val contentUri = ContentUris.withAppendedId(collectionUri, id)
                        val title = displayName.substringBeforeLast('.', displayName).ifBlank { "Photo $id" }
                        val sourceAlbum = bucketName.ifBlank { "Device Media" }
                        val albumId = XosDeviceMediaPure.sanitizeAlbumId(bucketId, sourceAlbum)

                        items.add(
                            XosGalleryPhotoItem(
                                id = "${idPrefix}_$id",
                                title = title,
                                resId = null,
                                uriString = contentUri.toString(),
                                yearLabel = year,
                                monthLabel = month,
                                mimeType = mime,
                                dateTakenMs = tsMs,
                                sourceLabel = sourceAlbum,
                                albumId = albumId
                            )
                        )
                        count++
                    }
                }
            }
        }

        val imgUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val vidUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        queryCollection(imgUri, "image/jpeg", "ms_img")
        queryCollection(vidUri, "video/mp4", "ms_vid")
        items.sortedByDescending { it.dateTakenMs }.take(limit)
    }
}

