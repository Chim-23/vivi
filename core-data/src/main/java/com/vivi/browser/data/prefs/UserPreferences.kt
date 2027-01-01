package com.vivi.browser.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vivi.browser.data.bookmark.BookmarkSyncRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("vivi_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val adblockEnabled = booleanPreferencesKey("adblock_enabled")
        val fontScale = floatPreferencesKey("font_scale")
        val readerFontSp = floatPreferencesKey("reader_font_sp")
        val darkInject = booleanPreferencesKey("dark_inject")
        val searchEngineId = stringPreferencesKey("search_engine_id")
        val customSearchTemplate = stringPreferencesKey("custom_search_template")
        val videoPrecheckEnabled = booleanPreferencesKey("video_precheck_enabled")
        val videoPlaybackCacheEnabled = booleanPreferencesKey("video_playback_cache_enabled")
        val videoDownloadCustomNameEnabled = booleanPreferencesKey("video_download_custom_name_enabled")
        val hideWelcomeBookmarkTiles = booleanPreferencesKey("hide_welcome_bookmark_tiles")
        val welcomeHiddenBookmarkIds = stringSetPreferencesKey("welcome_hidden_bookmark_ids")
        /** blank | welcome | custom */
        val homePageMode = stringPreferencesKey("home_page_mode")
        val customHomeUrl = stringPreferencesKey("custom_home_url")
        val hideVideoResourceBar = booleanPreferencesKey("hide_video_resource_bar")
        val externalUriBlockRules = stringSetPreferencesKey("external_uri_block_rules")
        val galleryImageBlockRules = stringSetPreferencesKey("gallery_image_block_rules")
        val videoFabOffsetEnd = floatPreferencesKey("video_fab_offset_end_dp")
        val videoFabOffsetBottom = floatPreferencesKey("video_fab_offset_bottom_dp")
        val playerLongPressSpeed = floatPreferencesKey("player_long_press_speed")
        val playerSeekRangeFraction = floatPreferencesKey("player_seek_range_fraction")
        val downloadListShowThumbnails = booleanPreferencesKey("download_list_show_thumbnails")
        val downloadListTapToOpen = booleanPreferencesKey("download_list_tap_to_open")
        val downloadListBlurThumbnails = booleanPreferencesKey("download_list_blur_thumbnails")
        val downloadListThumbnailBlurMode = stringPreferencesKey("download_list_thumbnail_blur_mode")
        val downloadStorageLocation = stringPreferencesKey("download_storage_location")
        val bookmarkAutoSyncToDownload = booleanPreferencesKey("bookmark_auto_sync_to_download")
        val bookmarkSyncHistoryJson = stringPreferencesKey("bookmark_sync_history_json")
        val legacyBlankHomeMigrated = booleanPreferencesKey("legacy_blank_home_migrated_v1")
        val downloadListPasswordLockEnabled = booleanPreferencesKey("download_list_password_lock_enabled")
        val downloadListPasswordTrust10Min = booleanPreferencesKey("download_list_password_trust_10min")
        val downloadListPasswordSalt = stringPreferencesKey("download_list_password_salt")
        val downloadListPasswordHash = stringPreferencesKey("download_list_password_hash")
        val downloadListSecurityQuestionId = stringPreferencesKey("download_list_security_question_id")
        val downloadListSecurityAnswerSalt = stringPreferencesKey("download_list_security_answer_salt")
        val downloadListSecurityAnswerHash = stringPreferencesKey("download_list_security_answer_hash")
    }

    val adblockEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.adblockEnabled] ?: true }
    val fontScale: Flow<Float> = context.dataStore.data.map { it[Keys.fontScale] ?: 1f }
    val readerFontSp: Flow<Float> = context.dataStore.data.map { it[Keys.readerFontSp] ?: 18f }
    val darkInject: Flow<Boolean> = context.dataStore.data.map { it[Keys.darkInject] ?: false }
    val searchEngineId: Flow<String> = context.dataStore.data.map {
        when (val id = it[Keys.searchEngineId] ?: "baidu") {
            "duckduckgo" -> "baidu"
            else -> id
        }
    }
    val customSearchTemplate: Flow<String> = context.dataStore.data.map {
        it[Keys.customSearchTemplate] ?: "https://www.baidu.com/s?wd=%s"
    }
    val videoPrecheckEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.videoPrecheckEnabled] ?: true
    }
    val videoPlaybackCacheEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.videoPlaybackCacheEnabled] ?: true
    }
    val videoDownloadCustomNameEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.videoDownloadCustomNameEnabled] ?: true
    }
    val hideWelcomeBookmarkTiles: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.hideWelcomeBookmarkTiles] ?: false
    }
    val welcomeHiddenBookmarkIds: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.welcomeHiddenBookmarkIds] ?: emptySet()
    }
    val homePageMode: Flow<String> = context.dataStore.data.map {
        it[Keys.homePageMode] ?: "welcome"
    }
    val customHomeUrl: Flow<String> = context.dataStore.data.map {
        it[Keys.customHomeUrl] ?: ""
    }
    val hideVideoResourceBar: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.hideVideoResourceBar] ?: false
    }
    val externalUriBlockRules: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.externalUriBlockRules] ?: emptySet()
    }
    val galleryImageBlockRules: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.galleryImageBlockRules] ?: emptySet()
    }
    val videoFabOffsetEnd: Flow<Float> = context.dataStore.data.map {
        it[Keys.videoFabOffsetEnd] ?: 0f
    }
    val videoFabOffsetBottom: Flow<Float> = context.dataStore.data.map {
        it[Keys.videoFabOffsetBottom] ?: VIDEO_FAB_OFFSET_BOTTOM_UNSET
    }
    val playerLongPressSpeed: Flow<Float> = context.dataStore.data.map {
        it[Keys.playerLongPressSpeed] ?: DEFAULT_PLAYER_LONG_PRESS_SPEED
    }
    val playerSeekRangeFraction: Flow<Float> = context.dataStore.data.map {
        it[Keys.playerSeekRangeFraction] ?: DEFAULT_PLAYER_SEEK_RANGE_FRACTION
    }
    val downloadListShowThumbnails: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.downloadListShowThumbnails] ?: true
    }
    val downloadListTapToOpen: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.downloadListTapToOpen] ?: true
    }
    val downloadStorageLocation: Flow<String> = context.dataStore.data.map {
        it[Keys.downloadStorageLocation] ?: "public_download"
    }
    val bookmarkAutoSyncToDownload: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.bookmarkAutoSyncToDownload] ?: false
    }
    val bookmarkSyncHistory: Flow<List<BookmarkSyncRecord>> = context.dataStore.data.map { prefs ->
        BookmarkSyncRecord.parseList(prefs[Keys.bookmarkSyncHistoryJson])
    }
    val downloadListThumbnailBlurMode: Flow<String> = context.dataStore.data.map { prefs ->
        when {
            prefs[Keys.downloadListThumbnailBlurMode] != null ->
                prefs[Keys.downloadListThumbnailBlurMode]!!
            prefs[Keys.downloadListBlurThumbnails] == false -> "none"
            else -> "all"
        }
    }
    val downloadListPasswordLockEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.downloadListPasswordLockEnabled] ?: false
    }
    val downloadListPasswordTrust10Min: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.downloadListPasswordTrust10Min] ?: false
    }

    suspend fun setAdblockEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.adblockEnabled] = value }
    }

    suspend fun setFontScale(value: Float) {
        context.dataStore.edit { it[Keys.fontScale] = value }
    }

    suspend fun setReaderFontSp(value: Float) {
        context.dataStore.edit { it[Keys.readerFontSp] = value.coerceIn(16f, 24f) }
    }

    suspend fun setDarkInject(value: Boolean) {
        context.dataStore.edit { it[Keys.darkInject] = value }
    }

    suspend fun setSearchEngineId(value: String) {
        context.dataStore.edit { it[Keys.searchEngineId] = value }
    }

    suspend fun setCustomSearchTemplate(value: String) {
        context.dataStore.edit { it[Keys.customSearchTemplate] = value }
    }

    suspend fun setVideoPrecheckEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.videoPrecheckEnabled] = value }
    }

    suspend fun setVideoPlaybackCacheEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.videoPlaybackCacheEnabled] = value }
    }

    suspend fun setVideoDownloadCustomNameEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.videoDownloadCustomNameEnabled] = value }
    }

    suspend fun setHideWelcomeBookmarkTiles(value: Boolean) {
        context.dataStore.edit { it[Keys.hideWelcomeBookmarkTiles] = value }
    }

    suspend fun hideWelcomeBookmark(id: Long) {
        val key = id.toString()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.welcomeHiddenBookmarkIds] ?: emptySet()
            prefs[Keys.welcomeHiddenBookmarkIds] = current + key
        }
    }

    suspend fun removeWelcomeHiddenBookmark(id: Long) {
        val key = id.toString()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.welcomeHiddenBookmarkIds] ?: emptySet()
            prefs[Keys.welcomeHiddenBookmarkIds] = current - key
        }
    }

    suspend fun setHomePageMode(value: String) {
        context.dataStore.edit { it[Keys.homePageMode] = value }
    }

    /**
     * 旧版曾把空白当作默认首页写入偏好；覆盖安装后若仍是唯一占位标签，改回欢迎页一次。
     */
    suspend fun migrateLegacyBlankHomeIfNeeded(savedTabUrls: List<String>): String {
        var result = homePageMode.first()
        val done = context.dataStore.data.map { it[Keys.legacyBlankHomeMigrated] ?: false }.first()
        if (done || result != "blank") return result
        val onlyPlaceholders = savedTabUrls.isEmpty() ||
            savedTabUrls.all { it.isBlank() || it == "about:blank" || it == "vivi://welcome" || it.contains("vivi.local") }
        if (!onlyPlaceholders) {
            context.dataStore.edit { it[Keys.legacyBlankHomeMigrated] = true }
            return result
        }
        context.dataStore.edit {
            it[Keys.homePageMode] = "welcome"
            it[Keys.legacyBlankHomeMigrated] = true
        }
        result = "welcome"
        return result
    }

    suspend fun setCustomHomeUrl(value: String) {
        context.dataStore.edit { it[Keys.customHomeUrl] = value }
    }

    suspend fun setHideVideoResourceBar(value: Boolean) {
        context.dataStore.edit { it[Keys.hideVideoResourceBar] = value }
    }

    suspend fun addExternalUriBlockRule(rule: String) {
        if (rule.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.externalUriBlockRules] ?: emptySet()
            prefs[Keys.externalUriBlockRules] = current + rule
        }
    }

    suspend fun removeExternalUriBlockRule(rule: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.externalUriBlockRules] ?: emptySet()
            prefs[Keys.externalUriBlockRules] = current - rule
        }
    }

    suspend fun addGalleryImageBlockRule(rule: String) {
        val trimmed = rule.trim()
        if (trimmed.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.galleryImageBlockRules] ?: emptySet()
            prefs[Keys.galleryImageBlockRules] = current + trimmed
        }
    }

    suspend fun removeGalleryImageBlockRule(rule: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.galleryImageBlockRules] ?: emptySet()
            prefs[Keys.galleryImageBlockRules] = current - rule
        }
    }

    suspend fun setVideoFabOffset(endDp: Float, bottomDp: Float) {
        context.dataStore.edit {
            it[Keys.videoFabOffsetEnd] = endDp.coerceIn(0f, 280f)
            it[Keys.videoFabOffsetBottom] = bottomDp.coerceIn(0f, 480f)
        }
    }

    suspend fun setPlayerLongPressSpeed(speed: Float) {
        context.dataStore.edit {
            it[Keys.playerLongPressSpeed] = speed.coerceIn(
                MIN_PLAYER_LONG_PRESS_SPEED,
                MAX_PLAYER_LONG_PRESS_SPEED,
            )
        }
    }

    suspend fun setPlayerSeekRangeFraction(fraction: Float) {
        context.dataStore.edit {
            it[Keys.playerSeekRangeFraction] = fraction.coerceIn(
                MIN_PLAYER_SEEK_RANGE_FRACTION,
                MAX_PLAYER_SEEK_RANGE_FRACTION,
            )
        }
    }

    suspend fun setDownloadListShowThumbnails(enabled: Boolean) {
        context.dataStore.edit { it[Keys.downloadListShowThumbnails] = enabled }
    }

    suspend fun setDownloadListTapToOpen(enabled: Boolean) {
        context.dataStore.edit { it[Keys.downloadListTapToOpen] = enabled }
    }

    suspend fun setDownloadStorageLocation(location: String) {
        context.dataStore.edit {
            it[Keys.downloadStorageLocation] = when (location) {
                "app_external", "app_internal" -> location
                else -> "public_download"
            }
        }
    }

    suspend fun setDownloadListThumbnailBlurMode(mode: String) {
        context.dataStore.edit { it[Keys.downloadListThumbnailBlurMode] = mode }
    }

    suspend fun setDownloadListPasswordTrust10Min(enabled: Boolean) {
        context.dataStore.edit { it[Keys.downloadListPasswordTrust10Min] = enabled }
    }

    suspend fun verifyDownloadListPassword(password: String): Boolean {
        val snapshot = context.dataStore.data.first()
        return DownloadListPasswordLock.verify(
            password,
            snapshot[Keys.downloadListPasswordSalt],
            snapshot[Keys.downloadListPasswordHash],
        )
    }

    suspend fun setDownloadListPasswordLock(
        password: String,
        questionId: String,
        securityAnswer: String,
    ) {
        val passwordSalt = DownloadListPasswordLock.newSalt()
        val answerSalt = DownloadListPasswordLock.newSalt()
        val normalizedAnswer = DownloadListPasswordLock.normalizeAnswer(securityAnswer)
        context.dataStore.edit { prefs ->
            prefs[Keys.downloadListPasswordLockEnabled] = true
            prefs[Keys.downloadListPasswordSalt] = passwordSalt
            prefs[Keys.downloadListPasswordHash] = DownloadListPasswordLock.hash(password, passwordSalt)
            prefs[Keys.downloadListSecurityQuestionId] = questionId
            prefs[Keys.downloadListSecurityAnswerSalt] = answerSalt
            prefs[Keys.downloadListSecurityAnswerHash] =
                DownloadListPasswordLock.hash(normalizedAnswer, answerSalt)
        }
    }

    suspend fun disableDownloadListPasswordLock(password: String): Boolean {
        if (!verifyDownloadListPassword(password)) return false
        context.dataStore.edit { prefs ->
            prefs[Keys.downloadListPasswordLockEnabled] = false
            prefs.remove(Keys.downloadListPasswordSalt)
            prefs.remove(Keys.downloadListPasswordHash)
            prefs.remove(Keys.downloadListSecurityQuestionId)
            prefs.remove(Keys.downloadListSecurityAnswerSalt)
            prefs.remove(Keys.downloadListSecurityAnswerHash)
        }
        return true
    }

    suspend fun resetDownloadListPasswordViaSecurityAnswer(
        answer: String,
        newPassword: String,
    ): Boolean {
        val snapshot = context.dataStore.data.first()
        val answerSalt = snapshot[Keys.downloadListSecurityAnswerSalt]
        val answerHash = snapshot[Keys.downloadListSecurityAnswerHash]
        val normalized = DownloadListPasswordLock.normalizeAnswer(answer)
        if (!DownloadListPasswordLock.verify(normalized, answerSalt, answerHash)) {
            return false
        }
        val passwordSalt = DownloadListPasswordLock.newSalt()
        context.dataStore.edit { prefs ->
            prefs[Keys.downloadListPasswordSalt] = passwordSalt
            prefs[Keys.downloadListPasswordHash] =
                DownloadListPasswordLock.hash(newPassword, passwordSalt)
            prefs[Keys.downloadListPasswordLockEnabled] = true
        }
        return true
    }

    suspend fun downloadListSecurityQuestionId(): String =
        context.dataStore.data.first()[Keys.downloadListSecurityQuestionId].orEmpty()

    suspend fun setBookmarkAutoSyncToDownload(enabled: Boolean) {
        context.dataStore.edit { it[Keys.bookmarkAutoSyncToDownload] = enabled }
    }

    suspend fun appendBookmarkSyncRecord(record: BookmarkSyncRecord) {
        context.dataStore.edit { prefs ->
            val current = BookmarkSyncRecord.parseList(prefs[Keys.bookmarkSyncHistoryJson])
            val next = listOf(record) + current.take(79)
            prefs[Keys.bookmarkSyncHistoryJson] = BookmarkSyncRecord.serializeList(next)
        }
    }

    suspend fun clearBookmarkSyncHistory() {
        context.dataStore.edit { it.remove(Keys.bookmarkSyncHistoryJson) }
    }

    suspend fun setPlayerPlaybackSettings(longPressSpeed: Float, seekRangeFraction: Float) {
        context.dataStore.edit {
            it[Keys.playerLongPressSpeed] = longPressSpeed.coerceIn(
                MIN_PLAYER_LONG_PRESS_SPEED,
                MAX_PLAYER_LONG_PRESS_SPEED,
            )
            it[Keys.playerSeekRangeFraction] = seekRangeFraction.coerceIn(
                MIN_PLAYER_SEEK_RANGE_FRACTION,
                MAX_PLAYER_SEEK_RANGE_FRACTION,
            )
        }
    }

    companion object {
        /** 未拖动过时为右侧垂直居中；≥0 为自底向上的偏移 dp */
        const val VIDEO_FAB_OFFSET_BOTTOM_UNSET = -1f
        const val DEFAULT_PLAYER_LONG_PRESS_SPEED = 2f
        const val MIN_PLAYER_LONG_PRESS_SPEED = 1f
        const val MAX_PLAYER_LONG_PRESS_SPEED = 3f
        const val DEFAULT_PLAYER_SEEK_RANGE_FRACTION = 0.10f
        const val MIN_PLAYER_SEEK_RANGE_FRACTION = 0.03f
        const val MAX_PLAYER_SEEK_RANGE_FRACTION = 0.50f
    }
}