package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

private val AppBackground = Color(0xFFFCFCFD)
private val Panel = Color(0xFFF6F7F8)
private val PanelLight = Color(0xFFF0F2F4)
private val MainText = Color(0xFF202124)
private val MutedText = Color(0xFF6B7280)
private val Accent = Color(0xFF202124)

internal data class ChatMessage(val text: String, val fromUser: Boolean)

internal data class ChatSession(val id: String, val title: String, val updatedAt: Long, val messages: List<ChatMessage>)

private fun languageLocaleTag(language: String): String = when (language) {
    "Hindi" -> "hi-IN"
    "English" -> "en-US"
    "Bengali" -> "bn-IN"
    "Spanish" -> "es-ES"
    "French" -> "fr-FR"
    "German" -> "de-DE"
    "Japanese" -> "ja-JP"
    "Arabic" -> "ar-SA"
    else -> Locale.getDefault().toLanguageTag()
}

private fun isStopLiveVoiceCommand(message: String): Boolean {
    val text = message.trim().lowercase(Locale.ROOT)
        .removePrefix("you:").removePrefix("jarvis,").trim()
        .trimEnd('.', '!', '?')
    return text in setOf(
        "stop", "stop voice", "stop live voice", "turn off voice chat", "voice chat off",
        "jarvis stop", "jarvis stop listening", "voice chat band karo", "voice chat band kar do",
        "live voice band karo", "band karo", "band kar do", "ruk jao", "bas jarvis"
    ) || text.contains("stop live voice") || text.contains("voice chat band") ||
        text.contains("voice chat off") || text.contains("listening band") ||
        text.contains("live voice band")
}

private fun extractOpenAppCommand(message: String): String? {
    val text = message.trim()
    val patterns = listOf(
        Regex("^(?:please\\s+)?(?:open|launch|start)\\s+(?:the\\s+)?(?:app\\s+)?(.+)$", RegexOption.IGNORE_CASE),
        Regex("^(.+?)\\s+(?:app\\s+)?(?:khol|kholo|khol do|chalao|open karo)$", RegexOption.IGNORE_CASE),
        Regex("^(?:app\\s+)?(.+?)\\s+(?:ko\\s+)?open\\s+karo$", RegexOption.IGNORE_CASE)
    )
    for (pattern in patterns) {
        val match = pattern.matchEntire(text) ?: continue
        val name = match.groupValues[1].trim().trimEnd('.', '!', '?')
        if (name.isNotBlank() && name.length <= 50) return name
    }
    return null
}

class MainActivity : ComponentActivity() {
    private var speechEngine: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speechEngine = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                speechEngine?.language = Locale("hi", "IN")
            }
        }
        setContent {
            MaterialTheme {
                JarvisChatScreen(
                    apiKey = { getSharedPreferences("jarvis_settings", MODE_PRIVATE).getString("gemini_api_key", "") ?: "" },
                    saveApiKey = { key -> getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit().putString("gemini_api_key", key.trim()).apply() },
                    speak = { text, language ->
                    val locale = Locale.forLanguageTag(languageLocaleTag(language))
                    val availability = speechEngine?.setLanguage(locale)
                    if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                        speechEngine?.setLanguage(Locale.getDefault())
                    }
                    speechEngine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
                },
                    stopSpeaking = { speechEngine?.stop() }
                )
            }
        }
    }

    override fun onDestroy() {
        speechEngine?.stop()
        speechEngine?.shutdown()
        speechEngine = null
        super.onDestroy()
    }
}

