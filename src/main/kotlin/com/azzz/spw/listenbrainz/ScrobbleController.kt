package com.azzz.spw.listenbrainz

import com.xuncorp.spw.workshop.api.PlaybackExtensionPoint.MediaItem
import com.xuncorp.spw.workshop.api.UnstableSpwWorkshopApi
import com.xuncorp.spw.workshop.api.WorkshopApi
import com.xuncorp.spw.workshop.api.config.ConfigHelper
import com.xuncorp.spw.workshop.api.config.ConfigManager
import java.time.Instant
import java.util.concurrent.Executors
import java.util.function.Consumer

/**
 * 跟踪当前曲目、判断是否达到 ListenBrainz 的记录门槛，并把播放事件提交给 [ListenBrainzClient]。
 *
 * 所有播放器回调都先进入单线程后台执行器，避免阻塞 SPW 的播放线程；网络请求也在该线程内完成。
 */
@OptIn(UnstableSpwWorkshopApi::class)
class ScrobbleController {

    private val configManager: ConfigManager = WorkshopApi.manager.createConfigManager()
    private val config: ConfigHelper = configManager.getConfig()

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "listenbrainz-scrobbler").apply {
            isDaemon = true
        }
    }

    private val client = ListenBrainzClient()
    private val settingsListener = Consumer<ConfigHelper> { reloadSettings() }

    @Volatile
    private var enabled = true

    @Volatile
    private var token = ""

    @Volatile
    private var sendPlayingNow = true

    @Volatile
    private var thresholdPercent = 50.0

    @Volatile
    private var session: TrackSession? = null

    fun start() {
        reloadSettings()
        configManager.addConfigChangeListener(settingsListener)
    }

    fun stop() {
        configManager.removeConfigChangeListener(settingsListener)
        executor.shutdown()
        client.close()
        session = null
    }

    /** 播放或曲目就绪时调用：刷新当前曲目，必要时发送 playing_now。 */
    fun onPlay() = submit {
        refreshCurrent(sendPlayingNow = true)
    }

    /** 每秒进度回调：更新当前曲目并检查是否达到记录门槛。 */
    fun onPosition(position: Long) = submit {
        refreshCurrent()
        val current = session ?: return@submit
        checkThreshold(current, position)
    }

    /** 曲目自然结束时调用：已播放完成的曲目按完整 listen 提交。 */
    fun onTrackEnded() = submit {
        refreshCurrent()
        val current = session ?: return@submit
        submitScrobble(current, trackEnded = true)
    }

    /** 配置页“测试 Token”按钮入口。 */
    fun testConnection() = submit {
        if (token.isBlank()) {
            toast("请先填写 ListenBrainz User Token", WorkshopApi.Ui.ToastType.Warning)
            return@submit
        }
        val ok = client.validateToken(token)
        toast(
            if (ok) "ListenBrainz Token 校验成功" else "Token 无效或网络不可达",
            if (ok) WorkshopApi.Ui.ToastType.Success else WorkshopApi.Ui.ToastType.Error
        )
    }

    private fun reloadSettings() {
        config.reload()
        enabled = config.get("enabled", true)
        token = config.get("token", "").trim()
        sendPlayingNow = config.get("playing_now", true)
        thresholdPercent = config.get("threshold_percent", 50.0).coerceIn(0.0, 100.0)
    }

    private fun submit(block: () -> Unit) {
        if (executor.isShutdown) return
        executor.submit {
            try {
                block()
            } catch (e: Exception) {
                println("[ListenBrainz] 后台任务失败: ${e.message}")
            }
        }
    }

    private fun refreshCurrent(sendPlayingNow: Boolean = false) {
        if (!enabled) return

        val item = try {
            WorkshopApi.playback.getCurrentMediaItem()
        } catch (e: Exception) {
            println("[ListenBrainz] 读取当前曲目失败: ${e.message}")
            return
        } ?: return

        val current = session
        if (current == null || !sameTrack(current.item, item)) {
            val fresh = TrackSession(item, Instant.now().epochSecond)
            session = fresh
            if (sendPlayingNow) sendPlayingNow(fresh)
        } else if (sendPlayingNow) {
            sendPlayingNow(current)
        }
    }

    private fun checkThreshold(track: TrackSession, positionMs: Long) {
        if (track.scrobbled) return

        val durationMs = track.item.duration.coerceAtLeast(0L)
        val thresholdMs = if (durationMs > 0) {
            // ListenBrainz 规则：播放到曲长一半或 4 分钟，取较早者。
            minOf(durationMs * thresholdPercent / 100.0, 240_000.0)
        } else {
            240_000.0
        }

        if (positionMs >= thresholdMs) {
            submitScrobble(track, trackEnded = false)
        }
    }

    private fun submitScrobble(track: TrackSession, trackEnded: Boolean) {
        if (!enabled || track.scrobbled) return

        if (token.isBlank()) {
            if (trackEnded) {
                toast("未填写 Token，本次播放记录未提交", WorkshopApi.Ui.ToastType.Warning)
            }
            return
        }

        if (invalidMetadata(track.item)) return

        val payload = listenPayload(track, listenedAt = track.startedAt)
        val ok = client.submit(token, "single", payload)
        track.scrobbled = ok

        if (!ok) {
            toast("ListenBrainz 听歌记录提交失败，请检查网络或 Token", WorkshopApi.Ui.ToastType.Error)
        }
    }

    private fun sendPlayingNow(track: TrackSession) {
        if (!enabled || !sendPlayingNow) return
        if (token.isBlank() || invalidMetadata(track.item)) return

        val payload = listenPayload(track, listenedAt = null)
        client.submit(token, "playing_now", payload)
    }

    private fun invalidMetadata(item: MediaItem): Boolean {
        return item.title.isBlank() || item.artist.isBlank()
    }

    private fun sameTrack(a: MediaItem, b: MediaItem): Boolean {
        if (a.id.isNotBlank() && b.id.isNotBlank()) {
            return a.id == b.id
        }
        return a.title == b.title &&
            a.artist == b.artist &&
            a.album == b.album &&
            a.path == b.path
    }

    private fun listenPayload(track: TrackSession, listenedAt: Long?): String {
        val item = track.item
        val durationSeconds = (item.duration / 1000L).coerceAtLeast(0L)
        val listenedAtField = if (listenedAt != null) "\"listened_at\": $listenedAt," else ""

        val metadata = """
            "track_metadata": {
              "artist_name": ${json(item.artist)},
              "track_name": ${json(item.title)},
              "release_name": ${json(item.album)},
              "additional_info": {
                "duration": $durationSeconds,
                "music_service_name": "Salt Player",
                "submission_client": "spw-listenbrainz",
                "submission_client_version": "1.0.0"
              }
            }
        """.trimIndent()

        return "{$listenedAtField$metadata}"
    }

    private fun json(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
            .replace("\t", "\\t")
        return "\"$escaped\""
    }

    private fun toast(text: String, type: WorkshopApi.Ui.ToastType) {
        WorkshopApi.ui.toast(text, type)
    }

    private data class TrackSession(
        val item: MediaItem,
        val startedAt: Long,
        var scrobbled: Boolean = false
    )
}
