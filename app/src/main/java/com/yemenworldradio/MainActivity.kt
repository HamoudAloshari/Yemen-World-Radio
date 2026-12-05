package com.yemenworldradio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Station(val name: String, val region: String, val category: String)

private val stations = listOf(
    Station("إذاعات اليمن", "اليمن", "يمني"),
    Station("إذاعات عربية", "الوطن العربي", "عربي"),
    Station("إذاعات عالمية", "حول العالم", "عالمي")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RadioHome() }
    }
}

@Composable
private fun RadioHome() {
    var selectedTab by remember { mutableStateOf("الكل") }
    val tabs = listOf("الكل", "يمني", "عربي", "عالمي")
    val filtered = stations.filter { selectedTab == "الكل" || it.category == selectedTab }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Color(0xFF0B625B),
        secondary = Color(0xFFB97828),
        background = Color(0xFFF5F7F6),
        surface = Color.White
    )) {
        Scaffold(containerColor = Color(0xFFF5F7F6)) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp)
            ) {
                Text("راديو اليمن والعالم", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color(0xFF123B38))
                Text("صوتك معك أينما كنت", color = Color(0xFF637572), fontSize = 14.sp)
                Spacer(Modifier.height(22.dp))
                Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF0B625B), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("استمع إلى محطاتك المفضلة", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("بث مباشر عبر الإنترنت، وراديو FM عند دعم الهاتف", color = Color(0xFFE1F1ED), fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("تصنيفات المحطات", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF193C38))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered) { station ->
                        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFE7F1EF)) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF0B625B), modifier = Modifier.padding(12.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(station.name, fontWeight = FontWeight.Bold, color = Color(0xFF203B38))
                                    Text(station.region, color = Color(0xFF71817E), fontSize = 12.sp)
                                }
                                Icon(Icons.Default.FavoriteBorder, contentDescription = "المفضلة", tint = Color(0xFFB97828))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("نسخة أولية — ستظهر المحطات الفعلية بعد إضافة روابط بث موثوقة.", color = Color(0xFF71817E), fontSize = 11.sp)
            }
        }
    }
}
