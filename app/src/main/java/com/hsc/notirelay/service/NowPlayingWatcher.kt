package com.hsc.notirelay.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.engine.Sender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 폰에서 재생 중인 노래(유튜브 뮤직, 멜론, 스포티파이 등 미디어 세션)를 읽어
 * 하루정리 오늘 카드에 표시되도록 보낸다. 알림 접근 권한이 있으면 따로 권한이 필요 없다.
 */
class NowPlayingWatcher(private val context: Context, private val scope: CoroutineScope) {

    private val main = Handler(Looper.getMainLooper())
    private val msm = context.getSystemService(MediaSessionManager::class.java)
    private val listenerName = ComponentName(context, NotiListener::class.java)
    private var controllers: List<MediaController> = emptyList()
    private var lastSent = ""
    private var pending: Job? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = report()
        override fun onPlaybackStateChanged(state: PlaybackState?) = report()
        override fun onSessionDestroyed() = report()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        bind(list ?: emptyList())
    }

    fun start() {
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, listenerName, main)
            bind(msm.getActiveSessions(listenerName))
        } catch (e: SecurityException) {
            Log.w(TAG, "미디어 세션을 읽을 권한이 없어요", e)
        }
    }

    fun stop() {
        runCatching { msm.removeOnActiveSessionsChangedListener(sessionsListener) }
        controllers.forEach { runCatching { it.unregisterCallback(callback) } }
        controllers = emptyList()
        pending?.cancel()
    }

    private fun bind(list: List<MediaController>) {
        controllers.forEach { runCatching { it.unregisterCallback(callback) } }
        controllers = list
        controllers.forEach { it.registerCallback(callback, main) }
        report()
    }

    private fun report() {
        val s = Store.settings.value
        if (!s.nowPlaying || s.defaultHaruKey.isBlank()) return

        val playingCtrl = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val c = playingCtrl ?: controllers.firstOrNull()
        val meta = c?.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val playing = playingCtrl != null && title.isNotBlank()
        val app = c?.packageName?.let { NotiListener.appLabel(context, it) } ?: ""

        val sig = if (playing) "$title|$artist|$app" else "stopped"
        if (sig == lastSent) return

        // 곡을 빠르게 넘길 때 여러 번 보내지 않도록 잠깐 기다렸다가 보냄
        pending?.cancel()
        pending = scope.launch {
            delay(if (playing) 1_500 else 5_000)
            val r = Sender.nowPlaying(s.defaultHaruKey, title, artist, app, playing)
            if (r.ok) lastSent = sig else Log.w(TAG, "재생 정보 전송 실패: ${r.message}")
        }
    }

    /** 설정을 켰을 때 바로 한 번 보내도록 */
    fun refresh() {
        lastSent = ""
        report()
    }

    companion object {
        private const val TAG = "NowPlaying"
    }
}
