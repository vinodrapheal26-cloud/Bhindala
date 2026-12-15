package com.example.music

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Custom WebView subclass that keeps YouTube Music audio alive when the phone screen turns OFF
 * or when the user switches tabs inside Music Together (override prevents Chromium from pausing media).
 */
class BackgroundSafeYouTubeMusicWebView(context: Context) : WebView(context) {
    @Volatile
    var keepAudioAliveInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepAudioAliveInBackground) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (keepAudioAliveInBackground && visibility != View.VISIBLE) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }
}

private const val YTM_HOME_URL = "https://music.youtube.com/"
private const val YTM_MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

internal fun isAllowedYouTubeMusicHost(host: String?): Boolean {
    val h = host?.lowercase()?.trim().orEmpty()
    if (h.isBlank()) return false
    return h == "music.youtube.com" ||
        h == "youtube.com" ||
        h == "m.youtube.com" ||
        h == "www.youtube.com" ||
        h == "youtu.be" ||
        h == "accounts.google.com" ||
        h == "accounts.youtube.com" ||
        h.endsWith(".youtube.com") ||
        h.endsWith(".google.com") ||
        h.endsWith(".googleapis.com") ||
        h.endsWith(".gstatic.com") ||
        h.endsWith(".ytimg.com") ||
        h.endsWith(".ggpht.com")
}

