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
    val bg = Color(0xFF090B0C)
    val panel = Color(0xFF15191B)
    val white = Color(0xFFF5F5F5)
    val muted = Color(0xFFADB4B7)

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFE0B15B), onPrimary = Color(0xFF15110A),
        secondary = Color(0xFFC99443), background = bg, surface = panel,
        onBackground = white, onSurface = white, surfaceVariant = Color(0xFF242A2D)
    )) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = panel, drawerContentColor = white) {
                    Spacer(Modifier.height(26.dp))
                    Text("راديو اليمن والعالم", Modifier.padding(horizontal = 20.dp), fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("YEMEN WORLD RADIO", Modifier.padding(start = 20.dp, top = 4.dp, bottom = 22.dp), color = muted, fontSize = 10.sp, letterSpacing = 2.sp)
                    HorizontalDivider(color = Color(0xFF303639))
                    listOf("الرئيسية", "تواصل مع المطور", "تقييم التطبيق", "سياسة الخصوصية", "عن التطبيق").forEach { item ->
                        NavigationDrawerItem(
                            label = { Text(item, fontWeight = FontWeight.SemiBold) },
                            selected = page == item,
                            onClick = {
                                page = item; scope.launch { drawerState.close() }
                                when(item) {
                                    "تواصل مع المطور" -> context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply { putExtra(Intent.EXTRA_SUBJECT, "راديو اليمن والعالم") })
                                    "تقييم التطبيق" -> try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))) } catch (_: Exception) { infoDialog = "سيظهر رابط التقييم بعد نشر التطبيق على متجر Google Play." }
                                    "سياسة الخصوصية" -> infoDialog = """سياسة الخصوصية – راديو اليمن والعالم

آخر تحديث: 6 ديسمبر 2026

1. نطاق السياسة
توضح هذه السياسة البيانات التي يتعامل معها تطبيق راديو اليمن والعالم عند استخدامه للاستماع إلى المحطات الإذاعية وعرض دليل المحطات.

2. البيانات التي نجمعها
لا ينشئ التطبيق حساب مستخدم، ولا يطلب الاسم أو رقم الهاتف أو البريد الإلكتروني أو جهات الاتصال أو الموقع الجغرافي. لا نبيع البيانات الشخصية ولا ننشئ ملفًا شخصيًا للمستخدم.

3. دليل المحطات والبث
يتصل التطبيق بخدمة Radio Browser للحصول على أسماء المحطات وبلدانها وروابط البث. وعند اختيار محطة، يتصل الجهاز بخادم البث الخاص بها. تتلقى هذه الخوادم البيانات التقنية اللازمة لإجراء الاتصال، مثل عنوان IP ونوع الطلب ووقت الاتصال، وفق ممارسات وسياسات مشغليها. نحن لا نملك خوادم المحطات ولا نتحكم في محتواها أو ممارسات الخصوصية لديها.

4. التخزين على الجهاز
يحفظ التطبيق نسخة محلية من قائمة المحطات وبياناتها الأساسية لتسهيل عرض الدليل عند فتح التطبيق لاحقًا. تبقى هذه البيانات على جهازك، ويمكن حذفها بمسح بيانات التطبيق أو إلغاء تثبيته. حفظ القائمة لا يعني حفظ الصوت؛ تشغيل البث المباشر يحتاج إلى اتصال بالإنترنت، أما استقبال FM فيعتمد على عتاد الهاتف وتطبيق الراديو المتوافق معه.

5. الإعلانات
لا يتضمن الإصدار الحالي من التطبيق حزمة Google Mobile Ads ولا يعرض إعلانات من خلال AdMob. إذا أضيفت خدمة إعلانية مستقبلًا، فسيتم تحديث هذه السياسة وبيان البيانات التي تعالجها الخدمة قبل تفعيلها.

6. مشاركة البيانات
لا نبيع بيانات المستخدمين ولا نشارك قاعدة بيانات شخصية لأن التطبيق لا ينشئ قاعدة من هذا النوع. عند استخدام الدليل أو تشغيل محطة، تنتقل طلبات الاتصال مباشرة إلى مزود الدليل أو خادم البث المعني، وتخضع معالجة البيانات لدى تلك الجهات لسياساتها الخاصة.

7. الأذونات
يستخدم التطبيق إذن الإنترنت لجلب دليل المحطات وتشغيل البث. ويستخدم إذن حالة الشبكة للتحقق من حالة الاتصال. لا يطلب التطبيق إذن الموقع أو الكاميرا أو الميكروفون أو جهات الاتصال.

8. الأطفال
التطبيق عام وليس مصممًا خصيصًا للأطفال، ولا يطلب منهم تقديم بيانات شخصية. إذا تغير الجمهور المستهدف أو أضيفت خدمات تتطلب موافقات خاصة، فسيتم الالتزام بالمتطلبات القانونية وسياسات المنصات ذات الصلة.

9. أمن المعلومات
نقتصر على البيانات والاتصالات اللازمة لتقديم وظائف التطبيق. ومع ذلك، لا يمكن ضمان توافر خدمات الدليل أو استمرار بث المحطات أو مستوى الأمان والخصوصية لدى خوادم الجهات الخارجية.

10. خيارات المستخدم
يمكنك التوقف عن استخدام التطبيق أو منع اتصاله بالإنترنت من إعدادات جهازك. عند منع الإنترنت، قد تتمكن من رؤية قائمة المحطات التي سبق حفظها، لكن البث الإذاعي عبر الإنترنت لن يعمل. ويمكن حذف البيانات المحلية بمسح بيانات التطبيق أو إلغاء تثبيته.

11. التغييرات والتواصل
قد تُحدّث هذه السياسة عند تغيير وظائف التطبيق أو مزودي خدماته. وتُعد النسخة المنشورة مع التطبيق هي النسخة السارية.

"""
                                    "عن التطبيق" -> infoDialog = "راديو اليمن والعالم\nتطبيق للاستماع إلى المحطات الإذاعية عبر الإنترنت. بعض المحطات قد تتوقف أو تغيّر روابط البث."
                                }
                            },
                            icon = { Icon(when(item) { "تواصل مع المطور" -> Icons.Default.Email; "تقييم التطبيق" -> Icons.Default.Star; "سياسة الخصوصية" -> Icons.Default.Policy; "عن التطبيق" -> Icons.Default.Info; else -> Icons.Default.Home }, null) },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = Color(0xFF34302A), selectedTextColor = Color(0xFFE0B15B), selectedIconColor = Color(0xFFE0B15B))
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
                    actions = { IconButton(onClick = { reload++ }) { Icon(Icons.Default.Refresh, "تحديث", tint = Color(0xFFE0B15B)) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = bg, titleContentColor = white)
                )
            }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                    if (selected != null) {
                        Surface(color = Color(0xFF29251E), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (playing) "يُبث الآن" else "المحطة المختارة", color = Color(0xFFE0B15B), fontSize = 11.sp)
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
                        border = BorderStroke(1.dp, Color(0xFF41484B))
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Search, null, tint = Color(0xFFE0B15B))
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
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE0B15B), selectedLabelColor = Color.Black, labelColor = white))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    when {
                        loading && stations.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFE0B15B)) }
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
                                        Surface(color = Color(0xFF28231B), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Radio, null, tint = Color(0xFFE0B15B)) }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(station.name, fontWeight = FontWeight.Bold, color = white, fontSize = 15.sp, maxLines = 2)
                                            Text(station.secondaryName, color = Color(0xFFE0B15B), fontSize = 11.sp, maxLines = 1)
                                            Text(listOf(station.country, station.tags).filter { it.isNotBlank() }.joinToString(" • "), color = muted, fontSize = 10.sp, maxLines = 1)
                                        }
                                        FilledIconButton(onClick = { onPlay(station) }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE0B15B), contentColor = Color.Black)) {
                                            Icon(Icons.Default.PlayArrow, "تشغيل")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (loading && stations.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFE0B15B))
                }
            }
        }
        if (infoDialog != null) AlertDialog(
            onDismissRequest = { infoDialog = null },
            title = { Text(page, color = white) },
            text = { Text(infoDialog!!.replace("\\n", "\n"), Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), color = muted) },
            confirmButton = { TextButton(onClick = { infoDialog = null }) { Text("حسناً", color = Color(0xFFE0B15B)) } },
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
