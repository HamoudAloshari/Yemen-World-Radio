package com.yemenworldradio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class Station(val name: String, val secondaryName: String, val country: String, val tags: String, val streamUrl: String)

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent {
            var selected by remember { mutableStateOf<Station?>(null) }
            var playing by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf(false) }
            DisposableEffect(player) {
                val listener = object : Player.Listener {
                    override fun onIsPlayingChanged(value: Boolean) { playing = value }
                    override fun onPlayerError(e: androidx.media3.common.PlaybackException) { playing = false; error = true }
                }
                player.addListener(listener)
                onDispose { player.removeListener(listener) }
            }
            RadioHome(selected, playing, error,
                onPlay = { station -> selected = station; error = false; player.setMediaItem(MediaItem.fromUri(station.streamUrl)); player.prepare(); player.play() },
                onPause = { player.pause() },
                onStop = { player.stop(); selected = null; playing = false; error = false })
        }
    }
    override fun onDestroy() { player.release(); super.onDestroy() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RadioHome(selected: Station?, playing: Boolean, playbackError: Boolean,
                      onPlay: (Station) -> Unit, onPause: () -> Unit, onStop: () -> Unit) {
    val context = LocalContext.current
    var category by remember { mutableStateOf("اليمن") }
    var query by remember { mutableStateOf("") }
    var stations by remember { mutableStateOf(loadCachedStations(context)) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf("الرئيسية") }
    var infoDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(category, reload) {
        loading = true
        loadError = false
        try {
            val fresh = withContext(Dispatchers.IO) { fetchStations(category) }
            if (fresh.isNotEmpty()) {
                stations = fresh
                saveCachedStations(context, fresh)
            } else if (stations.isEmpty()) loadError = true
        } catch (_: Exception) { if (stations.isEmpty()) loadError = true }
        finally { loading = false }
    }

    val filtered = stations.filter {
        it.name.contains(query, true) || it.secondaryName.contains(query, true) || it.country.contains(query, true) || it.tags.contains(query, true)
    }
    val bg = Color(0xFF071827)
    val panel = Color(0xFF102B3D)
    val white = Color(0xFFF5F5F5)
    val muted = Color(0xFFA9C2CC)

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF28C7B7), onPrimary = Color(0xFF15110A),
        secondary = Color(0xFF168F94), background = bg, surface = panel,
        onBackground = white, onSurface = white, surfaceVariant = Color(0xFF242A2D)
    )) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = panel, drawerContentColor = white) {
                    Spacer(Modifier.height(26.dp))
                    Text("راديو اليمن والعالم", Modifier.padding(horizontal = 20.dp), fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("YEMEN WORLD RADIO", Modifier.padding(start = 20.dp, top = 4.dp, bottom = 22.dp), color = muted, fontSize = 10.sp, letterSpacing = 2.sp)
                    HorizontalDivider(color = Color(0xFF294654))
                    listOf("الرئيسية", "تواصل مع المطور", "تقييم التطبيق", "سياسة الخصوصية", "عن التطبيق").forEach { item ->
                        NavigationDrawerItem(
                            label = { Text(item, fontWeight = FontWeight.SemiBold) },
                            selected = page == item,
                            onClick = {
                                page = item; scope.launch { drawerState.close() }
                                when(item) {
                                    "تواصل مع المطور" -> context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply { putExtra(Intent.EXTRA_SUBJECT, "راديو اليمن والعالم") })
                                    "تقييم التطبيق" -> try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))) } catch (_: Exception) { infoDialog = "سيظهر رابط التقييم بعد نشر التطبيق على متجر Google Play." }
                                    "سياسة الخصوصية" -> infoDialog = """سياسة الخصوصية – راديو اليمن والعالم\n\nآخر تحديث: 6 ديسمبر 2026\n\n1. الجهة المسؤولة\nهذا التطبيق يتيح الاستماع إلى محطات إذاعية عبر الإنترنت. بيانات التواصل مع المطور ستضاف عند اعتماد بريد رسمي.\n\n2. البيانات التي يعالجها التطبيق\nلا يطلب التطبيق إنشاء حساب ولا يطلب الاسم أو رقم الهاتف أو الموقع الجغرافي. قد يعالج نظام Android بيانات تقنية لازمة للتشغيل، كما قد تحفظ قائمة المحطات وروابط البث محلياً على جهازك لتسريع فتح التطبيق.\n\n3. الاتصال بالإنترنت ومصادر المحطات\nيتصل التطبيق بخدمة دليل Radio Browser لجلب أسماء المحطات وبياناتها وروابط البث. عند تشغيل محطة، يتصل جهازك بخادم البث التابع لتلك المحطة. تخضع هذه الخدمات لسياسات مشغليها، وقد تسجل عناوين IP وبيانات الاتصال وفق سياساتها. لا نتحكم في محتوى المحطات أو ممارسات خوادمها.\n\n4. الإعلانات وخدمات Google\nقد نضيف Google Mobile Ads (AdMob) لعرض الإعلانات. عند تفعيل الإعلانات، قد تجمع Google أو شركاؤها معرّفات إعلانية أو بيانات الجهاز وعنوان IP ومعلومات التفاعل مع الإعلان وبيانات التشخيص ومعلومات تقريبية عن البلد، وذلك لتقديم الإعلانات وقياسها ومنع الاحتيال، وفق إعدادات جهازك وموافقتك والقوانين المطبقة. لم تُفعّل الإعلانات في هذا الإصدار حتى الآن؛ سيُحدّث هذا البيان عند دمج SDK فعلياً.\n\n5. ملفات تعريف الارتباط والمعرّفات\nقد تستخدم خدمات الأطراف الثالثة تقنيات أو معرّفات مشابهة لأغراض الإعلان والقياس والأمان. لا ينشئ التطبيق حالياً نظام حسابات أو ملفات تعريف خاصة به.\n\n6. مشاركة البيانات\nلا نبيع البيانات الشخصية. قد تنتقل البيانات مباشرة إلى مزودي الخدمات الذين يحتاجهم التطبيق، مثل Radio Browser وخوادم المحطات وGoogle عند تفعيل AdMob، وفق وظائفهم وسياساتهم.\n\n7. الاحتفاظ والحذف\nتُحفظ قائمة المحطات مؤقتاً محلياً ويمكن حذفها بإزالة بيانات التطبيق أو إلغاء تثبيته. مدد الاحتفاظ لدى مزودي البث والإعلانات تخضع لسياساتهم.\n\n8. الأطفال\nالتطبيق ليس موجهاً خصيصاً للأطفال، ولا نطلب عمداً بيانات شخصية منهم. إذا تقرر توجيه التطبيق للأطفال فستُطبق متطلبات Google Play وAdMob الخاصة بالعائلات وموافقة الوالدين قبل الإطلاق.\n\n9. الأمان\nنستخدم الاتصالات المتاحة عبر خدمات الدليل والبث، لكن لا يمكن ضمان أمان أو توفر خوادم الأطراف الثالثة أو استمرار عمل كل محطة.\n\n10. خياراتك\nيمكنك إيقاف الإعلانات المخصصة من إعدادات إعلانات Google أو إعدادات جهازك حيثما كانت متاحة، كما يمكنك منع الاتصال بالإنترنت مع العلم أن البث الحي لن يعمل دون اتصال.\n\n11. التغييرات والتواصل\nقد نحدّث هذه السياسة عند إضافة الإعلانات أو ميزات جديدة. يجب نشر نسخة عامة محدثة من السياسة وإضافة بريد المطور الرسمي قبل نشر التطبيق أو تفعيل الإعلانات.\n\nملاحظة: هذه صيغة إفصاح داخل التطبيق وليست بديلاً عن مراجعة متطلبات Google Play وAdMob والقوانين المحلية قبل النشر.\n"""
                                    "عن التطبيق" -> infoDialog = "راديو اليمن والعالم\nتطبيق للاستماع إلى المحطات الإذاعية عبر الإنترنت. بعض المحطات قد تتوقف أو تغيّر روابط البث."
                                }
                            },
                            icon = { Icon(when(item) { "تواصل مع المطور" -> Icons.Default.Email; "تقييم التطبيق" -> Icons.Default.Star; "سياسة الخصوصية" -> Icons.Default.Policy; "عن التطبيق" -> Icons.Default.Info; else -> Icons.Default.Home }, null) },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = Color(0xFF19434B), selectedTextColor = Color(0xFF28C7B7), selectedIconColor = Color(0xFF28C7B7))
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text("الإصدار 1.0", Modifier.padding(20.dp), color = muted, fontSize = 11.sp)
                }
            }
        ) {
            Scaffold(containerColor = bg, topBar = {
                TopAppBar(
                    title = { Column { Text("راديو اليمن والعالم", fontWeight = FontWeight.Black, fontSize = 20.sp); Text("صوتك معك أينما كنت", color = muted, fontSize = 11.sp) } },
                    navigationIcon = { IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, "القائمة", tint = white) } },
                    actions = { IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, "تحديث", tint = Color(0xFF28C7B7)) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = bg, titleContentColor = white)
                )
            }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                    if (selected != null) {
                        Surface(color = Color(0xFF153A49), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (playing) "يُبث الآن" else "المحطة المختارة", color = Color(0xFF28C7B7), fontSize = 11.sp)
                                    Text(selected.name, color = white, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                                    if (playbackError) Text("تحقق من اتصال الإنترنت أو جرّب محطة أخرى", color = Color(0xFFFF9B8D), fontSize = 11.sp)
                                }
                                IconButton(onClick = { if (playing) onPause() else onPlay(selected) }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = white) }
                                IconButton(onClick = onStop) { Icon(Icons.Default.Stop, null, tint = white) }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = panel,
                        border = BorderStroke(1.dp, Color(0xFF3A5B69))
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Search, null, tint = Color(0xFF28C7B7))
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) Text("ابحث بالعربية أو الإنجليزية", color = muted, fontSize = 14.sp)
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    textStyle = TextStyle(color = white, fontSize = 14.sp),
                                    cursorBrush = SolidColor(Color.Transparent)
                                )
                            }
                            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "مسح البحث", tint = muted) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("اليمن", "عربي", "العالم").forEach { item ->
                            FilterChip(category == item, { category = item }, label = { Text(item) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF28C7B7), selectedLabelColor = Color.Black, labelColor = white))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    when {
                        loading && stations.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF28C7B7)) }
                        loadError -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("لا توجد محطات محفوظة. اتصل بالإنترنت لتحميل القائمة.", color = muted)
                                Button(onClick = { reload++ }) { Text("إعادة المحاولة") }
                            }
                        }
                        filtered.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("لا توجد نتائج", color = muted) }
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                            items(filtered, key = { it.streamUrl }) { station ->
                                Surface(color = panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = Color(0xFF173A46), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Radio, null, tint = Color(0xFF28C7B7)) }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(station.name, fontWeight = FontWeight.Bold, color = white, fontSize = 15.sp, maxLines = 2)
                                            Text(station.secondaryName, color = Color(0xFF28C7B7), fontSize = 11.sp, maxLines = 1)
                                            Text(listOf(station.country, station.tags).filter { it.isNotBlank() }.joinToString(" • "), color = muted, fontSize = 10.sp, maxLines = 1)
                                        }
                                        FilledIconButton(onClick = { onPlay(station) }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF28C7B7), contentColor = Color.Black)) {
                                            Icon(Icons.Default.PlayArrow, "تشغيل")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (loading && stations.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFF28C7B7))
                }
            }
        }
        if (infoDialog != null) AlertDialog(
            onDismissRequest = { infoDialog = null },
            title = { Text(page, color = white) },
            text = { Text(infoDialog!!.replace("\\n", "\n"), Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), color = muted) },
            confirmButton = { TextButton(onClick = { infoDialog = null }) { Text("حسناً", color = Color(0xFF28C7B7)) } },
            containerColor = panel
        )
    }
}