private const val YTM_SYNC_BRIDGE_JS = """
(function() {
  if (window.__bhindlaYtmBridgeInstalled) return;
  window.__bhindlaYtmBridgeInstalled = true;

  // 1) Screen-off & background-tab playback guard so YouTube Music never auto-pauses
  try {
    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
    Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
    window.addEventListener('visibilitychange', function(e) { e.stopImmediatePropagation(); }, true);
    document.addEventListener('visibilitychange', function(e) { e.stopImmediatePropagation(); }, true);
    window.addEventListener('webkitvisibilitychange', function(e) { e.stopImmediatePropagation(); }, true);
    document.addEventListener('webkitvisibilitychange', function(e) { e.stopImmediatePropagation(); }, true);
    window.addEventListener('pagehide', function(e) { e.stopImmediatePropagation(); }, true);
  } catch (e) {}

  function extractVideoId() {
    try {
      var u = new URL(window.location.href);
      var v = u.searchParams.get('v');
      if (v && v.length === 11) return v;
      var m = window.location.pathname.match(/\/watch\/([A-Za-z0-9_-]{11})/);
      if (m && m[1]) return m[1];
      var player = document.querySelector('#movie_player');
      if (player && typeof player.getVideoData === 'function') {
        var data = player.getVideoData();
        if (data && data.video_id && data.video_id.length === 11) return data.video_id;
      }
    } catch (e) {}
    return '';
  }

  function isAdPlaying() {
    try {
      var p = document.querySelector('#movie_player') || document.querySelector('.html5-video-player');
      if (p && (p.classList.contains('ad-showing') || p.classList.contains('ad-interrupting'))) {
        return true;
      }
    } catch (e) {}
    return false;
  }

  function extractMetadata(vid) {
    var title = '';
    var artist = '';
    var artwork = '';
    try {
      if (navigator.mediaSession && navigator.mediaSession.metadata) {
        var md = navigator.mediaSession.metadata;
        if (md.title) title = String(md.title).trim();
        if (md.artist) artist = String(md.artist).trim();
        if (md.artwork && md.artwork.length > 0) {
          artwork = String(md.artwork[md.artwork.length - 1].src || '').trim();
        }
      }
    } catch (e) {}

    if (!title) {
      try {
        var tEl = document.querySelector('ytmusic-player-bar .title') ||
                  document.querySelector('.content-info-wrapper .title') ||
                  document.querySelector('.song-title');
        if (tEl && tEl.textContent) title = tEl.textContent.trim();
      } catch (e) {}
    }
    if (!artist) {
      try {
        var aEl = document.querySelector('ytmusic-player-bar .byline') ||
                  document.querySelector('.content-info-wrapper .byline') ||
                  document.querySelector('.subtitle');
        if (aEl && aEl.textContent) {
          artist = aEl.textContent.trim().split('•')[0].trim();
        }
      } catch (e) {}
    }
    if (!title && document.title) {
      title = document.title.replace(/\s*-\s*YouTube Music\s*$/i, '').replace(/\s*-\s*YouTube\s*$/i, '').trim();
    }
    if (!artwork && vid) {
      artwork = 'https://i.ytimg.com/vi/' + vid + '/hqdefault.jpg';
    }
    return { title: title || 'YouTube Music', artist: artist || 'YouTube Music', artwork: artwork };
  }

  var lastReportKey = '';
  var lastVid = '';
  var lastPlaying = false;
  var lastPosSec = -1;

  function findMediaEl() {
    var videos = document.querySelectorAll('video');
    for (var i = 0; i < videos.length; i++) {
      if (videos[i].src || videos[i].currentSrc || videos[i].readyState > 0) return videos[i];
    }
    var audios = document.querySelectorAll('audio');
    for (var j = 0; j < audios.length; j++) {
      if (audios[j].src || audios[j].currentSrc || audios[j].readyState > 0) return audios[j];
    }
    return videos[0] || audios[0] || null;
  }

  function reportState(eventKind) {
    try {
      if (!window.BhindlaYtm) return;
      if (isAdPlaying()) return;
      var vid = extractVideoId();
      var media = findMediaEl();
      if (!vid || !media) return;
      var playing = !media.paused && !media.ended && media.readyState >= 2;
      var posMs = Math.max(0, Math.floor((media.currentTime || 0) * 1000));
      var durMs = (media.duration && isFinite(media.duration) && media.duration > 0)
        ? Math.floor(media.duration * 1000) : 0;
      var meta = extractMetadata(vid);
      var posSec = Math.floor(posMs / 1000);
      var isMajor = (eventKind === 'play' || eventKind === 'pause' || eventKind === 'seeked' || eventKind === 'ended' || vid !== lastVid || playing !== lastPlaying || Math.abs(posSec - lastPosSec) >= 3);
      var key = vid + '|' + playing + '|' + posSec + '|' + meta.title + '|' + eventKind;
      if (key === lastReportKey && !isMajor) return;
      lastReportKey = key;
      lastVid = vid;
      lastPlaying = playing;
      lastPosSec = posSec;
      window.BhindlaYtm.onState(
        vid,
        meta.title,
        meta.artist,
        meta.artwork,
        playing,
        posMs,
        durMs,
        isMajor,
        eventKind === 'ended'
      );
    } catch (e) {}
  }

  function bindMediaEvents() {
    var media = findMediaEl();
    if (!media || media.__bhindlaBound) return;
    media.__bhindlaBound = true;
    media.addEventListener('play', function() { reportState('play'); });
    media.addEventListener('pause', function() { reportState('pause'); });
    media.addEventListener('seeked', function() { reportState('seeked'); });
    media.addEventListener('ended', function() { reportState('ended'); });
    media.addEventListener('loadedmetadata', function() { reportState('meta'); });
  }

  window.__bhindlaApplyCommand = function(targetVid, shouldPlay, posMs, seekRequested) {
    try {
      var curVid = extractVideoId();
      if (targetVid && targetVid !== curVid) {
        window.__bhindlaPendingAutoPlay = shouldPlay;
        window.__bhindlaPendingSeekMs = posMs || 0;
        window.location.href = 'https://music.youtube.com/watch?v=' + encodeURIComponent(targetVid);
        return;
      }
      var media = findMediaEl();
      if (!media) return;
      if (seekRequested || (posMs >= 0 && Math.abs((media.currentTime || 0) * 1000 - posMs) > 2300)) {
        try { media.currentTime = posMs / 1000.0; } catch (e) {}
      }
      if (shouldPlay) {
        var p = media.play();
        if (p && typeof p.catch === 'function') { p.catch(function(){}); }
      } else {
        media.pause();
      }
    } catch (e) {}
  };

  setInterval(function() {
    bindMediaEvents();
    var media = findMediaEl();
    if (media && window.__bhindlaPendingAutoPlay && !isAdPlaying()) {
      if (window.__bhindlaPendingSeekMs > 1500 && media.readyState >= 1) {
        try { media.currentTime = window.__bhindlaPendingSeekMs / 1000.0; } catch (e) {}
        window.__bhindlaPendingSeekMs = 0;
      }
      if (media.paused && media.readyState >= 2) {
        var pr = media.play();
        if (pr && typeof pr.catch === 'function') { pr.catch(function(){}); }
        window.__bhindlaPendingAutoPlay = false;
      }
    }
    reportState('tick');
  }, 650);
})();
"""

