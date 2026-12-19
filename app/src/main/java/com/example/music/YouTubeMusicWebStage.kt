package com.example.music

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Custom WebView subclass that keeps YouTube audio alive when the phone screen turns OFF
 * or while navigating to other screens inside Bhindla (prevents Chromium from pausing media).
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

internal const val YTM_HOME_URL = "https://m.youtube.com/"
internal const val YTM_LIBRARY_URL = "https://m.youtube.com/feed/library"
internal const val YTM_PLAYLISTS_URL = "https://m.youtube.com/feed/playlists"
internal const val YTM_LIKED_URL = "https://m.youtube.com/playlist?list=LL"
internal const val YTM_WATCH_LATER_URL = "https://m.youtube.com/playlist?list=WL"
internal const val YTM_HISTORY_URL = "https://m.youtube.com/feed/history"
private const val YTM_TAG = "YouTubeAudioHost"
private const val YTM_MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private val SAFE_YOUTUBE_SHARE_HOSTS = setOf(
    "youtube.com",
    "m.youtube.com",
    "www.youtube.com",
    "music.youtube.com",
    "youtu.be"
)
private val SPECIAL_PLAYLIST_IDS = setOf("LL", "WL")
private val URL_CANDIDATE_REGEX = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)

internal fun isAllowedYouTubeMusicHost(host: String?): Boolean {
    val h = host?.lowercase()?.trim().orEmpty()
    if (h.isBlank()) return false
    return h == "m.youtube.com" ||
        h == "www.youtube.com" ||
        h == "youtube.com" ||
        h == "music.youtube.com" ||
        h == "youtu.be" ||
        h == "accounts.google.com" ||
        h == "accounts.youtube.com" ||
        h == "consent.youtube.com" ||
        h == "consent.google.com" ||
        h == "myaccount.google.com" ||
        h.endsWith(".youtube.com") ||
        h.endsWith(".youtube-nocookie.com") ||
        h.endsWith(".googlevideo.com") ||
        h.endsWith(".google.com") ||
        h.endsWith(".googleapis.com") ||
        h.endsWith(".gstatic.com") ||
        h.endsWith(".ytimg.com") ||
        h.endsWith(".ggpht.com") ||
        h.endsWith(".googleusercontent.com")
}

private fun urlEncodeUtf8(value: String): String =
    java.net.URLEncoder.encode(value.trim(), "UTF-8").replace("+", "%20")

internal fun isValidYouTubePlaylistId(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    if (clean.isBlank()) return false
    if (clean in SPECIAL_PLAYLIST_IDS) return true
    return MusicSyncEngine.extractYouTubePlaylistId(clean) != null
}

internal fun buildYouTubeWatchUrl(videoId: String): String =
    "https://m.youtube.com/watch?v=${urlEncodeUtf8(videoId)}"

internal fun buildYouTubeSearchUrl(query: String): String =
    "https://m.youtube.com/results?search_query=${urlEncodeUtf8(query)}"

internal fun buildYouTubePlaylistUrl(playlistId: String): String {
    val clean = playlistId.trim()
    val safeId = when {
        clean in SPECIAL_PLAYLIST_IDS -> clean
        else -> MusicSyncEngine.extractYouTubePlaylistId(clean) ?: return YTM_PLAYLISTS_URL
    }
    return "https://m.youtube.com/playlist?list=${urlEncodeUtf8(safeId)}"
}

/**
 * Builds the official Google sign-in URL for YouTube so the user connects the exact same Gmail
 * inside the persistent WebView without the app ever touching passwords or tokens.
 */
internal fun buildYouTubeSignInUrl(emailHint: String = ""): String {
    val continueEncoded = urlEncodeUtf8(YTM_LIBRARY_URL)
    val base = "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=$continueEncoded"
    val cleanEmail = emailHint.trim()
    val looksLikeEmail = cleanEmail.length in 5..120 &&
        cleanEmail.contains('@') &&
        !cleanEmail.contains(' ') &&
        !cleanEmail.contains('\n') &&
        !cleanEmail.contains('<') &&
        !cleanEmail.contains('>')
    return if (looksLikeEmail) "$base&Email=${urlEncodeUtf8(cleanEmail)}" else base
}

