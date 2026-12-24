package com.jarvis.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val JarvisRed = Color(0xFFE50924)
private val JarvisInk = Color(0xFF24212A)
private val JarvisMuted = Color(0xFF646170)
private val JarvisPale = Color(0xFFFFF5F7)

@Composable
internal fun JarvisHomeContent(onSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Color(0xFFFFFCFD))) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(58.dp).shadow(9.dp, RoundedCornerShape(17.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFF263E), Color(0xFFCA001B))), RoundedCornerShape(17.dp)),
                contentAlignment = Alignment.Center
            ) { Text("✦", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Jarvis", color = Color(0xFF15131A), fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("AI Assistant", color = JarvisMuted, fontSize = 16.sp)
            }
            Box(
                Modifier.size(54.dp).shadow(8.dp, CircleShape).background(Color(0xFFFFF0F3), CircleShape)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center
            ) { Text("⚙", color = JarvisInk, fontSize = 29.sp) }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val waves = Path().apply {
                    moveTo(0f, h * .76f)
                    cubicTo(w * .20f, h * .70f, w * .24f, h * .92f, w * .48f, h * .87f)
                    cubicTo(w * .72f, h * .83f, w * .79f, h * .70f, w, h * .79f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(waves, Brush.verticalGradient(listOf(Color(0xFFFFE9EE), Color(0xFFFFB5C2), Color(0xFFE90022)), h * .72f, h))
                val lower = Path().apply {
                    moveTo(0f, h * .88f)
                    cubicTo(w * .25f, h * .79f, w * .38f, h * .99f, w * .62f, h * .91f)
                    cubicTo(w * .82f, h * .84f, w * .90f, h * .83f, w, h * .91f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(lower, Brush.verticalGradient(listOf(Color(0xFFFF425B), Color(0xFFD90020)), h * .84f, h))
                drawCircle(Color(0xFFFFDCE3).copy(alpha = .45f), radius = w * .25f, center = Offset(w * 1.04f, h * .10f))
                drawCircle(Color(0xFFFFE8ED).copy(alpha = .6f), radius = w * .29f, center = Offset(-w * .10f, h * .56f))
            }
            Column(
                Modifier.fillMaxSize().padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                GlassOrb(Modifier.size(246.dp))
                Spacer(Modifier.height(22.dp))
                Text("Hello boss", color = Color(0xFF21151A), fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GlassOrb(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().shadow(22.dp, CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFFF7FA), Color(0xFFFF263F), Color(0xFFB9001E), Color(0xFF710018))), CircleShape)
        )
        Box(
            Modifier.fillMaxWidth(.88f).fillMaxHeight(.43f).offset(y = (-42).dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .88f), Color(0xFFFFA5B5).copy(alpha = .55f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth(.82f).fillMaxHeight(.42f).offset(y = 45.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color.Transparent, Color(0xFFFFB3C1).copy(alpha = .78f), Color.White.copy(alpha = .86f))))
        )
        Box(
            Modifier.fillMaxSize(.92f).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color.Transparent, Color(0xFF690016).copy(alpha = .20f), Color(0xFFFFF1F5).copy(alpha = .30f))))
        )
    }
}

@Composable
internal fun JarvisBottomNavigation(selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 5.dp, end = 5.dp, bottom = 12.dp, top = 5.dp)
            .shadow(16.dp, RoundedCornerShape(34.dp))
            .background(Color.White, RoundedCornerShape(34.dp))
            .height(78.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        NavItem("⌂", "Home", selected, onSelect)
        NavItem("▤", "Chat", selected, onSelect)
        Box(
            Modifier.size(88.dp).offset(y = (-10).dp).shadow(13.dp, CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFFF344D), Color(0xFFCF001D))), CircleShape)
                .clickable { onSelect("Mic") },
            contentAlignment = Alignment.Center
        ) { Text("🎙", color = Color.White, fontSize = 34.sp) }
        NavItem("⚙", "Settings", selected, onSelect)
        NavItem("👤", "Profile", selected, onSelect)
    }
}

@Composable
private fun NavItem(icon: String, label: String, selected: String, onSelect: (String) -> Unit) {
    val active = selected == label
    Column(
        Modifier.width(66.dp).fillMaxHeight().clickable { onSelect(label) }.padding(top = 10.dp, bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(icon, color = if (active) JarvisRed else Color(0xFF555568), fontSize = 27.sp)
        Spacer(Modifier.height(1.dp))
        Text(label, color = if (active) JarvisRed else Color(0xFF4E4B5A), fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        if (active) Box(Modifier.padding(top = 3.dp).width(26.dp).height(3.dp).clip(CircleShape).background(JarvisRed))
    }
}

@Composable
internal fun JarvisProfileContent(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Color(0xFFFFFCFD)).padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(36.dp))
        Box(Modifier.size(100.dp).background(Brush.linearGradient(listOf(Color(0xFFFF344D), Color(0xFFBD001B))), CircleShape), contentAlignment = Alignment.Center) {
            Text("✦", color = Color.White, fontSize = 48.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text("Your Profile", color = JarvisInk, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Personalize your Jarvis assistant", color = JarvisMuted, fontSize = 14.sp)
        Spacer(Modifier.height(30.dp))
        ProfileRow("Name", "Boss")
        ProfileRow("Assistant", "Jarvis")
        ProfileRow("App", "Jarvis AI Assistant")
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).shadow(4.dp, RoundedCornerShape(16.dp)).background(JarvisPale, RoundedCornerShape(16.dp)).padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = JarvisMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = JarvisInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun JarvisSettingsContent(onApiSettings: () -> Unit, onLanguage: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Color(0xFFFFFCFD)).padding(22.dp)) {
        Text("Settings", color = JarvisInk, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Manage your Jarvis experience", color = JarvisMuted, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
        SettingRow("Gemini API", "Manage your AI connection", onApiSettings)
        SettingRow("Language", "Choose your preferred language", onLanguage)
        SettingRow("Voice output", "Speech replies are enabled in chat") {}
        SettingRow("Privacy", "Your chats stay on this device") {}
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).shadow(5.dp, RoundedCornerShape(17.dp)).background(JarvisPale, RoundedCornerShape(17.dp)).clickable(onClick = onClick).padding(16.dp)) {
        Text(title, color = JarvisInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = JarvisMuted, fontSize = 12.sp)
    }
}