@Composable
private fun JarvisChatScreen(
    apiKey: () -> String,
    saveApiKey: (String) -> Unit,
    speak: (String, String) -> Unit,
    stopSpeaking: () -> Unit
) {
    val context = LocalContext.current
    val savedChats = remember { ChatStorage.load(context) }
    val sessions = remember { mutableStateListOf<ChatSession>().apply { addAll(savedChats) } }
    var activeChatId by remember { mutableStateOf(savedChats.firstOrNull()?.id ?: UUID.randomUUID().toString()) }
    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(savedChats.firstOrNull()?.messages.orEmpty()) } }
    var drawerOpen by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var memoryOpen by remember { mutableStateOf(false) }
    var phoneControlHelp by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(apiKey()) }
    var selectedLanguage by remember { mutableStateOf(context.getSharedPreferences("jarvis_settings", android.content.Context.MODE_PRIVATE).getString("language", "Hindi") ?: "Hindi") }
    var isLoading by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var voiceMode by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var liveSession by remember { mutableStateOf<GeminiLiveVoiceSession?>(null) }
    var liveVoiceOn by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val executor = remember { Executors.newSingleThreadExecutor() }
    val uiHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }

    fun startNewChat() {
        stopSpeaking()
        messages.clear()
        activeChatId = UUID.randomUUID().toString()
        input = ""
        status = ""
        drawerOpen = false
    }

    fun openSavedChat(chat: ChatSession) {
        messages.clear()
        messages.addAll(chat.messages)
        activeChatId = chat.id
        input = ""
        status = ""
        drawerOpen = false
    }

    fun submitMessage(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || isLoading) return
        val lower = clean.lowercase(Locale.ROOT)
        when {
            lower.startsWith("remember that ") || lower.startsWith("remember ") ||
                lower.startsWith("yaad rakh ") || lower.startsWith("yaad rakhna ") -> {
                val note = when {
                    lower.startsWith("remember that ") -> clean.substringAfter("remember that ")
                    lower.startsWith("remember ") -> clean.substringAfter("remember ")
                    lower.startsWith("yaad rakhna ") -> clean.substringAfter("yaad rakhna ")
                    else -> clean.substringAfter("yaad rakh ")
                }.trim()
                if (note.isNotBlank()) {
                    JarvisMemory.remember(context, note)
                    messages.add(ChatMessage(clean, true))
                    messages.add(ChatMessage("Okay, I'll remember: $note", false))
                    input = ""
                    status = "Saved in on-device memory."
                    return
                }
            }
            lower in listOf("what do you remember", "show memory", "meri memory batao", "kya yaad hai", "memory dikhao") -> {
                val saved = JarvisMemory.load(context)
                val reply = if (saved.isEmpty()) "I don't have any saved memories yet. Say: Remember that ..."
                    else "Here's what I remember:\n" + saved.joinToString("\n") { "• $it" }
                messages.add(ChatMessage(clean, true))
                messages.add(ChatMessage(reply, false))
                input = ""
                return
            }
            lower in listOf("clear memory", "forget all memories", "meri memory clear karo") -> {
                JarvisMemory.clear(context)
                messages.add(ChatMessage(clean, true))
                messages.add(ChatMessage("All saved on-device memories have been cleared.", false))
                input = ""
                status = "Memory cleared."
                return
            }
        }
        val phoneAction = PhoneControl.execute(context, clean)
        if (phoneAction != null) {
            messages.add(ChatMessage(clean, true))
            messages.add(ChatMessage(phoneAction, false))
            input = ""
            status = phoneAction
            if (voiceMode) speak(phoneAction, selectedLanguage)
            return
        }
        val appName = extractOpenAppCommand(clean)
        if (appName != null) {
            messages.add(ChatMessage(clean, true))
            input = ""
            val launchResult = InstalledAppLauncher.open(context, appName)
            messages.add(ChatMessage(launchResult, false))
            status = launchResult
            if (voiceMode) speak(launchResult, selectedLanguage)
            return
        }
        val key = apiKey()
        if (key.isBlank()) {
            keyDraft = ""
            settingsOpen = true
            status = "Add your Gemini API key in Settings first."
            return
        }
        messages.add(ChatMessage(clean, true))
        input = ""
        isLoading = true
        status = "Thinking…"
        val history = messages.toList()
        executor.execute {
            val answer = try {
                GeminiClient.generate(key, history, selectedLanguage, JarvisMemory.load(context))
            } catch (error: Exception) {
                "Gemini error: ${error.message ?: "Please try again."}"
            }
            uiHandler.post {
                messages.add(ChatMessage(answer, false))
                isLoading = false
                status = ""
                if (voiceMode) speak(answer, selectedLanguage)
            }
        }
    }

    val liveMicPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val key = apiKey()
            if (key.isBlank()) {
                keyDraft = ""
                settingsOpen = true
                status = "Add your Gemini API key in Settings first."
            } else {
                val session = GeminiLiveVoiceSession(
                    context = context,
                    apiKey = key,
                    preferredLanguage = selectedLanguage,
                    onStatus = { message ->
                        uiHandler.post {
                            status = message
                            if (listOf("stopped", "disconnected", "failed", "connection lost", "could not start", "couldn't start", "audio output failed", "microphone could not").any { message.contains(it, true) }) {
                                liveVoiceOn = false
                                liveSession = null
                            }
                        }
                    },
                    onTranscript = { line -> uiHandler.post {
                        if (isStopLiveVoiceCommand(line)) {
                            liveSession?.stop()
                            liveSession = null
                            liveVoiceOn = false
                            status = "Live Voice stopped by voice command."
                        } else status = line
                    } }
                )
                liveSession = session
                liveVoiceOn = true
                session.start()
            }
        } else {
            status = "Microphone permission is needed for Live Voice."
        }
    }

    fun toggleLiveVoice() {
        val active = liveSession
        if (active != null) {
            liveSession = null
            liveVoiceOn = false
            active.stop()
        } else {
            liveMicPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val speechResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        isListening = false
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) submitMessage(spoken) else status = "I didn't catch that. Try again."
        } else {
            status = "Voice input cancelled or unavailable."
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            isListening = true
            status = "Listening…"
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageLocaleTag(selectedLanguage))
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageLocaleTag(selectedLanguage))
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Jarvis")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            try { speechResult.launch(intent) } catch (_: Exception) {
                isListening = false
                status = "Speech recognition is not available on this device."
            }
        } else {
            status = "Microphone permission is needed for voice chat."
        }
    }

    fun startVoiceInput() {
        stopSpeaking()
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            isListening = true
            status = "Listening…"
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageLocaleTag(selectedLanguage))
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageLocaleTag(selectedLanguage))
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Jarvis")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            try { speechResult.launch(intent) } catch (_: Exception) {
                isListening = false
                status = "Speech recognition is not available on this device."
            }
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (languageMenuOpen) {
        AlertDialog(
            onDismissRequest = { languageMenuOpen = false },
            title = { Text("Choose Jarvis language") },
            text = {
                Column {
                    listOf("Auto", "Hindi", "English", "Bengali", "Spanish", "French", "German", "Japanese", "Arabic").forEach { language ->
                        Text(language, color = if (selectedLanguage == language) Accent else MainText,
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedLanguage = language
                                context.getSharedPreferences("jarvis_settings", android.content.Context.MODE_PRIVATE)
                                    .edit().putString("language", language).apply()
                                languageMenuOpen = false
                                status = "Language set to $language."
                            }.padding(vertical = 9.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { languageMenuOpen = false }) { Text("Close") } }
        )
    }

    if (searchOpen) {
        AlertDialog(
            onDismissRequest = { searchOpen = false },
            title = { Text("Search chats") },
            text = {
                Column {
                    OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true,
                        label = { Text("Search this conversation") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    val found = messages.count { it.text.contains(searchQuery, ignoreCase = true) }
                    Text(if (searchQuery.isBlank()) "Type to search messages in this chat." else "$found matching message(s)", color = MutedText, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text("Done") } }
        )
    }

    if (phoneControlHelp) {
        AlertDialog(
            onDismissRequest = { phoneControlHelp = false },
            title = { Text("Phone Control") },
            text = {
                Column {
                    Text("Try these direct commands:", color = MutedText, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("• Go back\n• Go home\n• Open settings\n• Open Wi-Fi settings\n• Open Bluetooth settings\n• Open display settings\n• Open sound settings", color = MainText, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Jarvis only performs the action you explicitly request. Android controls permissions and sensitive settings.", color = MutedText, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { phoneControlHelp = false }) { Text("Done") } }
        )
    }

    if (memoryOpen) {
        val savedMemories = JarvisMemory.load(context)
        AlertDialog(
            onDismissRequest = { memoryOpen = false },
            title = { Text("Jarvis Memory") },
            text = {
                Column {
                    Text("Memories are stored locally on this device. Tell Jarvis: Remember that ...", color = MutedText, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    if (savedMemories.isEmpty()) Text("No saved memories yet.", color = MainText)
                    else savedMemories.forEach { item ->
                        Text("• $item", color = MainText, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { memoryOpen = false }) { Text("Done") } },
            dismissButton = {
                TextButton(onClick = {
                    JarvisMemory.clear(context)
                    memoryOpen = false
                    status = "Memory cleared."
                }) { Text("Clear memory") }
            }
        )
    }

    if (settingsOpen) {
        AlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text("Gemini API Settings") },
            text = {
                Column {
                    Text("Paste your Google AI Studio API key. It is saved only in this app's private storage on this device.", fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = keyDraft, onValueChange = { keyDraft = it }, label = { Text("Gemini API key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("Do not share your key. A public app should use a protected backend.", fontSize = 11.sp, color = MutedText)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    saveApiKey(keyDraft)
                    settingsOpen = false
                    status = if (keyDraft.isBlank()) "API key removed." else "API key saved on this device."
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { settingsOpen = false }) { Text("Cancel") } }
        )
    }

    LaunchedEffect(activeChatId, messages.size, messages.lastOrNull()?.text) {
        if (messages.isNotEmpty()) {
            val title = messages.firstOrNull { it.fromUser }?.text?.take(42)?.ifBlank { "New chat" } ?: "New chat"
            val updated = ChatSession(activeChatId, title, System.currentTimeMillis(), messages.toList())
            val existingIndex = sessions.indexOfFirst { it.id == activeChatId }
            if (existingIndex >= 0) sessions[existingIndex] = updated else sessions.add(0, updated)
            ChatStorage.save(context, sessions.toList())
        }
    }

    DisposableEffect(liveSession) { onDispose { liveSession?.stop() } }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = AppBackground) {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("☰", color = MainText, fontSize = 24.sp,
                    modifier = Modifier.clickable { drawerOpen = true }.padding(8.dp))
                Spacer(Modifier.weight(1f))
                Box {
                    Text("⋮", color = MainText, fontSize = 27.sp,
                        modifier = Modifier.clickable { menuExpanded = true }.padding(horizontal = 10.dp, vertical = 6.dp))
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }, modifier = Modifier.background(Color.White)) {
                        DropdownMenuItem(text = { Text("New chat", color = MainText) }, onClick = { startNewChat(); menuExpanded = false })
                        DropdownMenuItem(text = { Text("Search chats", color = MainText) }, onClick = { searchOpen = true; menuExpanded = false })
                        DropdownMenuItem(text = { Text("Chat history", color = MainText) }, onClick = { drawerOpen = true; menuExpanded = false })
                        DropdownMenuItem(text = { Text("Memory", color = MainText) }, onClick = { memoryOpen = true; menuExpanded = false })
                        DropdownMenuItem(text = { Text("Phone Control", color = MainText) }, onClick = { phoneControlHelp = true; menuExpanded = false })
                        DropdownMenuItem(text = { Text(if (liveVoiceOn) "Stop voice chat" else "Voice chat", color = MainText) }, onClick = { toggleLiveVoice(); menuExpanded = false })
                        DropdownMenuItem(text = { Text("Language: $selectedLanguage", color = MainText) }, onClick = { menuExpanded = false; languageMenuOpen = true })
                        DropdownMenuItem(text = { Text("Settings", color = MainText) }, onClick = { keyDraft = apiKey(); settingsOpen = true; menuExpanded = false })
                        DropdownMenuItem(text = { Text(if (voiceMode) "Voice replies: On" else "Voice replies: Off", color = MainText) }, onClick = { voiceMode = !voiceMode; if (!voiceMode) stopSpeaking(); menuExpanded = false })
                    }
                }
            }

            if (messages.isEmpty()) {
                WelcomeContent(onSuggestionClick = { input = it }, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 20.dp, bottom = 20.dp)
                ) { items(messages) { message ->
                    MessageBubble(message = message)
                } }
            }

            if (isLoading || isListening || status.isNotBlank()) {
                Text(
                    text = when { liveVoiceOn -> "● Voice chat active • Speak naturally"; isListening -> "● Listening…"; isLoading -> "✦ Jarvis is thinking…"; else -> status },
                    color = if (liveVoiceOn) Color(0xFF1677FF) else if (isListening) Color(0xFF1677FF) else MutedText,
                    fontSize = 12.sp, fontWeight = if (liveVoiceOn) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth().padding(start = 22.dp, bottom = 7.dp)
                )
            }

            Composer(
                value = input,
                onValueChange = { input = it },
                enabled = !isLoading,
                onSend = { submitMessage(input) },
                onMic = { startVoiceInput() },
                liveVoiceOn = liveVoiceOn,
                onLiveVoiceToggle = { toggleLiveVoice() }
            )
            Text("Jarvis can make mistakes. Check important information.", color = Color(0xFF858585), fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp, start = 12.dp, end = 12.dp))
        }
        if (drawerOpen) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0x99000000)).clickable { drawerOpen = false })
            Column(modifier = Modifier.fillMaxHeight().width(304.dp).background(Color(0xFF171717)).padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Jarvis", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("×", color = Color.White, fontSize = 26.sp, modifier = Modifier.clickable { drawerOpen = false })
                }
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF303134), RoundedCornerShape(14.dp)).clickable { startNewChat() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("＋   New chat", color = Color.White, fontSize = 15.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Recent chats", color = Color(0xFFBDBDBD), fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(sessions.sortedByDescending { it.updatedAt }) { chat ->
                        Row(modifier = Modifier.fillMaxWidth().background(if (chat.id == activeChatId) Color(0xFF3C4043) else Color.Transparent, RoundedCornerShape(10.dp)).clickable { openSavedChat(chat) }.padding(horizontal = 10.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(chat.title, color = Color.White, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                            Text("×", color = Color(0xFFBDBDBD), modifier = Modifier.clickable {
                                sessions.removeAll { it.id == chat.id }
                                ChatStorage.save(context, sessions.toList())
                                if (activeChatId == chat.id) startNewChat()
                            }.padding(start = 10.dp))
                        }
                    }
                }
                Text("Chats are stored on this device", color = Color(0xFFBDBDBD), fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
        }
    }
}

@Composable
private fun WelcomeContent(onSuggestionClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(modifier = Modifier.size(62.dp).background(Color(0xFFF1F3F5), CircleShape), contentAlignment = Alignment.Center) {
            Text("✦", color = Color(0xFF202124), fontSize = 34.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text("What can I help with?", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(9.dp))
        Text("Chat with Jarvis or tap the microphone to talk.", color = MutedText, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        SuggestionCard("✧  Explain something", "Get a simple explanation") { onSuggestionClick("Explain a topic in simple words") }
        Spacer(Modifier.height(10.dp))
        SuggestionCard("⌘  Help me write", "Create a message or an idea") { onSuggestionClick("Help me write a message") }
        Spacer(Modifier.height(10.dp))
        SuggestionCard("⌁  Brainstorm ideas", "Explore a project with me") { onSuggestionClick("Help me brainstorm project ideas") }
    }
}

@Composable
private fun SuggestionCard(title: String, subtitle: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).border(1.dp, Color(0xFFE7E9ED), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
    ) {
        Text(
            text = message.text,
            color = MainText,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            modifier = Modifier
                .fillMaxWidth(if (message.fromUser) 0.86f else 1f)
                .background(
                    if (message.fromUser) Color(0xFFF1F3F5) else Color.Transparent,
                    RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onSend: () -> Unit,
    onMic: () -> Unit,
    liveVoiceOn: Boolean,
    onLiveVoiceToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .background(Color(0xFFFFFFFF), RoundedCornerShape(28.dp))
            .border(1.dp, Color(0xFFE3E6EA), RoundedCornerShape(28.dp))
            .padding(start = 18.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.weight(1f).padding(vertical = 9.dp),
            textStyle = TextStyle(color = MainText, fontSize = 16.sp),
            minLines = 1,
            maxLines = 5,
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) Text("Ask anything", color = MutedText, fontSize = 16.sp)
                    innerTextField()
                }
            }
        )
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(Color(0xFFF1F3F5), CircleShape)
                .border(1.dp, Color(0xFFE6E9ED), CircleShape)
                .clickable(onClick = onMic),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = "Voice input",
                tint = Color(0xFF303134),
                modifier = Modifier.size(23.dp)
            )
        }
        Spacer(Modifier.width(7.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(if (liveVoiceOn) Color(0xFFE8F0FE) else Color(0xFF202124), CircleShape)
                .clickable(onClick = onLiveVoiceToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (liveVoiceOn) Icons.Filled.Stop else Icons.Filled.Headphones,
                contentDescription = if (liveVoiceOn) "Stop voice chat" else "Start voice chat",
                tint = if (liveVoiceOn) Color(0xFF1769D2) else Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(7.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(Color(0xFF202124), CircleShape)
                .clickable(enabled = enabled && value.isNotBlank(), onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = "Send message",
                tint = Color.White,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}