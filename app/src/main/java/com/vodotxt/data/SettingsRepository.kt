package com.vodotxt.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class AppTheme { LIGHT, DARK, SYSTEM }
enum class SwipeAction { COMPLETE, POSTPONE, NONE }

class SettingsRepository private constructor(context: Context) {
    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context, MasterKey.DEFAULT_MASTER_KEY_ALIAS)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        val encryptedPrefs = EncryptedSharedPreferences.create(
            context,
            "settings_encrypted",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        // Automatically migrate any existing unencrypted settings from v3.x ("settings")
        val oldPrefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (oldPrefs.all.isNotEmpty()) {
            encryptedPrefs.edit {
                for ((key, value) in oldPrefs.all) {
                    if (!encryptedPrefs.contains(key)) {
                        when (value) {
                            is String -> putString(key, value)
                            is Int -> putInt(key, value)
                            is Boolean -> putBoolean(key, value)
                            is Float -> putFloat(key, value)
                            is Long -> putLong(key, value)
                            is Set<*> -> @Suppress("UNCHECKED_CAST") putStringSet(key, value as Set<String>)
                        }
                    }
                }
            }
        }
        encryptedPrefs
    } catch (_: Exception) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    private val _fontSize = MutableStateFlow(prefs.getInt("font_size", 16))
    val fontSize: StateFlow<Int> = _fontSize

    private val _theme = MutableStateFlow(AppTheme.valueOf(prefs.getString("theme", AppTheme.SYSTEM.name) ?: AppTheme.SYSTEM.name))
    val theme: StateFlow<AppTheme> = _theme

    private val _showCheckboxes = MutableStateFlow(prefs.getBoolean("show_checkboxes", true))
    val showCheckboxes: StateFlow<Boolean> = _showCheckboxes

    private val _todoFileUri = MutableStateFlow(prefs.getString("todo_file_uri", null))
    val todoFileUri: StateFlow<String?> = _todoFileUri

    private val _archiveFileUri = MutableStateFlow(prefs.getString("archive_file_uri", null))
    val archiveFileUri: StateFlow<String?> = _archiveFileUri

    private val _driveSyncEnabled = MutableStateFlow(prefs.getBoolean("drive_sync_enabled", false))
    val driveSyncEnabled: StateFlow<Boolean> = _driveSyncEnabled

    private val _cloudSyncProvider = MutableStateFlow(
        try {
            CloudSyncProvider.valueOf(prefs.getString("cloud_sync_provider", if (prefs.getBoolean("drive_sync_enabled", false)) "GOOGLE_DRIVE" else "NONE") ?: "NONE")
        } catch (_: Exception) {
            CloudSyncProvider.NONE
        }
    )
    val cloudSyncProvider: StateFlow<CloudSyncProvider> = _cloudSyncProvider

    private val _nextcloudServerUrl = MutableStateFlow(prefs.getString("nextcloud_server_url", ""))
    val nextcloudServerUrl: StateFlow<String?> = _nextcloudServerUrl

    private val _nextcloudUsername = MutableStateFlow(prefs.getString("nextcloud_username", ""))
    val nextcloudUsername: StateFlow<String?> = _nextcloudUsername

    private val _nextcloudAppPassword = MutableStateFlow(prefs.getString("nextcloud_app_password", ""))
    val nextcloudAppPassword: StateFlow<String?> = _nextcloudAppPassword

    private val _googleAccountEmail = MutableStateFlow(prefs.getString("google_account_email", null))
    val googleAccountEmail: StateFlow<String?> = _googleAccountEmail

    private val _driveFolderId = MutableStateFlow(prefs.getString("drive_folder_id", null))
    val driveFolderId: StateFlow<String?> = _driveFolderId

    private val _driveFolderName = MutableStateFlow(prefs.getString("drive_folder_name", null))
    val driveFolderName: StateFlow<String?> = _driveFolderName

    private val _lastFilterId = MutableStateFlow(prefs.getString("last_filter_id", null))
    val lastFilterId: StateFlow<String?> = _lastFilterId

    private val _swipeRightAction = MutableStateFlow(SwipeAction.valueOf(prefs.getString("swipe_right_action", SwipeAction.NONE.name) ?: SwipeAction.NONE.name))
    val swipeRightAction: StateFlow<SwipeAction> = _swipeRightAction

    private val _doubleTapToComplete = MutableStateFlow(prefs.getBoolean("double_tap_to_complete", false))
    val doubleTapToComplete: StateFlow<Boolean> = _doubleTapToComplete

    private val _keepLastTag = MutableStateFlow(prefs.getBoolean("keep_last_tag", true))
    val keepLastTag: StateFlow<Boolean> = _keepLastTag

    private val _addCreationDate = MutableStateFlow(prefs.getBoolean("add_creation_date", false))
    val addCreationDate: StateFlow<Boolean> = _addCreationDate

    private val _conflictFolderUri = MutableStateFlow(prefs.getString("conflict_folder_uri", null))
    val conflictFolderUri: StateFlow<String?> = _conflictFolderUri

    private val _debugLoggingEnabled = MutableStateFlow(prefs.getBoolean("debug_logging_enabled", false))
    val debugLoggingEnabled: StateFlow<Boolean> = _debugLoggingEnabled

    // Sync Conflict Info
    private val _syncConflictFile = MutableStateFlow(prefs.getString("sync_conflict_file", null))
    val syncConflictFile: StateFlow<String?> = _syncConflictFile

    private val _syncConflictTime = MutableStateFlow(prefs.getString("sync_conflict_time", null))
    val syncConflictTime: StateFlow<String?> = _syncConflictTime

    // Sync Anchors: The hashes of the files at the moment of the last successful sync
    var anchorTodoLocalHash: String
        get() = prefs.getString("anchor_todo_local_hash", "") ?: ""
        private set(value) = prefs.edit { putString("anchor_todo_local_hash", value) }

    var anchorTodoCloudHash: String
        get() = prefs.getString("anchor_todo_cloud_hash", "") ?: ""
        private set(value) = prefs.edit { putString("anchor_todo_cloud_hash", value) }

    var anchorArchiveLocalHash: String
        get() = prefs.getString("anchor_archive_local_hash", "") ?: ""
        private set(value) = prefs.edit { putString("anchor_archive_local_hash", value) }

    var anchorArchiveCloudHash: String
        get() = prefs.getString("anchor_archive_cloud_hash", "") ?: ""
        private set(value) = prefs.edit { putString("anchor_archive_cloud_hash", value) }

    fun setTodoAnchors(localHash: String, cloudHash: String) {
        anchorTodoLocalHash = localHash
        anchorTodoCloudHash = cloudHash
    }

    fun setArchiveAnchors(localHash: String, cloudHash: String) {
        anchorArchiveLocalHash = localHash
        anchorArchiveCloudHash = cloudHash
    }

    fun setFontSize(size: Int) {
        _fontSize.value = size
        prefs.edit { putInt("font_size", size) }
    }

    fun setTheme(theme: AppTheme) {
        _theme.value = theme
        prefs.edit { putString("theme", theme.name) }
    }

    fun setShowCheckboxes(show: Boolean) {
        _showCheckboxes.value = show
        prefs.edit { putBoolean("show_checkboxes", show) }
    }

    fun setTodoFileUri(uri: String?) {
        _todoFileUri.value = uri
        prefs.edit { putString("todo_file_uri", uri) }
    }

    fun setArchiveFileUri(uri: String?) {
        _archiveFileUri.value = uri
        prefs.edit { putString("archive_file_uri", uri) }
    }

    fun setDriveSyncEnabled(enabled: Boolean) {
        _driveSyncEnabled.value = enabled
        prefs.edit { putBoolean("drive_sync_enabled", enabled) }
        if (enabled && _cloudSyncProvider.value == CloudSyncProvider.NONE) {
            setCloudSyncProvider(CloudSyncProvider.GOOGLE_DRIVE)
        } else if (!enabled && _cloudSyncProvider.value == CloudSyncProvider.GOOGLE_DRIVE) {
            setCloudSyncProvider(CloudSyncProvider.NONE)
        }
    }

    fun setCloudSyncProvider(provider: CloudSyncProvider) {
        val oldProvider = _cloudSyncProvider.value
        _cloudSyncProvider.value = provider
        prefs.edit { 
            putString("cloud_sync_provider", provider.name)
            putBoolean("drive_sync_enabled", provider == CloudSyncProvider.GOOGLE_DRIVE)
        }
        if (oldProvider != provider) {
            setTodoAnchors("", "")
            setArchiveAnchors("", "")
        }
    }

    fun setNextcloudSettings(url: String?, user: String?, pass: String?) {
        var secureUrl = url?.trim() ?: ""
        if (secureUrl.isNotBlank() && !secureUrl.startsWith("https://", ignoreCase = true)) {
            secureUrl = if (secureUrl.startsWith("http://", ignoreCase = true)) {
                secureUrl.replaceFirst("http://", "https://", ignoreCase = true)
            } else {
                "https://$secureUrl"
            }
        }
        _nextcloudServerUrl.value = secureUrl
        _nextcloudUsername.value = user
        _nextcloudAppPassword.value = pass
        prefs.edit {
            putString("nextcloud_server_url", secureUrl)
            putString("nextcloud_username", user)
            putString("nextcloud_app_password", pass)
        }
    }

    fun setGoogleAccountEmail(email: String?) {
        _googleAccountEmail.value = email
        prefs.edit { putString("google_account_email", email) }
    }

    fun setDriveFolder(id: String?, name: String?) {
        _driveFolderId.value = id
        _driveFolderName.value = name
        prefs.edit {
            putString("drive_folder_id", id)
            putString("drive_folder_name", name)
        }
    }

    fun setLastFilterId(id: String?) {
        _lastFilterId.value = id
        prefs.edit { putString("last_filter_id", id) }
    }

    fun setSwipeRightAction(action: SwipeAction) {
        _swipeRightAction.value = action
        prefs.edit { putString("swipe_right_action", action.name) }
    }

    fun setDoubleTapToComplete(enabled: Boolean) {
        _doubleTapToComplete.value = enabled
        prefs.edit { putBoolean("double_tap_to_complete", enabled) }
    }

    fun setKeepLastTag(enabled: Boolean) {
        _keepLastTag.value = enabled
        prefs.edit { putBoolean("keep_last_tag", enabled) }
    }

    fun setDebugLoggingEnabled(enabled: Boolean) {
        _debugLoggingEnabled.value = enabled
        prefs.edit { putBoolean("debug_logging_enabled", enabled) }
        if (!enabled) {
            DebugLogger.clear()
        }
    }

    fun setAddCreationDate(enabled: Boolean) {
        _addCreationDate.value = enabled
        prefs.edit { putBoolean("add_creation_date", enabled) }
    }

    fun setConflictFolderUri(uri: String?) {
        _conflictFolderUri.value = uri
        prefs.edit { putString("conflict_folder_uri", uri) }
    }

    fun setSyncConflict(fileName: String?, time: String?) {
        _syncConflictFile.value = fileName
        _syncConflictTime.value = time
        prefs.edit {
            putString("sync_conflict_file", fileName)
            putString("sync_conflict_time", time)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