/**
 * Extracts a safe, validated `m.youtube.com` watch or playlist URL from Android `ACTION_SEND`
 * text shared from the official YouTube app (e.g. "Title\nhttps://youtu.be/abc12345678").
 * Rejects non-YouTube hosts and dangerous schemes.
 */
internal fun extractSharedYouTubeUrl(rawText: String?): String? {
    val text = rawText?.trim().orEmpty()
    if (text.isBlank() || text.length > 2000) return null
    val candidates = URL_CANDIDATE_REGEX.findAll(text).map { it.value.trimEnd('.', ',', ';', ')') }.toList()
    for (candidate in candidates) {
        val parsed = runCatching { java.net.URI(candidate) }.getOrNull() ?: continue
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") continue
        val host = parsed.host?.lowercase().orEmpty()
        if (host !in SAFE_YOUTUBE_SHARE_HOSTS) continue

        val vid = MusicSyncEngine.extractYouTubeVideoId(candidate)
        if (vid != null) return buildYouTubeWatchUrl(vid)

        val pid = MusicSyncEngine.extractYouTubePlaylistId(candidate)
        if (pid != null) return buildYouTubePlaylistUrl(pid)

        val rawList = Regex("[?&]list=([A-Za-z0-9_-]{2,80})").find(candidate)?.groupValues?.getOrNull(1)
        if (rawList != null && isValidYouTubePlaylistId(rawList)) {
            return buildYouTubePlaylistUrl(rawList)
        }
    }
    return null
}

private fun escapeJsonString(value: String): String = buildString(value.length + 8) {
    for (ch in value) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch.code < 0x20) append(' ') else append(ch)
        }
    }
}

private fun sanitizeHttpsImageUrl(raw: String?): String {
    val clean = raw?.trim().orEmpty()
    if (!clean.startsWith("https://")) return ""
    val host = runCatching { java.net.URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
    return if (isAllowedYouTubeMusicHost(host)) clean else ""
}

internal fun encodeSyncedPlaylistsJson(playlists: List<SyncedYouTubePlaylist>): String =
    playlists.take(60).joinToString(prefix = "[", postfix = "]", separator = ",") { pl ->
        "{\"id\":\"${escapeJsonString(pl.id)}\"," +
            "\"title\":\"${escapeJsonString(pl.title)}\"," +
            "\"thumbnailUrl\":\"${escapeJsonString(pl.thumbnailUrl)}\"," +
            "\"subtitle\":\"${escapeJsonString(pl.subtitle)}\"}"
    }

private fun extractJsonStringField(obj: String, field: String): String {
    val marker = "\"$field\""
    val keyIdx = obj.indexOf(marker)
    if (keyIdx < 0) return ""
    val colonIdx = obj.indexOf(':', keyIdx + marker.length)
    if (colonIdx < 0) return ""
    var i = colonIdx + 1
    while (i < obj.length && obj[i].isWhitespace()) i++
    if (i >= obj.length || obj[i] != '"') return ""
    i++
    val out = StringBuilder()
    while (i < obj.length) {
        val ch = obj[i]
        if (ch == '\\' && i + 1 < obj.length) {
            when (val next = obj[i + 1]) {
                '"', '\\', '/' -> out.append(next)
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> if (i + 5 < obj.length) {
                    val hex = obj.substring(i + 2, i + 6)
                    hex.toIntOrNull(16)?.let { out.append(it.toChar()) }
                    i += 4
                }
                else -> out.append(next)
            }
            i += 2
        } else if (ch == '"') {
            break
        } else {
            out.append(ch)
            i++
        }
    }
    return out.toString()
}

/**
 * Pure-Kotlin parser for playlists discovered from the signed-in `m.youtube.com` DOM
 * or loaded from SharedPreferences cache. Strictly validates playlist IDs and HTTPS thumbnails.
 */
internal fun parseDiscoveredPlaylistsJson(json: String?): List<SyncedYouTubePlaylist> {
    val raw = json?.trim().orEmpty()
    if (!raw.startsWith("[") || raw.length > 120_000) return emptyList()
    val seen = LinkedHashSet<String>()
    val results = ArrayList<SyncedYouTubePlaylist>()
    var depth = 0
    var inStr = false
    var escaped = false
    var objStart = -1
    for (idx in raw.indices) {
        val ch = raw[idx]
        if (inStr) {
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                inStr = false
            }
            continue
        }
        when (ch) {
            '"' -> inStr = true
            '{' -> {
                if (depth == 0) objStart = idx
                depth++
            }
            '}' -> {
                depth--
                if (depth == 0 && objStart >= 0) {
                    val obj = raw.substring(objStart, idx + 1)
                    objStart = -1
                    val rawId = extractJsonStringField(obj, "id").trim()
                    val title = extractJsonStringField(obj, "title").trim().take(120)
                    val subtitle = extractJsonStringField(obj, "subtitle").trim().take(100)
                    val thumb = sanitizeHttpsImageUrl(
                        extractJsonStringField(obj, "thumbnailUrl").ifBlank {
                            extractJsonStringField(obj, "thumbnail")
                        }
                    )
                    if (isValidYouTubePlaylistId(rawId) && title.isNotBlank() && seen.add(rawId)) {
                        results.add(
                            SyncedYouTubePlaylist(
                                id = rawId,
                                title = title,
                                thumbnailUrl = thumb,
                                subtitle = subtitle
                            )
                        )
                        if (results.size >= 60) break
                    }
                }
            }
        }
    }
    return results
}

