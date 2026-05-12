package com.medai.assist.ui.chat

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.medai.assist.R
import com.medai.assist.ml.AiApiService
import com.medai.assist.ui.components.MedAIBottomNavBar
import kotlinx.coroutines.launch

private enum class Sender { USER, BOT }

private data class ChatMessage(
    val id: String,
    val text: String,
    val sender: Sender,
    val timestamp: String = ""
)

private val QUICK_QUESTIONS = listOf(
    "Что такое диабет?",
    "Как лечить лихорадку?",
    "Когда идти к врачу?",
    "Причины головной боли?",
    "Первая помощь при ожогах?",
    "Признаки сердечного приступа?"
)

private val aiApiService = AiApiService()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicalChatScreen(
    navController: NavHostController,
    doctorName: String? = null,
    doctorImage: String? = null
) {
    val context = LocalContext.current
    val initialMessages = listOf(
        ChatMessage(
            id = "0",
            text = "Здравствуйте! 👋 Я MedAI, ваш интеллектуальный помощник по здоровью. Вы подключены к ${doctorName ?: "нашему специалисту"}. Чем мы можем помочь вам сегодня?",
            sender = Sender.BOT,
            timestamp = "Сейчас"
        )
    )

    var messages by remember { mutableStateOf(initialMessages) }
    var inputText by remember { mutableStateOf("") }
    var isBotTyping by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val chatHistory = remember { mutableListOf<Pair<String, String>>() }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val trimmed = text.trim()
        val userMsg = ChatMessage(
            id = System.currentTimeMillis().toString(),
            text = trimmed,
            sender = Sender.USER,
            timestamp = "Сейчас"
        )
        messages = messages + userMsg
        inputText = ""
        isBotTyping = true

        coroutineScope.launch {
            val reply = aiApiService.answerMedicalChat(trimmed, chatHistory.toList())
            chatHistory.add(Pair("user", trimmed))
            chatHistory.add(Pair("assistant", reply))
            val botMsg = ChatMessage(
                id = (System.currentTimeMillis() + 1).toString(),
                text = reply,
                sender = Sender.BOT,
                timestamp = "Сейчас"
            )
            messages = messages + botMsg
            isBotTyping = false
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1565C0)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (doctorImage != null) {
                                AsyncImage(
                                    model = doctorImage.toIntOrNull() ?: doctorImage,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                val bmp = remember {
                                    BitmapFactory.decodeResource(context.resources, R.drawable.d2)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                doctorName ?: "МедПомощник",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isBotTyping) "Печатает..." else "В сети",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBotTyping) Color(0xFFFFC107) else Color(0xFF4CAF50)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { messages = initialMessages }) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Очистить чат")
                    }
                }
            )
        },
        bottomBar = { MedAIBottomNavBar(navController) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Quick questions
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(QUICK_QUESTIONS) { question ->
                    SuggestionChip(
                        onClick = { sendMessage(question) },
                        label = { Text(question, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            HorizontalDivider()

            // Messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    ChatBubble(message = message, doctorImage = doctorImage)
                }
                if (isBotTyping) {
                    item {
                        TypingIndicator(doctorImage = doctorImage)
                    }
                }
            }

            // Input field
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Задайте вопрос о здоровье...") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendMessage(inputText) })
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = { sendMessage(inputText) },
                    enabled = inputText.isNotBlank() && !isBotTyping,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1565C0)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Отправить", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage, doctorImage: String? = null) {
    val isUser = message.sender == Sender.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1565C0)),
                contentAlignment = Alignment.Center
            ) {
                if (doctorImage != null) {
                    AsyncImage(
                        model = doctorImage.toIntOrNull() ?: doctorImage,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    val ctx = LocalContext.current
                    val bmp = remember {
                        BitmapFactory.decodeResource(ctx.resources, R.drawable.d2)
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(
                    if (isUser) Color(0xFF1565C0)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }

        if (isUser) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TypingIndicator(doctorImage: String? = null) {
    Row(verticalAlignment = Alignment.Bottom) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0xFF1565C0)),
            contentAlignment = Alignment.Center
        ) {
            if (doctorImage != null) {
                AsyncImage(
                    model = doctorImage.toIntOrNull() ?: doctorImage,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                val ctx = LocalContext.current
                val bmp = remember {
                    BitmapFactory.decodeResource(ctx.resources, R.drawable.d2)
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}