private fun loadCachedStations(context: Context): List<Station> {
    return try {
        val raw = context.getSharedPreferences("radio_cache", Context.MODE_PRIVATE).getString("stations", "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Station(o.optString("name"), o.optString("secondary"), o.optString("country"), o.optString("tags"), o.optString("url"))
        }.filter { it.name.isNotBlank() && it.streamUrl.startsWith("http") }
    } catch (_: Exception) { emptyList() }
}

private fun saveCachedStations(context: Context, stations: List<Station>) {
    val arr = JSONArray()
    stations.forEach { s -> arr.put(JSONObject().put("name", s.name).put("secondary", s.secondaryName).put("country", s.country).put("tags", s.tags).put("url", s.streamUrl)) }
    context.getSharedPreferences("radio_cache", Context.MODE_PRIVATE).edit().putString("stations", arr.toString()).apply()
}

private fun arabicStationName(name: String): String {
    val n = name.trim()
    val lower = n.lowercase()
    val known = listOf(
        "mareb" to "إذاعة مأرب", "marib" to "إذاعة مأرب", "sanaa" to "إذاعة صنعاء",
        "sana'a" to "إذاعة صنعاء", "aden" to "إذاعة عدن", "yemen radio" to "إذاعة اليمن",
        "al imaan" to "إذاعة الإيمان", "aliman" to "إذاعة الإيمان", "saba" to "إذاعة سبأ",
        "hadramout" to "إذاعة حضرموت", "hadrmout" to "إذاعة حضرموت", "taiz" to "إذاعة تعز",
        "ibb" to "إذاعة إب", "hodeidah" to "إذاعة الحديدة", "al hudaydah" to "إذاعة الحديدة"
    )
    known.firstOrNull { lower.contains(it.first) }?.let { return it.second }
    return transliterateArabic(n)
}