private const val YTM_SYNC_BRIDGE_JS = """
(function() {
  if (window.__bhindlaYtmBridgeInstalled) return;
  window.__bhindlaYtmBridgeInstalled = true;

  window.__bhindlaLastUserTouchMs = 0;
  window.__bhindlaRemotePauseRequested = false;
  window.__bhindlaWasActivelyPlaying = false;
  window.__bhindlaAutoResumeCount = 0;

  // Track genuine user taps inside the YouTube UI so explicit pause never fights the user
  try {
    var markTouch = function() { window.__bhindlaLastUserTouchMs = Date.now(); };
    document.addEventListener('pointerdown', markTouch, true);
    document.addEventListener('touchstart', markTouch, true);
    document.addEventListener('click', markTouch, true);
  } catch (e) {}

  // 1) Screen-off & background playback guard so YouTube never auto-pauses when screen locks or switching tabs
  try {
    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
    Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
    ['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze', 'blur'].forEach(function(evt) {
      window.addEventListener(evt, function(e) { e.stopImmediatePropagation(); }, true);
      document.addEventListener(evt, function(e) { e.stopImmediatePropagation(); }, true);
    });
  } catch (e) {}

  function extractVideoId() {
    try {
      var u = new URL(window.location.href);
      var v = u.searchParams.get('v');
      if (v && /^[A-Za-z0-9_-]{11}$/.test(v)) return v;
      var pathMatch = window.location.pathname.match(/\/(?:watch|shorts|live|embed)\/([A-Za-z0-9_-]{11})/);
      if (pathMatch && pathMatch[1]) return pathMatch[1];
      var player = document.querySelector('#movie_player');
      if (player && typeof player.getVideoData === 'function') {
        var data = player.getVideoData();
        if (data && data.video_id && /^[A-Za-z0-9_-]{11}$/.test(data.video_id)) return data.video_id;
      }
      var canonical = document.querySelector('link[rel="canonical"]');
      if (canonical && canonical.href) {
        var cu = new URL(canonical.href);
        var cv = cu.searchParams.get('v');
        if (cv && /^[A-Za-z0-9_-]{11}$/.test(cv)) return cv;
      }
      var barLink = document.querySelector('ytmusic-player-bar a[href*="watch?v="]');
      if (barLink && barLink.href) {
        var bu = new URL(barLink.href);
        var bv = bu.searchParams.get('v');
        if (bv && /^[A-Za-z0-9_-]{11}$/.test(bv)) return bv;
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
        var titleSelectors = [
          'h2.slim-video-information-title .yt-core-attributed-string',
          '.slim-video-information-title',
          'ytm-slim-video-metadata-section-renderer h2',
          '#movie_player .ytp-title-link',
          'ytmusic-player-bar .title',
          '.content-info-wrapper .title'
        ];
        for (var i = 0; i < titleSelectors.length; i++) {
          var tEl = document.querySelector(titleSelectors[i]);
          if (tEl && tEl.textContent && tEl.textContent.trim()) {
            title = tEl.textContent.trim();
            break;
          }
        }
      } catch (e) {}
    }
    if (!artist) {
      try {
        var artistSelectors = [
          '.slim-owner-icon-and-title .yt-core-attributed-string',
          'ytm-slim-owner-renderer .slim-owner-channel-name',
          '.slim-owner-channel-name',
          '.owner-channel-name',
          'ytm-channel-name',
          'ytmusic-player-bar .byline',
          '.content-info-wrapper .byline'
        ];
        for (var j = 0; j < artistSelectors.length; j++) {
          var aEl = document.querySelector(artistSelectors[j]);
          if (aEl && aEl.textContent && aEl.textContent.trim()) {
            artist = aEl.textContent.trim().split('•')[0].trim();
            break;
          }
        }
      } catch (e) {}
    }
    if (!title && document.title) {
      title = document.title
        .replace(/\s*-\s*YouTube Music\s*$/i, '')
        .replace(/\s*-\s*YouTube\s*$/i, '')
        .trim();
    }
    if (!artwork && vid) {
      artwork = 'https://i.ytimg.com/vi/' + vid + '/hqdefault.jpg';
    }
    return { title: title || 'YouTube', artist: artist || 'YouTube', artwork: artwork };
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

  function tryStartPlayback(media) {
    try {
      window.__bhindlaRemotePauseRequested = false;
      if (media) {
        media.muted = false;
        if (media.volume === 0) media.volume = 1.0;
      }
      var player = document.querySelector('#movie_player');
      if (player && typeof player.unMute === 'function') {
        try { player.unMute(); } catch (e) {}
      }
      if (player && typeof player.playVideo === 'function') {
        try { player.playVideo(); } catch (e) {}
      }
      if (media) {
        var p = media.play();
        if (p && typeof p.catch === 'function') { p.catch(function(){}); }
      }
    } catch (e) {}
  }

  function tryPausePlayback(media) {
    try {
      window.__bhindlaRemotePauseRequested = true;
      window.__bhindlaWasActivelyPlaying = false;
      var player = document.querySelector('#movie_player');
      if (player && typeof player.pauseVideo === 'function') {
        try { player.pauseVideo(); } catch (e) {}
      }
      if (media) {
        media.pause();
      }
    } catch (e) {}
  }

  function reportState(eventKind) {
    try {
      if (!window.BhindlaYtm) return;
      if (isAdPlaying()) return;
      var vid = extractVideoId();
      var media = findMediaEl();
      if (!vid || !media) return;
      var playing = !media.paused && !media.ended && media.readyState >= 2;
      if (playing) {
        window.__bhindlaWasActivelyPlaying = true;
        window.__bhindlaAutoResumeCount = 0;
        window.__bhindlaRemotePauseRequested = false;
      }
      var posMs = Math.max(0, Math.floor((media.currentTime || 0) * 1000));
      var durMs = (media.duration && isFinite(media.duration) && media.duration > 0)
        ? Math.floor(media.duration * 1000) : 0;
      var meta = extractMetadata(vid);
      var posSec = Math.floor(posMs / 1000);
      var isMajor = (
        eventKind === 'play' ||
        eventKind === 'pause' ||
        eventKind === 'seeked' ||
        eventKind === 'ended' ||
        vid !== lastVid ||
        playing !== lastPlaying ||
        Math.abs(posSec - lastPosSec) >= 3
      );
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
    media.addEventListener('play', function() {
      window.__bhindlaWasActivelyPlaying = true;
      window.__bhindlaAutoResumeCount = 0;
      window.__bhindlaRemotePauseRequested = false;
      reportState('play');
    });
    media.addEventListener('pause', function() {
      var recentUserTap = (Date.now() - (window.__bhindlaLastUserTouchMs || 0)) < 1300;
      if (!window.__bhindlaRemotePauseRequested && !recentUserTap && !media.ended &&
          window.__bhindlaWasActivelyPlaying && (window.__bhindlaAutoResumeCount || 0) < 2 &&
          !isAdPlaying()) {
        // Screen-off or WebView re-attach caused Chromium to pause <video>; immediately resume audio!
        window.__bhindlaAutoResumeCount = (window.__bhindlaAutoResumeCount || 0) + 1;
        setTimeout(function() {
          if (media && media.paused && !media.ended && !window.__bhindlaRemotePauseRequested) {
            tryStartPlayback(media);
          }
        }, 140);
        return;
      }
      window.__bhindlaWasActivelyPlaying = false;
      reportState('pause');
    });
    media.addEventListener('seeked', function() { reportState('seeked'); });
    media.addEventListener('ended', function() {
      window.__bhindlaWasActivelyPlaying = false;
      reportState('ended');
    });
    media.addEventListener('loadedmetadata', function() { reportState('meta'); });
  }

  window.__bhindlaApplyCommand = function(targetVid, shouldPlay, posMs, seekRequested) {
    try {
      var curVid = extractVideoId();
      if (targetVid && targetVid !== curVid) {
        window.__bhindlaPendingAutoPlay = shouldPlay;
        window.__bhindlaPendingSeekMs = posMs || 0;
        window.location.href = 'https://m.youtube.com/watch?v=' + encodeURIComponent(targetVid);
        return;
      }
      var media = findMediaEl();
      if (!media) {
        window.__bhindlaPendingAutoPlay = shouldPlay;
        window.__bhindlaPendingSeekMs = posMs || 0;
        return;
      }
      if (seekRequested || (posMs >= 0 && Math.abs((media.currentTime || 0) * 1000 - posMs) > 2300)) {
        try { media.currentTime = posMs / 1000.0; } catch (e) {}
      }
      if (shouldPlay) {
        tryStartPlayback(media);
      } else {
        window.__bhindlaPendingAutoPlay = false;
        tryPausePlayback(media);
      }
    } catch (e) {}
  };

  window.__bhindlaSkipTrack = function(dir) {
    try {
      var media = findMediaEl();
      if (dir < 0 && media && (media.currentTime || 0) > 4.0) {
        media.currentTime = 0;
        reportState('seeked');
        return true;
      }
      var player = document.querySelector('#movie_player');
      if (dir >= 0 && player && typeof player.nextVideo === 'function') {
        try {
          var playlist = (typeof player.getPlaylist === 'function') ? player.getPlaylist() : null;
          if (playlist && playlist.length > 1) {
            player.nextVideo();
            return true;
          }
        } catch (e) {}
      }
      if (dir < 0 && player && typeof player.previousVideo === 'function') {
        try {
          var prevPlaylist = (typeof player.getPlaylist === 'function') ? player.getPlaylist() : null;
          if (prevPlaylist && prevPlaylist.length > 1) {
            player.previousVideo();
            return true;
          }
        } catch (e) {}
      }
      var selectors = dir >= 0
        ? [
            '.ytp-next-button',
            'button[aria-label*="Next" i]',
            'a[aria-label*="Next" i]',
            'ytmusic-player-bar .next-button'
          ]
        : [
            '.ytp-prev-button',
            'button[aria-label*="Previous" i]',
            'a[aria-label*="Previous" i]',
            'ytmusic-player-bar .previous-button'
          ];
      for (var i = 0; i < selectors.length; i++) {
        var btn = document.querySelector(selectors[i]);
        if (btn && !btn.disabled && btn.getAttribute('aria-disabled') !== 'true') {
          btn.click();
          return true;
        }
      }
      if (dir >= 0) {
        // Fallback for m.youtube.com Up Next recommendations list
        var curVid = extractVideoId();
        var upNextLinks = document.querySelectorAll(
          'ytm-compact-video-renderer a[href*="watch?v="], ytm-video-with-context-renderer a[href*="watch?v="], a[href*="/watch?v="]'
        );
        for (var k = 0; k < upNextLinks.length; k++) {
          var href = upNextLinks[k].href || '';
          var m = href.match(/[?&]v=([A-Za-z0-9_-]{11})/);
          if (m && m[1] && m[1] !== curVid) {
            window.__bhindlaPendingAutoPlay = true;
            window.location.href = 'https://m.youtube.com/watch?v=' + encodeURIComponent(m[1]);
            return true;
          }
        }
      } else if (window.history.length > 1) {
        window.history.back();
        return true;
      }
    } catch (e) {}
    return false;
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
        tryStartPlayback(media);
        window.__bhindlaPendingAutoPlay = false;
      }
    }
    reportState('tick');
  }, 650);
})();
"""

