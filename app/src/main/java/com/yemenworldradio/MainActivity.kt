package com.yemenworldradio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private data class Station(
    val name: String,
    val country: String,
    val tags: String,
    val streamUrl: String
)

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent {
            var selectedStation by remember { mutableStateOf<Station?>(null) }
            var playing by remember { mutableStateOf(false) }
            var playbackError by remember { mutableStateOf<String?>(null) }

            DisposableEffect(player) {
                val listener = object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        playing = isPlaying
                    }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        playing = false
                        playbackError = "تعذر تشغيل هذه المحطة؛ قد يكون رابط البث متوقفاً."
                    }
                }
                player.addListener(listener)
                onDispose { player.removeListener(listener) }
            }

            RadioHome(
                selectedStation = selectedStation,
                playing = playing,
                playbackError = playbackError,
                onPlay = { station ->
                    selectedStation = station
                    playbackError = null
                    player.setMediaItem(MediaItem.fromUri(station.streamUrl))
                    player.prepare()
                    player.play()
                },
                onPause = { player.pause() },
                onStop = {
                    player.stop()
                    selectedStation = null
                    playing = false
                    playbackError = null
                }
            )
        }
    }

    override fun onStop() {
        super.onStop()
        // Keep the stream alive while the user temporarily switches apps.
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
private fun RadioHome(
    selectedStation: Station?,
    playing: Boolean,
    playbackError: String?,
    onPlay: (Station) -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit
) {
    var category by remember { mutableStateOf("اليمن") }
    var query by remember { mutableStateOf("") }
    var stations by remember { mutableStateOf<List<Station>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(category, reloadKey) {
        loading = true
        loadError = null
        try {
            stations = withContext(Dispatchers.IO) { fetchStations(category) }
            if (stations.isEmpty()) loadError = "لم يعثر دليل البث على محطات متاحة لهذا التصنيف حالياً."
        } catch (e: Exception) {
            loadError = "تعذر الاتصال بدليل المحطات. تحقق من الإنترنت ثم أعد المحاولة."
        } finally {
            loading = false
        }
    }

    val visibleStations = stations.filter {
        it.name.contains(query, ignoreCase = true) ||
            it.country.contains(query, ignoreCase = true) ||
            it.tags.contains(query, ignoreCase = true)
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF075E54),
            secondary = Color(0xFFC18A38),
            background = Color(0xFFF3F6F5),
            surface = Color.White
        )
    ) {
        Scaffold(containerColor = Color(0xFFF3F6F5)) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(14.dp))
                Text("راديو اليمن والعالم", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color(0xFF123B38))
                Text("محطات إذاعية حقيقية تبث عبر الإنترنت", fontSize = 13.sp, color = Color(0xFF61736F))
                Spacer(Modifier.height(14.dp))

                if (selectedStation != null) {
                    Surface(
                        color = Color(0xFF075E54),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(if (playing) "يُبث الآن" else "المحطة المحددة", color = Color(0xFFD8EEE8), fontSize = 12.sp)
                                Text(selectedStation.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                                playbackError?.let { Text(it, color = Color(0xFFFFD7C9), fontSize = 11.sp) }
                            }
                            IconButton(onClick = { if (playing) onPause() else onPlay(selectedStation) }) {
                                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "تشغيل أو إيقاف مؤقت", tint = Color.White)
                            }
                            TextButton(onClick = onStop) { Text("إيقاف", color = Color.White) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("ابحث عن محطة") },
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("اليمن", "عربي", "العالم").forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { reloadKey++ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث المحطات")
                    }
                }
                Spacer(Modifier.height(6.dp))

                when {
                    loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(10.dp))
                            Text("جارٍ تحميل المحطات الحقيقية...")
                        }
                    }
                    loadError != null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(loadError!!, color = Color(0xFF8B3930))
                            Button(onClick = { reloadKey++ }) { Text("إعادة المحاولة") }
                        }
                    }
                    visibleStations.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("لا توجد نتائج مطابقة للبحث.")
                    }
                    else -> {
                        Text("المحطات المتاحة: ${visibleStations.size}", color = Color(0xFF63736F), fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 14.dp)
                        ) {
                            items(visibleStations, key = { it.streamUrl }) { station ->
                                Surface(
                                    shape = RoundedCornerShape(15.dp),
                                    color = Color.White,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(station.name, fontWeight = FontWeight.Bold, color = Color(0xFF203B38), maxLines = 2)
                                            Text(
                                                listOf(station.country, station.tags).filter { it.isNotBlank() }.joinToString(" • "),
                                                color = Color(0xFF71817E),
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                        FilledIconButton(onClick = { onPlay(station) }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل المحطة")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    "المحطات من دليل Radio Browser؛ توفر البث يعتمد على المحطة ومصدرها.",
                    modifier = Modifier.padding(vertical = 7.dp),
                    color = Color(0xFF71817E),
                    fontSize = 10.sp
                )
            }
        }
    }
}

private fun fetchStations(category: String): List<Station> {
    val params = when (category) {
        "اليمن" -> "&countrycode=YE"
        "عربي" -> "&language=arabic"
        else -> ""
    }
    val endpoint = "https://de1.api.radio-browser.info/json/stations/search?hidebroken=true&limit=100&order=clickcount&reverse=true$params"
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("User-Agent", "Yemen-World-Radio/1.0")
        setRequestProperty("Accept", "application/json")
    }
    return try {
        val response = connection.inputStream.bufferedReader().use { it.readText() }
        val json = JSONArray(response)
        buildList {
            for (i in 0 until json.length()) {
                val item = json.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                val stream = item.optString("url_resolved").ifBlank { item.optString("url") }.trim()
                if (name.isBlank() || stream.isBlank() || !(stream.startsWith("http://") || stream.startsWith("https://"))) continue
                add(
                    Station(
                        name = name,
                        country = item.optString("country"),
                        tags = item.optString("tags").replace(",", " • ").take(90),
                        streamUrl = stream
                    )
                )
            }
        }.distinctBy { it.streamUrl }
    } finally {
        connection.disconnect()
    }
}