private fun transliterateArabic(value: String): String {
    val pairs = listOf("sh" to "ش", "ch" to "تش", "th" to "ث", "kh" to "خ", "gh" to "غ", "ph" to "ف", "oo" to "و", "ee" to "ي", "aa" to "ا")
    var result = value.lowercase()
    pairs.forEach { result = result.replace(it.first, it.second) }
    val chars = mapOf('a' to "ا", 'b' to "ب", 'c' to "ك", 'd' to "د", 'e' to "ي", 'f' to "ف", 'g' to "ج", 'h' to "ه", 'i' to "ي", 'j' to "ج", 'k' to "ك", 'l' to "ل", 'm' to "م", 'n' to "ن", 'o' to "و", 'p' to "ب", 'q' to "ق", 'r' to "ر", 's' to "س", 't' to "ت", 'u' to "و", 'v' to "ف", 'w' to "و", 'x' to "كس", 'y' to "ي", 'z' to "ز", ' ' to " ", '-' to " ", '&' to " و ")
    return result.map { chars[it] ?: if (it.isDigit()) it.toString() else "" }.joinToString("").trim().ifBlank { value }
}

private fun fetchStations(category: String): List<Station> {
    val params = when (category) { "اليمن" -> "&countrycode=YE"; "عربي" -> "&language=arabic"; else -> "" }
    val endpoint = "https://de1.api.radio-browser.info/json/stations/search?hidebroken=true&limit=1000&order=clickcount&reverse=true$params"
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"; connectTimeout = 12000; readTimeout = 15000
        setRequestProperty("User-Agent", "Yemen-World-Radio/1.0"); setRequestProperty("Accept", "application/json")
    }
    return try {
        val json = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        buildList {
            for (i in 0 until json.length()) {
                val item = json.optJSONObject(i) ?: continue
                val original = item.optString("name").trim()
                val stream = item.optString("url_resolved").ifBlank { item.optString("url") }.trim()
                if (original.isBlank() || !(stream.startsWith("http://") || stream.startsWith("https://"))) continue
                val country = item.optString("country")
                val arabic = arabicStationName(original)
                val primary = if (category == "العالم") original else arabic
                val secondary = if (category == "العالم") arabic else original
                add(Station(primary, secondary, country, item.optString("tags").replace(",", " • ").take(90), stream))
            }
        }.distinctBy { it.streamUrl }
    } finally { connection.disconnect() }
}