/**
 * Live connected YouTube Music (`music.youtube.com`) player embedded inside Music Together:
 * - Accesses 100% of YouTube Music songs, albums, mixes, and charts directly
 * - Real-time bidirectional sync with friend's phone via `MusicTogetherCoordinator`
 * - Screen-off & background-tab playback safe (`BackgroundSafeYouTubeMusicWebView` + foreground service)
 * - Quick-action bar to Like, Save to Playlist, or Queue the currently playing YouTube Music track
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicConnectedStage(
    command: MusicWebPlaybackCommand,
    currentTrack: MusicTrack?,
    isCurrentLiked: Boolean,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    isVisible: Boolean,
    onPlaybackEvent: (
        videoId: String,
        title: String,
        artist: String,
        artworkUrl: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        isMajorEvent: Boolean,
        ended: Boolean
    ) -> Unit,
    onToggleLikeCurrent: () -> Unit,
    onAddCurrentToPlaylist: () -> Unit,
    onAddCurrentToQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<BackgroundSafeYouTubeMusicWebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var lastExecutedCommandId by remember { mutableStateOf(0L) }

    val latestEventCb by rememberUpdatedState(onPlaybackEvent)

    // Execute remote / coordinator commands cleanly (load song, play, pause, seek)
    LaunchedEffect(command.commandId, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (command.commandId == 0L || command.commandId == lastExecutedCommandId) return@LaunchedEffect
        lastExecutedCommandId = command.commandId

        if (command.stopOnly) {
            wv.evaluateJavascript(
                "(function(){var v=document.querySelector('video')||document.querySelector('audio');if(v){v.pause();}})();",
                null
            )
            return@LaunchedEffect
        }

        val currentUrl = wv.url.orEmpty()
        val currentVid = MusicSyncEngine.extractYouTubeVideoId(currentUrl).orEmpty()
        if (command.videoId.isNotBlank() && command.videoId != currentVid) {
            val targetUrl = "https://music.youtube.com/watch?v=${Uri.encode(command.videoId)}"
            wv.loadUrl(targetUrl)
            // After page begins loading, inject pending autoplay/seek hints
            mainHandler.postDelayed({
                runCatching {
                    val safeVid = command.videoId.replace("'", "")
                    wv.evaluateJavascript(
                        "window.__bhindlaPendingAutoPlay=${command.shouldPlay};window.__bhindlaPendingSeekMs=${command.positionMs};if(window.__bhindlaApplyCommand){window.__bhindlaApplyCommand('$safeVid',${command.shouldPlay},${command.positionMs},${command.seekRequested});}",
                        null
                    )
                }
            }, 900L)
        } else {
            val safeVid = command.videoId.replace("'", "")
            wv.evaluateJavascript(
                "if(window.__bhindlaApplyCommand){window.__bhindlaApplyCommand('$safeVid',${command.shouldPlay},${command.positionMs},${command.seekRequested});}else{var v=document.querySelector('video')||document.querySelector('audio');if(v){if(${command.seekRequested}){try{v.currentTime=${command.positionMs}/1000.0;}catch(e){}}if(${command.shouldPlay}){var p=v.play();if(p&&p.catch){p.catch(function(){});}}else{v.pause();}}}",
                null
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF030303))
    ) {
        // Quick YouTube Music Connected Control Bar (only interactive when visible)
        if (isVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141414))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier.size(48.dp).testTag("ytm_web_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isHindi) "पीछे जाएं" else "Back in YouTube Music",
                        tint = if (canGoBack) Color.White else Color.White.copy(alpha = 0.3f)
                    )
                }

                IconButton(
                    onClick = { webViewRef?.loadUrl(YTM_HOME_URL) },
                    modifier = Modifier.size(48.dp).testTag("ytm_web_home_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = if (isHindi) "YouTube Music होम" else "YouTube Music Home",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF222222),
                    border = BorderStroke(1.dp, Color(0xFFFF0033).copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF0033))
                        )
                        Text(
                            text = if (isLinked) {
                                if (isHindi) "YT Music • $friendName से सिंक" else "YT Music • Synced with $friendName"
                            } else {
                                "YouTube Music Connected"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (currentTrack != null) {
                    IconButton(
                        onClick = onToggleLikeCurrent,
                        modifier = Modifier.size(48.dp).testTag("ytm_quick_like_btn")
                    ) {
                        Icon(
                            imageVector = if (isCurrentLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isHindi) "गाना लाइक करें" else "Like current song",
                            tint = if (isCurrentLiked) Color(0xFF1DB954) else Color.White
                        )
                    }
                    IconButton(
                        onClick = onAddCurrentToPlaylist,
                        modifier = Modifier.size(48.dp).testTag("ytm_quick_playlist_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = if (isHindi) "प्लेलिस्ट में जोड़ें" else "Save to playlist",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onAddCurrentToQueue,
                        modifier = Modifier.size(48.dp).testTag("ytm_quick_queue_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = if (isHindi) "कतार में जोड़ें" else "Add to shared queue",
                            tint = Color.White
                        )
                    }
                } else {
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.size(48.dp).testTag("ytm_web_reload_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isHindi) "रीलोड करें" else "Reload YouTube Music",
                            tint = Color.White
                        )
                    }
                }
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = Color(0xFFFF0033),
                    trackColor = Color(0xFF1E1E1E),
                    modifier = Modifier.fillMaxWidth().height(2.dp)
                )
            }
        }

        // Persistent Background-Safe YouTube Music WebView
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("ytm_connected_webview"),
            factory = { ctx ->
                BackgroundSafeYouTubeMusicWebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#030303"))
                    keepAudioAliveInBackground = true

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        setSupportZoom(false)
                        userAgentString = YTM_MOBILE_CHROME_UA
                    }

                    runCatching {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                    }

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onState(
                                videoId: String,
                                title: String,
                                artist: String,
                                artworkUrl: String,
                                isPlaying: Boolean,
                                positionMs: Long,
                                durationMs: Long,
                                isMajorEvent: Boolean,
                                ended: Boolean
                            ) {
                                mainHandler.post {
                                    latestEventCb(
                                        videoId,
                                        title,
                                        artist,
                                        artworkUrl,
                                        isPlaying,
                                        positionMs,
                                        durationMs,
                                        isMajorEvent,
                                        ended
                                    )
                                }
                            }
                        },
                        "BhindlaYtm"
                    )

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase().orEmpty()
                            if (scheme != "http" && scheme != "https") {
                                // Block intent:// or external app jumps so music stays synced inside Bhindla
                                return true
                            }
                            return !isAllowedYouTubeMusicHost(uri.host)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            canGoBack = view?.canGoBack() == true
                            view?.evaluateJavascript(YTM_SYNC_BRIDGE_JS, null)
                        }

                        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                            runCatching { view?.loadUrl(YTM_HOME_URL) }
                            return true
                        }
                    }

                    val initialUrl = if (command.videoId.isNotBlank()) {
                        "https://music.youtube.com/watch?v=${Uri.encode(command.videoId)}"
                    } else {
                        YTM_HOME_URL
                    }
                    loadUrl(initialUrl)
                    webViewRef = this
                }
            },
            onRelease = { wv ->
                wv.keepAudioAliveInBackground = false
                runCatching { wv.removeJavascriptInterface("BhindlaYtm") }
                runCatching { wv.stopLoading() }
                runCatching { wv.destroy() }
                if (webViewRef === wv) {
                    webViewRef = null
                }
            }
        )
    }
}
