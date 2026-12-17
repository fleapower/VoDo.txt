package com.vodotxt.data

import android.content.Context
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import java.util.*

class SyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val settingsRepo = SettingsRepository.getInstance(applicationContext)
        val todoRepo = TodoRepository.getInstance(applicationContext)
        
        val provider = settingsRepo.cloudSyncProvider.value
        if (provider == CloudSyncProvider.NONE) return Result.success()

        val todoFileUri = settingsRepo.todoFileUri.value
        val archiveFileUri = settingsRepo.archiveFileUri.value
        val initialSyncMode = inputData.getString("initial_sync_mode")

        if (provider == CloudSyncProvider.NEXTCLOUD) {
            val serverUrl = settingsRepo.nextcloudServerUrl.value
            val username = settingsRepo.nextcloudUsername.value
            val password = settingsRepo.nextcloudAppPassword.value
            if (serverUrl.isNullOrBlank() || username.isNullOrBlank() || password.isNullOrBlank()) {
                return Result.success()
            }

            val webDav = WebDavHelper(serverUrl, username, password)

            try {
                val todoFileName = getFileNameFromUri(todoFileUri, "todo.txt")
                val todoUpdated = syncWebDavFile(todoFileName, todoFileUri, todoRepo, settingsRepo, webDav, initialSyncMode, isArchive = false)

                var archiveUpdated = false
                if (archiveFileUri != null) {
                    val archiveFileName = getFileNameFromUri(archiveFileUri, "done.txt")
                    archiveUpdated = syncWebDavFile(archiveFileName, archiveFileUri, todoRepo, settingsRepo, webDav, initialSyncMode, isArchive = true)
                }

                val outputData = androidx.work.Data.Builder()
                    .putBoolean("file_updated", todoUpdated || archiveUpdated)
                    .build()
                return Result.success(outputData)
            } catch (e: Exception) {
                Log.e("SyncWorker", "Nextcloud sync exception", e)
                return Result.retry()
            }
        }

        // 1. Authenticate Google Drive
        val accountName = settingsRepo.googleAccountEmail.value
        if (accountName.isNullOrBlank()) return Result.success()

        val credential = GoogleAccountCredential.usingOAuth2(
            applicationContext, Collections.singleton(DriveScopes.DRIVE_FILE)
        ).setSelectedAccountName(accountName)

        val driveService = Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName("vodo.txt").build()

        val driveHelper = DriveServiceHelper(driveService)

        // Ensure vodo.txt subfolder exists in root
        var folderId = settingsRepo.driveFolderId.value
        if (folderId.isNullOrBlank()) {
            folderId = driveHelper.searchFile("vodo.txt", "root") 
                ?: driveHelper.createFolder("vodo.txt", "root")
            if (!folderId.isNullOrBlank()) {
                settingsRepo.setDriveFolder(folderId, "vodo.txt")
            } else {
                return Result.success()
            }
        } else {
            try {
                driveHelper.getFileMetadata(folderId)
            } catch (e: com.google.api.client.googleapis.json.GoogleJsonResponseException) {
                if (e.statusCode == 404) {
                    Log.w("SyncWorker", "Cached drive folder ID not found on server, recreating...")
                    folderId = driveHelper.searchFile("vodo.txt", "root") 
                        ?: driveHelper.createFolder("vodo.txt", "root")
                    if (!folderId.isNullOrBlank()) {
                        settingsRepo.setDriveFolder(folderId, "vodo.txt")
                    } else {
                        return Result.retry()
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            // 2. Sync main todo file
            val todoFileName = getFileNameFromUri(todoFileUri, "todo.txt")
            val todoUpdated = syncFile(
                todoFileName, 
                todoFileUri, 
                folderId, 
                todoRepo, 
                settingsRepo, 
                driveHelper, 
                initialSyncMode,
                isArchive = false
            )
            
            // 3. Sync archive file
            var archiveUpdated = false
            if (archiveFileUri != null) {
                val archiveFileName = getFileNameFromUri(archiveFileUri, "done.txt")
                archiveUpdated = syncFile(
                    archiveFileName, 
                    archiveFileUri, 
                    folderId, 
                    todoRepo, 
                    settingsRepo, 
                    driveHelper, 
                    initialSyncMode,
                    isArchive = true
                )
            }

            val outputData = androidx.work.Data.Builder()
                .putBoolean("file_updated", todoUpdated || archiveUpdated)
                .build()

            return Result.success(outputData)
        } catch (e: Exception) {
            Log.e("SyncWorker", "Google Drive sync exception", e)
            return Result.retry()
        }
    }

    private fun getFileNameFromUri(uriString: String?, default: String): String {
        if (uriString == null) return default
        return try {
            val uri = uriString.toUri()
            val cursor = applicationContext.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) it.getString(index) else default
                } else default
            } ?: default
        } catch (_: Exception) {
            default
        }
    }

    private enum class SyncAction { UPLOAD, DOWNLOAD, CONFLICT, NO_OP }

    private fun determineSyncAction(
        localHasContent: Boolean,
        remoteHasContent: Boolean,
        currentLocalHash: String,
        currentCloudHash: String,
        anchorLocalHash: String,
        anchorCloudHash: String,
        forceMode: String?
    ): SyncAction {
        if (forceMode == "LOCAL_WINS") return SyncAction.UPLOAD
        if (forceMode == "REMOTE_WINS") return SyncAction.DOWNLOAD

        // If remote file does not exist (404 / empty), always upload local data to initialize it
        if (!remoteHasContent) {
            return if (localHasContent) SyncAction.UPLOAD else SyncAction.NO_OP
        }

        // Initial setup or switched sync provider (anchors empty)
        if (anchorLocalHash.isEmpty() || anchorCloudHash.isEmpty()) {
            return if (localHasContent) {
                if (currentLocalHash == currentCloudHash && currentLocalHash.isNotEmpty()) {
                    SyncAction.NO_OP
                } else {
                    SyncAction.CONFLICT
                }
            } else {
                SyncAction.DOWNLOAD
            }
        }

        // Hashes match: up to date
        if (currentLocalHash == currentCloudHash && currentLocalHash.isNotEmpty()) {
            return SyncAction.NO_OP
        }

        val localChanged = currentLocalHash != anchorLocalHash
        val cloudChanged = currentCloudHash != anchorCloudHash

        return when {
            localChanged && cloudChanged -> SyncAction.CONFLICT
            localChanged -> SyncAction.UPLOAD
            cloudChanged -> SyncAction.DOWNLOAD
            else -> SyncAction.UPLOAD
        }
    }

    private suspend fun handleConflict(
        fileName: String,
        localUri: String?,
        todoRepo: TodoRepository,
        settingsRepo: SettingsRepository
    ) {
        Log.w("SyncWorker", "CONFLICT in $fileName. Creating local backup.")
        val todos = todoRepo.loadTodos(localUri)
        val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayTimestamp = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm:ss", Locale.getDefault()).format(Date())

        settingsRepo.setSyncConflict(fileName, displayTimestamp)

        val conflictFolder = settingsRepo.conflictFolderUri.value
        if (conflictFolder != null) {
            val baseName = fileName.substringBeforeLast('.')
            val extension = fileName.substringAfterLast('.', "txt")
            val conflictName = "${baseName}_$timestamp.$extension"
            todoRepo.saveConflict(todos, conflictFolder, conflictName)
        } else {
            todoRepo.saveTodos(todos, "${localUri ?: (applicationContext.filesDir.absolutePath + "/" + fileName)}.conflict", ChangeOrigin.USER)
        }
    }

    private suspend fun syncFile(
        fileName: String,
        localUri: String?,
        folderId: String,
        todoRepo: TodoRepository,
        settingsRepo: SettingsRepository,
        driveHelper: DriveServiceHelper,
        forceMode: String?,
        isArchive: Boolean
    ): Boolean {
        val existingDriveId = driveHelper.searchFile(fileName, folderId)
        val driveFileId = existingDriveId ?: driveHelper.createFile(fileName, folderId)
        
        if (driveFileId != null) {
            val anchorLocalHash = if (isArchive) settingsRepo.anchorArchiveLocalHash else settingsRepo.anchorTodoLocalHash
            val anchorCloudHash = if (isArchive) settingsRepo.anchorArchiveCloudHash else settingsRepo.anchorTodoCloudHash

            val remoteContent = driveHelper.readFile(driveFileId)
            val remoteMeta = driveHelper.getFileMetadata(driveFileId)
            val currentCloudHash = remoteMeta.md5Checksum ?: ""

            val localContentList = todoRepo.loadTodos(localUri)
            val localContent = localContentList.joinToString("\n") { TodoParser.toLine(it) }
            val currentLocalHash = todoRepo.getLocalHash(localUri)

            val action = determineSyncAction(
                localHasContent = localContent.isNotBlank(),
                remoteHasContent = remoteContent.isNotBlank(),
                currentLocalHash = currentLocalHash,
                currentCloudHash = currentCloudHash,
                anchorLocalHash = anchorLocalHash,
                anchorCloudHash = anchorCloudHash,
                forceMode = forceMode
            )

            Log.d("SyncWorker", "Drive Sync Action for $fileName: $action (forceMode=$forceMode)")

            return when (action) {
                SyncAction.NO_OP -> {
                    if (isArchive) settingsRepo.setArchiveAnchors(currentLocalHash, currentCloudHash)
                    else settingsRepo.setTodoAnchors(currentLocalHash, currentCloudHash)
                    false
                }
                SyncAction.UPLOAD -> {
                    uploadLocalFile(localUri, driveFileId, isArchive, todoRepo, settingsRepo, driveHelper, currentCloudHash)
                }
                SyncAction.DOWNLOAD -> {
                    if (remoteContent.isNotBlank()) {
                        val todos = remoteContent.split("\n").filter { it.isNotBlank() }.map { TodoParser.parse(it) }
                        todoRepo.saveTodos(todos, localUri, ChangeOrigin.REMOTE)
                        val newLocalHash = todoRepo.getLocalHash(localUri)
                        if (isArchive) settingsRepo.setArchiveAnchors(newLocalHash, currentCloudHash)
                        else settingsRepo.setTodoAnchors(newLocalHash, currentCloudHash)
                        true
                    } else false
                }
                SyncAction.CONFLICT -> {
                    handleConflict(fileName, localUri, todoRepo, settingsRepo)
                    false
                }
            }
        }
        return false
    }

    private suspend fun uploadLocalFile(
        localUri: String?,
        driveFileId: String,
        isArchive: Boolean,
        todoRepo: TodoRepository,
        settingsRepo: SettingsRepository,
        driveHelper: DriveServiceHelper,
        fallbackCloudHash: String = ""
    ): Boolean {
        val localContentList = todoRepo.loadTodos(localUri)
        val localContent = localContentList.joinToString("\n") { TodoParser.toLine(it) }
        driveHelper.saveFile(driveFileId, localContent)
        
        val newLocalHash = todoRepo.getLocalHash(localUri)
        val newCloudHash = driveHelper.getFileMetadata(driveFileId).md5Checksum ?: fallbackCloudHash
        
        if (isArchive) {
            settingsRepo.setArchiveAnchors(newLocalHash, newCloudHash)
        } else {
            settingsRepo.setTodoAnchors(newLocalHash, newCloudHash)
        }
        return true
    }

    private suspend fun syncWebDavFile(
        fileName: String,
        localUri: String?,
        todoRepo: TodoRepository,
        settingsRepo: SettingsRepository,
        webDav: WebDavHelper,
        forceMode: String?,
        isArchive: Boolean
    ): Boolean {
        val anchorLocalHash = if (isArchive) settingsRepo.anchorArchiveLocalHash else settingsRepo.anchorTodoLocalHash
        val anchorCloudHash = if (isArchive) settingsRepo.anchorArchiveCloudHash else settingsRepo.anchorTodoCloudHash

        val remoteContent = webDav.readFile(fileName)
        val currentCloudHash = webDav.getFileETag(fileName)

        val localContentList = todoRepo.loadTodos(localUri)
        val localContent = localContentList.joinToString("\n") { TodoParser.toLine(it) }
        val currentLocalHash = todoRepo.getLocalHash(localUri)

        val action = determineSyncAction(
            localHasContent = localContent.isNotBlank(),
            remoteHasContent = remoteContent.isNotBlank(),
            currentLocalHash = currentLocalHash,
            currentCloudHash = currentCloudHash,
            anchorLocalHash = anchorLocalHash,
            anchorCloudHash = anchorCloudHash,
            forceMode = forceMode
        )

        Log.d("SyncWorker", "Nextcloud Sync Action for $fileName: $action (forceMode=$forceMode)")

        return when (action) {
            SyncAction.NO_OP -> {
                if (isArchive) settingsRepo.setArchiveAnchors(currentLocalHash, currentCloudHash)
                else settingsRepo.setTodoAnchors(currentLocalHash, currentCloudHash)
                false
            }
            SyncAction.UPLOAD -> {
                uploadWebDavFile(localUri, fileName, isArchive, todoRepo, settingsRepo, webDav, currentCloudHash)
            }
            SyncAction.DOWNLOAD -> {
                if (remoteContent.isNotBlank()) {
                    val todos = remoteContent.split("\n").filter { it.isNotBlank() }.map { TodoParser.parse(it) }
                    todoRepo.saveTodos(todos, localUri, ChangeOrigin.REMOTE)
                    val newLocalHash = todoRepo.getLocalHash(localUri)
                    if (isArchive) settingsRepo.setArchiveAnchors(newLocalHash, currentCloudHash)
                    else settingsRepo.setTodoAnchors(newLocalHash, currentCloudHash)
                    true
                } else false
            }
            SyncAction.CONFLICT -> {
                handleConflict(fileName, localUri, todoRepo, settingsRepo)
                false
            }
        }
    }

    private suspend fun uploadWebDavFile(
        localUri: String?,
        fileName: String,
        isArchive: Boolean,
        todoRepo: TodoRepository,
        settingsRepo: SettingsRepository,
        webDav: WebDavHelper,
        fallbackCloudHash: String = ""
    ): Boolean {
        val localContentList = todoRepo.loadTodos(localUri)
        val localContent = localContentList.joinToString("\n") { TodoParser.toLine(it) }
        val saveCode = webDav.saveFile(fileName, localContent)

        if (saveCode in 200..299) {
            val newLocalHash = todoRepo.getLocalHash(localUri)
            val newCloudHash = webDav.getFileETag(fileName).ifBlank { fallbackCloudHash }

            if (isArchive) {
                settingsRepo.setArchiveAnchors(newLocalHash, newCloudHash)
            } else {
                settingsRepo.setTodoAnchors(newLocalHash, newCloudHash)
            }
            return true
        } else {
            Log.e("SyncWorker", "Failed to upload $fileName to Nextcloud, response code: $saveCode")
            return false
        }
    }
}
