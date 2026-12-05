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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

private val AppBackground = Color(0xFF212121)
private val Panel = Color(0xFF2F2F2F)
private val PanelLight = Color(0xFF3A3A3A)
private val MainText = Color(0xFFF4F4F4)
private val MutedText = Color(0xFFAAAAAA)
private val Accent = Color(0xFFB7E4D2)

private data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                JarvisChatScreen()
            }
        }
    }
}

@Composable
private fun JarvisChatScreen() {
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var input by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = AppBackground) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ChatGPT-inspired compact top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    Text(
                        text = "☰",
                        color = MainText,
                        fontSize = 24.sp,
                        modifier = Modifier
                            .clickable { menuExpanded = true }
                            .padding(8.dp)
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Panel)
                    ) {
                        DropdownMenuItem(
                            text = { Text("New chat", color = MainText) },
                            onClick = {
                                messages.clear()
                                input = ""
                                menuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("About Jarvis", color = MainText) },
                            onClick = { menuExpanded = false }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Jarvis",
                        color = MainText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("⌄", color = MutedText, fontSize = 18.sp)
                }

                Text(
                    text = "✎",
                    color = MainText,
                    fontSize = 23.sp,
                    modifier = Modifier
                        .clickable {
                            messages.clear()
                            input = ""
                        }
                        .padding(8.dp)
                )
            }

            if (messages.isEmpty()) {
                WelcomeContent(
                    onSuggestionClick = { input = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = 22.dp,
                        bottom = 20.dp
                    )
                ) {
                    items(messages) { message ->
                        MessageBubble(message)
                    }
                }
            }

            Composer(
                value = input,
                onValueChange = { input = it },
                onSend = {
                    val clean = input.trim()
                    if (clean.isNotEmpty()) {
                        messages.add(ChatMessage(clean, true))
                        messages.add(
                            ChatMessage(
                                "Jarvis ka AI abhi connect nahi hua hai. Filhaal ye chat interface preview hai.",
                                false
                            )
                        )
                        input = ""
                    }
                }
            )

            Text(
                text = "Jarvis can make mistakes. Check important information.",
                color = Color(0xFF858585),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp, start = 12.dp, end = 12.dp)
            )
        }
    }
}

@Composable
private fun WelcomeContent(
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .background(Color(0xFF343F3A), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("✦", color = Accent, fontSize = 31.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "What can I help with?",
            color = MainText,
            fontSize = 25.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Ask Jarvis anything. Your AI assistant starts here.",
            color = MutedText,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        SuggestionCard("✧  Explain something", "Explain a topic in simple words") {
            onSuggestionClick("Explain a topic in simple words")
        }
        Spacer(Modifier.height(10.dp))
        SuggestionCard("⌘  Help me write", "Draft a message or an idea") {
            onSuggestionClick("Help me write a message")
        }
        Spacer(Modifier.height(10.dp))
        SuggestionCard("⌁  Brainstorm ideas", "Think through a project with me") {
            onSuggestionClick("Help me brainstorm project ideas")
        }
    }
}

@Composable
private fun SuggestionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 13.dp),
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        if (!message.fromUser) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp, end = 9.dp)
                    .size(30.dp)
                    .background(Color(0xFF343F3A), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("✦", color = Accent, fontSize = 17.sp)
            }
        }
        Text(
            text = message.text,
            color = MainText,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            modifier = Modifier
                .widthInCompat()
                .background(
                    if (message.fromUser) PanelLight else Color.Transparent,
                    RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 15.dp, vertical = 12.dp)
        )
    }
}

private fun Modifier.widthInCompat(): Modifier = this.then(
    Modifier.fillMaxWidth(0.88f)
)

@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .background(Panel, RoundedCornerShape(26.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            textStyle = TextStyle(color = MainText, fontSize = 16.sp),
            minLines = 1,
            maxLines = 5,
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) {
                        Text("Message Jarvis", color = MutedText, fontSize = 16.sp)
                    }
                    innerTextField()
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "+",
                    color = MutedText,
                    fontSize = 25.sp,
                    modifier = Modifier
                        .clickable { }
                        .padding(end = 15.dp)
                )
                Text("Tools", color = MutedText, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "♫",
                    color = MutedText,
                    fontSize = 21.sp,
                    modifier = Modifier.padding(end = 15.dp)
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            if (value.isNotBlank()) Accent else PanelLight,
                            CircleShape
                        )
                        .clickable(onClick = onSend),
                    contentAlignment = Alignment.Center
                ) {
                    Text("↑", color = Color(0xFF202020), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
