package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.music.MusicCategory
import com.example.music.MusicSourceType
import com.example.music.MusicSyncEngine
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack
import java.util.Locale

/**
 * Full-featured, ad-free, low-data, screen-off Music Together Studio inside Divyadristhi.
 * Pure hoisted state so it can be tested deterministically in Robolectric Compose UI tests.
 */
@Composable
fun MusicTogetherStudioContent(
    music: MusicTogetherUiState,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onEnsureCatalogLoaded: () -> Unit,
    onSelectCategory: (MusicCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onPlayTrackNow: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onPlayDirectLink: (url: String, title: String) -> Unit,
    onJoinFriendActiveMusic: () -> Unit,
    onStopSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = All Music, 1 = Shared Queue
    var directUrlText by remember { mutableStateOf("") }
    var directTitleText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onEnsureCatalogLoaded()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C0F1F), Color(0xFF1A1238), Color(0xFF090B14))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Studio Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.size(48.dp).testTag("divya_music_back_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) "🎵 साथ में संगीत" else "🎵 Music Together",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = if (isLinked) {
                        if (isHindi) "🟢 $friendName के साथ लाइव सिंक • दोनों कंट्रोल कर सकते हैं"
                        else "🟢 Live synced with $friendName • Both can control"
                    } else {
                        if (isHindi) "🎧 सोलो मोड • साथ सुनने के लिए दोस्त का फ़ोन जोड़ें"
                        else "🎧 Solo mode • Link friend in Settings to sync"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLinked) Color(0xFF6EE7B7) else Color(0xFF93C5FD),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onToggleDataSaver,
                shape = RoundedCornerShape(50),
                color = if (music.dataSaverEnabled) Color(0xFF065F46) else Color(0xFF312E81),
                border = BorderStroke(
                    1.dp,
                    if (music.dataSaverEnabled) Color(0xFF34D399) else Color(0xFF818CF8)
                ),
                modifier = Modifier.testTag("music_data_saver_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Data saver mode",
                        tint = if (music.dataSaverEnabled) Color(0xFF6EE7B7) else Color(0xFFC7D2FE),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (music.dataSaverEnabled) {
                            if (isHindi) "कम डेटा" else "Low Data"
                        } else {
                            "HD"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }

        // 2. Scrollable Studio Content
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("music_studio_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Friend Currently Playing Join Banner (when friend started a track and we haven't started local service yet)
            if (music.isFriendCurrentlyPlaying && !music.isPlaying && !music.isBuffering && music.currentTrack != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF064E3B)),
                        border = BorderStroke(1.2.dp, Color(0xFF34D399)),
                        modifier = Modifier.fillMaxWidth().testTag("music_join_friend_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = Color(0xFF6EE7B7),
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "${music.lastActionByName.ifBlank { friendName }} गाना बजा रहे हैं"
                                    else "${music.lastActionByName.ifBlank { friendName }} is playing now",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = music.currentTrack.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA7F3D0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = onJoinFriendActiveMusic,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF34D399),
                                    contentColor = Color(0xFF022C22)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("music_join_friend_btn")
                            ) {
                                Text(
                                    text = if (isHindi) "साथ सुनें" else "Sync Now",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            // Link-phone prompt when solo
            if (!isLinked) {
                item {
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF172554).copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("music_link_friend_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isHindi) "दोस्त के साथ एक ही समय में सुनने के लिए Settings में फ़ोन लिंक करें"
                                else "Link your friend's phone in Settings to listen in real-time sync",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBAE6FD),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Now Playing Hero Player Card
            item {
                NowPlayingHeroCard(
                    music = music,
                    isHindi = isHindi,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeekTo = onSeekTo,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onCycleRepeat = onCycleRepeat,
                    onStopSession = onStopSession
                )
            }

            // 4. Screen-Off, Low-Data, Ad-Free Assurance Strip
            item {
                val mbStr = String.format(Locale.US, "%.2f", music.estimatedMbPerMin)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "🌙 स्क्रीन ऑफ में भी चलेगा • 🚫 0 Ads"
                            else "🌙 Screen-Off Ready • 🚫 Zero Ads",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE2E8F0)
                        )
                        Text(
                            text = "~$mbStr MB/min",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6EE7B7)
                        )
                    }
                }
            }

            // 5. Segmented Switch: All Music vs Shared Queue
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { activeTab = 0 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (activeTab == 0) Color(0xFF7C3AED) else Color.Transparent,
                        modifier = Modifier.weight(1f).height(44.dp).testTag("music_tab_browse")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isHindi) "🔍 सभी गाने खोजें" else "🔍 All Music & Search",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        onClick = { activeTab = 1 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (activeTab == 1) Color(0xFF7C3AED) else Color.Transparent,
                        modifier = Modifier.weight(1f).height(44.dp).testTag("music_tab_queue")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isHindi) "🎶 साझा कतार (${music.queue.size})" else "🎶 Shared Queue (${music.queue.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (activeTab == 0) {
                // Search Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = music.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = if (isHindi) "कोई भी गाना, गायक, बॉलीवुड, लो-फ़ाई खोजें..."
                                    else "Search any song, artist, Bollywood, Lo-Fi...",
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFA78BFA),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                                cursorColor = Color(0xFFA78BFA)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("music_search_input")
                        )
                        Surface(
                            onClick = onSearchSubmit,
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF7C3AED),
                            modifier = Modifier.size(54.dp).testTag("music_search_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Search, contentDescription = "Search music", tint = Color.White)
                            }
                        }
                    }
                }

                // Category Chips Row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MusicCategory.entries.forEach { cat ->
                            val selected = music.selectedCategory == cat
                            Surface(
                                onClick = { onSelectCategory(cat) },
                                shape = RoundedCornerShape(50),
                                color = if (selected) Color(0xFFEC4899) else Color.White.copy(alpha = 0.09f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) Color(0xFFF9A8D4) else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("music_cat_${cat.id.lowercase()}")
                            ) {
                                Text(
                                    text = "${cat.emoji} ${if (isHindi) cat.labelHi else cat.labelEn}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (music.selectedCategory == MusicCategory.DIRECT_LINK) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.07f)),
                            border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth().testTag("music_direct_link_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (isHindi) "🔗 कोई भी डायरेक्ट ऑडियो लिंक चलाएं"
                                    else "🔗 Play Any Direct Audio Link Together",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isHindi) "MP3, M4A, OGG, Radio Stream (.m3u8) या Audius लिंक पेस्ट करें — दोनों फ़ोन पर बिना विज्ञापन चलेगा।"
                                    else "Paste any .mp3, .m4a, .ogg, .m3u8 radio stream, or audius.co link to play ad-free on both phones.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                                OutlinedTextField(
                                    value = directUrlText,
                                    onValueChange = { directUrlText = it },
                                    label = { Text(if (isHindi) "ऑडियो URL (https://...)" else "Audio Stream URL (https://...)", color = Color(0xFF94A3B8)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFFA78BFA),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("music_direct_url_input")
                                )
                                OutlinedTextField(
                                    value = directTitleText,
                                    onValueChange = { directTitleText = it },
                                    label = { Text(if (isHindi) "गाने का नाम (वैकल्पिक)" else "Song Title (optional)", color = Color(0xFF94A3B8)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFFA78BFA),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("music_direct_title_input")
                                )
                                Button(
                                    onClick = { onPlayDirectLink(directUrlText, directTitleText) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("music_direct_play_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isHindi) "दोनों के लिए प्ले करें" else "Play Together Now",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (music.isSearching) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = Color(0xFFEC4899))
                                    Text(
                                        text = if (isHindi) "विज्ञापन-मुक्त गाने खोजे जा रहे हैं..." else "Finding ad-free audio streams...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    } else if (!music.searchError.isNullOrBlank() && music.searchResults.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.06f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = music.searchError,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFFCA5A5),
                                        textAlign = TextAlign.Center
                                    )
                                    OutlinedButton(
                                        onClick = { onSelectCategory(music.selectedCategory) },
                                        border = BorderStroke(1.dp, Color(0xFFA78BFA))
                                    ) {
                                        Text(if (isHindi) "फिर से कोशिश करें" else "Retry", color = Color.White)
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(music.searchResults, key = { idx, tr -> "${tr.id}_$idx" }) { idx, track ->
                            val isCurrent = music.currentTrack?.id == track.id
                            MusicCatalogRowCard(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && music.isPlaying,
                                isHindi = isHindi,
                                onPlayNow = { onPlayTrackNow(track) },
                                onAddQueue = { onAddToQueue(track) },
                                modifier = Modifier.testTag("music_result_row_$idx")
                            )
                        }
                    }
                }
            } else {
                // Shared Queue Tab
                if (music.queue.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.06f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = null,
                                    tint = Color(0xFFA78BFA),
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = if (isHindi) "साझा कतार अभी खाली है" else "Shared Queue is empty",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isHindi) "आप या आपका दोस्त कोई भी गाना खोजकर प्ले या कतार में जोड़ सकते हैं।"
                                    else "Search any song or live radio station and tap Play or + Queue.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(music.queue, key = { idx, tr -> "q_${tr.id}_$idx" }) { idx, track ->
                        val isCurrent = idx == music.queueIndex
                        Surface(
                            onClick = { onPlayQueueIndex(idx) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCurrent) Color(0xFF3B0764).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) Color(0xFFEC4899) else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("music_queue_row_$idx")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (isCurrent) "▶" else "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCurrent) Color(0xFFF472B6) else Color(0xFF94A3B8),
                                    modifier = Modifier.width(22.dp),
                                    textAlign = TextAlign.Center
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val addedLine = if (track.addedByName.isNotBlank()) {
                                        "${track.artist} • ${if (isHindi) "जोड़ा: " else "by "}${track.addedByName}"
                                    } else {
                                        track.artist
                                    }
                                    Text(
                                        text = addedLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveFromQueue(idx) },
                                    modifier = Modifier.size(40.dp).testTag("music_queue_remove_$idx")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove from queue", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun NowPlayingHeroCard(
    music: MusicTogetherUiState,
    isHindi: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onStopSession: () -> Unit
) {
    val track = music.currentTrack
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            1.2.dp,
            if (music.isPlaying) Color(0xFFEC4899).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier.fillMaxWidth().testTag("music_now_playing_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1E1B4B), Color(0xFF3B0764), Color(0xFF111827))
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFEC4899)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (track != null && track.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (track?.liveStream == true) Icons.Default.Radio else Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = track?.title ?: if (isHindi) "कोई गाना चुनें" else "Pick any song to listen together",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: if (isHindi) "नीचे सर्च करें या कैटेगरी चुनें" else "Search below or pick Bollywood, Lo-Fi, or Live Radio",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (track != null) {
                            val srcLabel = when (track.sourceType) {
                                MusicSourceType.AUDIUS -> "Audius"
                                MusicSourceType.RADIO -> "Live Radio"
                                MusicSourceType.ARCHIVE -> "Archive"
                                MusicSourceType.DIRECT_URL -> "Direct"
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$srcLabel • ${track.bitrateKbps} kbps",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFBCFE8),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (music.lastActionByName.isNotBlank() && track != null) {
                            Text(
                                text = "• ${music.lastActionByName}",
                                fontSize = 11.sp,
                                color = Color(0xFF6EE7B7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Progress / Seek Bar or Live Indicator
            if (track != null) {
                if (track.liveStream) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFDC2626).copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color(0xFFF87171))
                        ) {
                            Text(
                                text = if (isHindi) "🔴 लाइव ऑडियो रेडियो" else "🔴 LIVE AD-FREE AUDIO",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFCA5A5),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = if (music.isBuffering) "Buffering..." else if (music.isPlaying) "Streaming" else "Paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                } else {
                    val durMs = music.durationMs.coerceAtLeast(track.durationSec * 1000L)
                    val safeFraction = if (durMs > 0L) {
                        (music.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val shownFraction = if (isDraggingSlider) dragFraction else safeFraction
                    val shownPosMs = if (isDraggingSlider && durMs > 0L) (dragFraction * durMs).toLong() else music.currentPositionMs

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Slider(
                            value = shownFraction,
                            onValueChange = { frac ->
                                isDraggingSlider = true
                                dragFraction = frac
                            },
                            onValueChangeFinished = {
                                isDraggingSlider = false
                                if (durMs > 0L) {
                                    onSeekTo((dragFraction * durMs).toLong())
                                }
                            },
                            enabled = durMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFF472B6),
                                activeTrackColor = Color(0xFFEC4899),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("music_seek_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = MusicSyncEngine.formatDurationMs(shownPosMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = if (durMs > 0L) MusicSyncEngine.formatDurationMs(durMs) else "--:--",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            if (!music.playbackError.isNullOrBlank()) {
                Text(
                    text = music.playbackError,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFCA5A5)
                )
            }

            // Transport Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.size(48.dp).testTag("music_repeat_btn")
                ) {
                    Icon(
                        imageVector = if (music.repeatMode == "ONE") Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat mode ${music.repeatMode}",
                        tint = if (music.repeatMode == "OFF") Color(0xFF64748B) else Color(0xFF6EE7B7)
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    enabled = track != null,
                    modifier = Modifier.size(48.dp).testTag("music_prev_btn")
                ) {
                    Icon(
                        Icons.Default.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = if (track != null) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    enabled = track != null,
                    shape = CircleShape,
                    color = if (track != null) Color(0xFFEC4899) else Color.White.copy(alpha = 0.2f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(62.dp).testTag("music_play_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (music.isBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (music.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = music.queue.size > 1,
                    modifier = Modifier.size(48.dp).testTag("music_next_btn")
                ) {
                    Icon(
                        Icons.Default.SkipNext,
                        contentDescription = "Next track",
                        tint = if (music.queue.size > 1) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onStopSession,
                    enabled = track != null || music.isBackgroundServiceActive,
                    modifier = Modifier.size(48.dp).testTag("music_stop_btn")
                ) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Stop music session",
                        tint = if (track != null || music.isBackgroundServiceActive) Color(0xFFF87171) else Color.White.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicCatalogRowCard(
    track: MusicTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isHindi: Boolean,
    onPlayNow: () -> Unit,
    onAddQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onPlayNow,
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) Color(0xFF3B0764).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            1.dp,
            if (isCurrent) Color(0xFFEC4899) else Color.White.copy(alpha = 0.11f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF312E81)),
                contentAlignment = Alignment.Center
            ) {
                if (track.artworkUrl.isNotBlank()) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (track.liveStream) Icons.Default.Radio else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color(0xFFC4B5FD),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaTail = if (track.liveStream) {
                    "🔴 LIVE • ${track.bitrateKbps}k"
                } else if (track.durationSec > 0L) {
                    "${MusicSyncEngine.formatDurationMs(track.durationSec * 1000L)} • ${track.bitrateKbps}k"
                } else {
                    "${track.bitrateKbps} kbps"
                }
                Text(
                    text = "${track.artist} • $metaTail",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onAddQueue,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = if (isHindi) "कतार में जोड़ें" else "Add to queue",
                    tint = Color(0xFF93C5FD),
                    modifier = Modifier.size(22.dp)
                )
            }

            Surface(
                onClick = onPlayNow,
                shape = CircleShape,
                color = if (isPlaying) Color(0xFF22C55E) else Color(0xFFEC4899),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                        contentDescription = if (isHindi) "प्ले करें" else "Play now",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Compact persistent floating mini-player bar shown across other app screens whenever
 * Divyadristhi Music Together is actively running in the background.
 */
@Composable
fun GlobalMusicMiniPlayerBar(
    music: MusicTogetherUiState,
    isHindi: Boolean,
    onOpenMusicTogether: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = music.currentTrack ?: return
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
        border = BorderStroke(1.2.dp, Color(0xFFEC4899).copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMusicTogether)
            .testTag("global_music_mini_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEC4899)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (music.isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (music.isPlaying) {
                        if (isHindi) "🎵 साथ में संगीत चालू • टैप करें" else "🎵 Music Together Live • Tap to open"
                    } else {
                        if (isHindi) "⏸ रुका हुआ • टैप करें" else "⏸ Paused • Tap to open"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6EE7B7),
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(42.dp).testTag("mini_music_play_pause_btn")
            ) {
                Icon(
                    imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (music.isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }
            if (music.queue.size > 1) {
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(40.dp).testTag("mini_music_next_btn")
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White)
                }
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier.size(40.dp).testTag("mini_music_stop_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Stop music", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
            }
        }
    }
}