typealias YouTubeMusicWebEventCallback = (
    videoId: String,
    title: String,
    artist: String,
    artworkUrl: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    isMajorEvent: Boolean,
    ended: Boolean
) -> Unit

/**
 * Process-scoped persistent host for the live connected YouTube WebView (`https://m.youtube.com/`).
 * Keeping one reusable WebView instance means:
 * 1) Music & videos NEVER stop or reload when toggling Video <-> Music Feel or navigating to other screens.
 * 2) Screen-off, Lock-screen, Bluetooth, Mini Player & Friend Sync commands always reach YouTube immediately.
 * 3) Zero Activity leaks (uses MutableContextWrapper swapped back to applicationContext on detach).
 */
object YouTubeMusicWebHost {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var contextWrapper: MutableContextWrapper? = null
    private var webView: BackgroundSafeYouTubeMusicWebView? = null
    private var activeContainer: FrameLayout? = null
    private var lastExecutedCommandId: Long = 0L

    private var pendingCommand: MusicWebPlaybackCommand? = null

    @Volatile
    var onPlaybackEvent: YouTubeMusicWebEventCallback? = null

    private val _loadProgress = MutableStateFlow(0)
    val loadProgress: StateFlow<Int> = _loadProgress.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _pageError = MutableStateFlow<String?>(null)
    val pageError: StateFlow<String?> = _pageError.asStateFlow()

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(context: Context, initialVideoId: String = ""): BackgroundSafeYouTubeMusicWebView {
        val existing = webView
        if (existing != null) {
            existing.keepAudioAliveInBackground = true
            return existing
        }
        val appCtx = context.applicationContext
        val wrapper = MutableContextWrapper(appCtx)
        contextWrapper = wrapper

        val wv = BackgroundSafeYouTubeMusicWebView(wrapper).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#08080A"))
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
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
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
                            onPlaybackEvent?.invoke(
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
                    _loadProgress.value = newProgress
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    val req = request ?: return
                    val protectedMedia = req.resources.filter {
                        it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                    }.toTypedArray()
                    if (protectedMedia.isNotEmpty()) {
                        runCatching { req.grant(protectedMedia) }
                    } else {
                        runCatching { req.deny() }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme != "http" && scheme != "https") {
                        return true
                    }
                    return !isAllowedYouTubeMusicHost(uri.host)
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    _canGoBack.value = view?.canGoBack() == true
                    runCatching { view?.evaluateJavascript(YTM_SYNC_BRIDGE_JS, null) }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    _canGoBack.value = view?.canGoBack() == true
                    _pageError.value = null
                    runCatching { CookieManager.getInstance().flush() }
                    runCatching { view?.evaluateJavascript(YTM_SYNC_BRIDGE_JS, null) }

                    val pending = pendingCommand
                    if (pending != null && !pending.stopOnly && pending.videoId.isNotBlank()) {
                        val loadedVid = MusicSyncEngine.extractYouTubeVideoId(url.orEmpty()).orEmpty()
                        if (loadedVid == pending.videoId) {
                            pendingCommand = null
                            val safeVid = pending.videoId.replace("'", "")
                            runCatching {
                                view?.evaluateJavascript(
                                    "window.__bhindlaPendingAutoPlay=${pending.shouldPlay};window.__bhindlaPendingSeekMs=${pending.positionMs};if(window.__bhindlaApplyCommand){window.__bhindlaApplyCommand('$safeVid',${pending.shouldPlay},${pending.positionMs},${pending.seekRequested});}",
                                    null
                                )
                            }
                        }
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        val desc = error?.description?.toString().orEmpty()
                        Log.w(YTM_TAG, "Main frame load error: $desc")
                        _pageError.value = desc.ifBlank { "Unable to load YouTube. Check internet connection." }
                    }
                }

                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    Log.w(YTM_TAG, "WebView render process gone — recovering cleanly")
                    val container = activeContainer
                    val lastUrl = runCatching { view?.url }.getOrNull().orEmpty()
                    val lastVid = MusicSyncEngine.extractYouTubeVideoId(lastUrl).orEmpty()
                    destroyInternal()
                    if (container != null) {
                        attachTo(container, container.context, initialVideoId = lastVid)
                    }
                    return true
                }
            }

            val startUrl = if (initialVideoId.isNotBlank()) {
                buildYouTubeWatchUrl(initialVideoId)
            } else {
                YTM_HOME_URL
            }
            loadUrl(startUrl)
        }

        webView = wv
        return wv
    }

    fun attachTo(container: FrameLayout, hostContext: Context, initialVideoId: String = "") {
        val wv = getOrCreateWebView(hostContext, initialVideoId)
        runCatching { contextWrapper?.baseContext = hostContext }
        val currentParent = wv.parent as? ViewGroup
        if (currentParent !== container) {
            currentParent?.removeView(wv)
            container.removeAllViews()
            container.addView(
                wv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        activeContainer = container
        _canGoBack.value = wv.canGoBack()
    }

    fun detachFrom(container: FrameLayout) {
        val wv = webView ?: return
        if (wv.parent === container) {
            container.removeView(wv)
        }
        if (activeContainer === container) {
            activeContainer = null
            runCatching {
                val appCtx = wv.context.applicationContext
                contextWrapper?.baseContext = appCtx
            }
        }
    }

    fun goBack(): Boolean {
        val wv = webView ?: return false
        if (wv.canGoBack()) {
            wv.goBack()
            _canGoBack.value = wv.canGoBack()
            return true
        }
        return false
    }

    fun goHome() {
        _pageError.value = null
        webView?.loadUrl(YTM_HOME_URL)
    }

    fun search(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        _pageError.value = null
        webView?.loadUrl(buildYouTubeSearchUrl(clean))
    }

    fun reload() {
        _pageError.value = null
        val wv = webView ?: return
        if (wv.url.isNullOrBlank() || wv.url == "about:blank") {
            wv.loadUrl(YTM_HOME_URL)
        } else {
            wv.reload()
        }
    }

    /**
     * Loads a validated YouTube/Google URL inside the persistent connected WebView.
     */
    fun openUrl(context: Context, url: String) {
        val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if ((scheme != "http" && scheme != "https") || !isAllowedYouTubeMusicHost(parsed.host)) {
            Log.w(YTM_TAG, "Blocked unsafe URL navigation attempt")
            return
        }
        mainHandler.post {
            _pageError.value = null
            val wv = getOrCreateWebView(context)
            wv.keepAudioAliveInBackground = true
            wv.loadUrl(parsed.toString())
        }
    }

    fun applyCommand(context: Context, command: MusicWebPlaybackCommand) {
        mainHandler.post {
            if (command.commandId != 0L && command.commandId == lastExecutedCommandId) return@post
            if (command.commandId != 0L) lastExecutedCommandId = command.commandId

            if (command.stopOnly) {
                pendingCommand = null
                val wv = webView ?: return@post
                wv.keepAudioAliveInBackground = false
                runCatching {
                    wv.evaluateJavascript(
                        "(function(){window.__bhindlaPendingAutoPlay=false;window.__bhindlaRemotePauseRequested=true;window.__bhindlaWasActivelyPlaying=false;var p=document.querySelector('#movie_player');if(p&&p.pauseVideo){try{p.pauseVideo();}catch(e){}}var v=document.querySelector('video')||document.querySelector('audio');if(v){v.pause();}})();",
                        null
                    )
                }
                return@post
            }

            val wv = getOrCreateWebView(context, initialVideoId = command.videoId)
            wv.keepAudioAliveInBackground = true

            if (command.skipDirection != 0) {
                val dir = if (command.skipDirection > 0) 1 else -1
                runCatching {
                    wv.evaluateJavascript(
                        "if(window.__bhindlaSkipTrack){window.__bhindlaSkipTrack($dir);}",
                        null
                    )
                }
                return@post
            }

            val currentUrl = wv.url.orEmpty()
            val currentVid = MusicSyncEngine.extractYouTubeVideoId(currentUrl).orEmpty()
            if (command.videoId.isNotBlank() && command.videoId != currentVid) {
                pendingCommand = command
                _pageError.value = null
                wv.loadUrl(buildYouTubeWatchUrl(command.videoId))
            } else {
                pendingCommand = null
                val safeVid = command.videoId.replace("'", "")
                runCatching {
                    wv.evaluateJavascript(
                        "if(window.__bhindlaApplyCommand){window.__bhindlaApplyCommand('$safeVid',${command.shouldPlay},${command.positionMs},${command.seekRequested});}else{var v=document.querySelector('video')||document.querySelector('audio');if(v){if(${command.seekRequested}){try{v.currentTime=${command.positionMs}/1000.0;}catch(e){}}if(${command.shouldPlay}){v.muted=false;var p=v.play();if(p&&p.catch){p.catch(function(){});}}else{window.__bhindlaRemotePauseRequested=true;v.pause();}}}",
                        null
                    )
                }
            }
        }
    }

    fun destroy() {
        mainHandler.post { destroyInternal() }
    }

    private fun destroyInternal() {
        pendingCommand = null
        activeContainer?.removeAllViews()
        activeContainer = null
        val wv = webView
        webView = null
        if (wv != null) {
            wv.keepAudioAliveInBackground = false
            runCatching { (wv.parent as? ViewGroup)?.removeView(wv) }
            runCatching { wv.removeJavascriptInterface("BhindlaYtm") }
            runCatching { wv.stopLoading() }
            runCatching { wv.destroy() }
        }
        contextWrapper = null
        _canGoBack.value = false
        _loadProgress.value = 0
        _pageError.value = null
    }
}

/**
 * Full-screen live connected YouTube (`m.youtube.com`) stage.
 * Attaches the persistent [YouTubeMusicWebHost] WebView and shows a subtle loading bar + friendly offline retry card.
 */
@Composable
fun YouTubeMusicConnectedStage(
    initialVideoId: String,
    isHindi: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val loadProgress by YouTubeMusicWebHost.loadProgress.collectAsStateWithLifecycle()
    val pageError by YouTubeMusicWebHost.pageError.collectAsStateWithLifecycle()
    val containerRef = remember { arrayOfNulls<FrameLayout>(1) }

    DisposableEffect(Unit) {
        onDispose {
            containerRef[0]?.let { YouTubeMusicWebHost.detachFrom(it) }
            containerRef[0] = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF08080A))
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ytm_connected_webview"),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#08080A"))
                    containerRef[0] = this
                    YouTubeMusicWebHost.attachTo(this, context, initialVideoId)
                }
            },
            update = { frame ->
                containerRef[0] = frame
                YouTubeMusicWebHost.attachTo(frame, context, initialVideoId)
            }
        )

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = Color(0xFFFF0033),
                trackColor = Color(0xFF1A1A1A),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        if (!pageError.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF009090B))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF18181B),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = Color(0xFFFF0033),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (isHindi) "YouTube लोड नहीं हो पाया" else "Could not load YouTube",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isHindi) "कृपया अपना इंटरनेट चेक करें और फिर से कोशिश करें।"
                            else "Please check your internet connection and tap retry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA1A1AA),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { YouTubeMusicWebHost.reload() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF0033),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("ytm_retry_load_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = if (isHindi) "फिर से लोड करें" else "Retry",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Invisible 1dp attached window host placed at the app root whenever YouTube audio is actively playing
 * while the user presses Back or browses other Bhindla screens (Dashboard, Goals, Schedule, etc.).
 * Keeping the WebView attached to a live Activity window guarantees Chromium never suspends audio!
 */
@Composable
fun YouTubeMusicBackgroundAudioHost(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val containerRef = remember { arrayOfNulls<FrameLayout>(1) }

    DisposableEffect(Unit) {
        onDispose {
            containerRef[0]?.let { YouTubeMusicWebHost.detachFrom(it) }
            containerRef[0] = null
        }
    }

    AndroidView(
        modifier = modifier
            .size(1.dp)
            .alpha(0f),
        factory = { ctx ->
            FrameLayout(ctx).apply {
                containerRef[0] = this
                YouTubeMusicWebHost.attachTo(this, context)
            }
        },
        update = { frame ->
            containerRef[0] = frame
            YouTubeMusicWebHost.attachTo(frame, context)
        }
    )
}
