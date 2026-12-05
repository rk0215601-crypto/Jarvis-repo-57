package com.jarvis.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.concurrent.Executors

private val AppBackground = Color(0xFF212121)
private val Panel = Color(0xFF2F2F2F)
private val PanelLight = Color(0xFF3A3A3A)
private val MainText = Color(0xFFF4F4F4)
private val MutedText = Color(0xFFAAAAAA)
private val Accent = Color(0xFFB7E4D2)

internal data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                JarvisChatScreen(
                    apiKey = { getSharedPreferences("jarvis_settings", MODE_PRIVATE).getString("gemini_api_key", "") ?: "" },
                    saveApiKey = { key -> getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit().putString("gemini_api_key", key.trim()).apply() }
                )
            }
        }
    }
}

@Composable
private fun JarvisChatScreen(apiKey: () -> String, saveApiKey: (String) -> Unit) {
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var input by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(apiKey()) }
    var isLoading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val uiHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }

    if (settingsOpen) {
        AlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text("Gemini API Settings") },
            text = {
                Column {
                    Text("Paste your Google AI Studio API key. It stays in this app's private local storage; it is not written to this GitHub repository.", fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("Gemini API key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("For a public app, use a secure backend instead of embedding a shared key in the app.", fontSize = 11.sp, color = MutedText)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    saveApiKey(keyDraft)
                    settingsOpen = false
                    status = if (keyDraft.isBlank()) "API key removed." else "API key saved on this device."
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { settingsOpen = false }) { Text("Cancel") }
            }
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = AppBackground) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    Text("☰", color = MainText, fontSize = 24.sp,
                        modifier = Modifier.clickable { menuExpanded = true }.padding(8.dp))
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Panel)
                    ) {
                        DropdownMenuItem(
                            text = { Text("New chat", color = MainText) },
                            onClick = { messages.clear(); input = ""; status = ""; menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Gemini API settings", color = MainText) },
                            onClick = { keyDraft = apiKey(); settingsOpen = true; menuExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("About Jarvis", color = MainText) },
                            onClick = { status = "Jarvis • Gemini-powered assistant"; menuExpanded = false }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Jarvis", color = MainText, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(6.dp))
                    Text("⌄", color = MutedText, fontSize = 18.sp)
                }
                Text("✎", color = MainText, fontSize = 23.sp,
                    modifier = Modifier.clickable { messages.clear(); input = ""; status = "" }.padding(8.dp))
            }

            if (messages.isEmpty()) {
                WelcomeContent(onSuggestionClick = { input = it }, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 22.dp, bottom = 20.dp)
                ) { items(messages) { MessageBubble(it) } }
            }

            if (isLoading) {
                Text("Jarvis is thinking…", color = MutedText, fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, bottom = 8.dp))
            }
            if (status.isNotBlank()) {
                Text(status, color = MutedText, fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp))
            }

            Composer(
                value = input,
                onValueChange = { input = it },
                enabled = !isLoading,
                onSend = {
                    val clean = input.trim()
                    if (clean.isNotEmpty() && !isLoading) {
                        val key = apiKey()
                        if (key.isBlank()) {
                            keyDraft = ""
                            settingsOpen = true
                            status = "Add your Gemini API key in Settings first."
                        } else {
                            messages.add(ChatMessage(clean, true))
                            input = ""
                            isLoading = true
                            status = ""
                            val history = messages.toList()
                            executor.execute {
                                val answer = try {
                                    GeminiClient.generate(key, history)
                                } catch (error: Exception) {
                                    "Gemini error: ${error.message ?: "Please try again."}"
                                }
                                uiHandler.post {
                                    messages.add(ChatMessage(answer, false))
                                    isLoading = false
                                }
                            }
                        }
                    }
                }
            )
            Text(
                text = "AI responses can be inaccurate. Check important information.",
                color = Color(0xFF858585), fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp, start = 12.dp, end = 12.dp)
            )
        }
    }
}

@Composable
private fun WelcomeContent(onSuggestionClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(modifier = Modifier.size(58.dp).background(Color(0xFF343F3A), CircleShape), contentAlignment = Alignment.Center) {
            Text("✦", color = Accent, fontSize = 31.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text("What can I help with?", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text("Ask Jarvis anything. Your AI assistant starts here.", color = MutedText, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        SuggestionCard("✧  Explain something", "Explain a topic in simple words") { onSuggestionClick("Explain a topic in simple words") }
        Spacer(Modifier.height(10.dp))
        SuggestionCard("⌘  Help me write", "Draft a message or an idea") { onSuggestionClick("Help me write a message") }
        Spacer(Modifier.height(10.dp))
        SuggestionCard("⌁  Brainstorm ideas", "Think through a project with me") { onSuggestionClick("Help me brainstorm project ideas") }
    }
}

@Composable
private fun SuggestionCard(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = MutedText, fontSize = 12.sp)
        }
        Text("›", color = MutedText, fontSize = 23.sp)
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
        if (!message.fromUser) {
            Box(modifier = Modifier.padding(top = 2.dp, end = 9.dp).size(30.dp).background(Color(0xFF343F3A), CircleShape), contentAlignment = Alignment.Center) {
                Text("✦", color = Accent, fontSize = 17.sp)
            }
        }
        Text(
            text = message.text, color = MainText, fontSize = 15.sp, lineHeight = 22.sp,
            modifier = Modifier.fillMaxWidth(0.88f).background(if (message.fromUser) PanelLight else Color.Transparent, RoundedCornerShape(18.dp)).padding(horizontal = 15.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun Composer(value: String, onValueChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).background(Panel, RoundedCornerShape(26.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        BasicTextField(
            value = value, onValueChange = onValueChange, enabled = enabled,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            textStyle = TextStyle(color = MainText, fontSize = 16.sp), minLines = 1, maxLines = 5,
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) Text("Message Jarvis", color = MutedText, fontSize = 16.sp)
                    innerTextField()
                }
            }
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("+", color = MutedText, fontSize = 25.sp, modifier = Modifier.clickable { }.padding(end = 15.dp))
                Text("Tools", color = MutedText, fontSize = 13.sp)
            }
            Box(
                modifier = Modifier.size(38.dp).background(if (value.isNotBlank() && enabled) Accent else PanelLight, CircleShape).clickable(enabled = enabled, onClick = onSend),
                contentAlignment = Alignment.Center
            ) {
                Text("↑", color = Color(0xFF202020), fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
