package com.example.presentation

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.theme.*
import com.example.viewmodel.LawViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatBotScreen(viewModel: LawViewModel) {
    val messages by viewModel.chatMessages.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Trigger scroll on new message arrival
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Legal AI Assistant", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary)
                        Text("Trained on Indian Constitution & Acts", fontSize = 12.sp, color = LegalAccent)
                    }
                },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearChatMessages() }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Clear History",
                                tint = FineAlert
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(DarkBackground)
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "LAW.AI Chatbot",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Ask questions, understand articles, find legal definitions, draft queries, or get FIR process guidance instantly.",
                            fontSize = 13.sp,
                            color = TextMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Quick Prompts list
                        Text(
                            text = "Example Queries:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LegalAccent,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        val prompts = listOf(
                            "Can police check my phone?",
                            "What are tenant rights in Bangalore?",
                            "How to file FIR for cyber fraud?",
                            "What is Article 21 of the Constitution?"
                        )

                        prompts.forEach { query ->
                            Card(
                                onClick = { viewModel.chatInput = query },
                                colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .border(1.dp, DarkSurface, RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = query,
                                        fontSize = 12.sp,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(messages) { message ->
                        ChatBubbleRow(message)
                    }

                    if (viewModel.isChatSending) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.CenterStart) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = LegalAccent,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("AI is generating response...", fontSize = 12.sp, color = TextMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Input field & Disclaimer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkSurface)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = viewModel.chatInput,
                        onValueChange = { viewModel.chatInput = it },
                        placeholder = { Text("Ask legal Qs...", fontSize = 14.sp, color = TextMuted) },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LegalPrimary,
                            unfocusedBorderColor = DarkCardBg,
                            focusedContainerColor = DarkCardBg,
                            unfocusedContainerColor = DarkCardBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field"),
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = { viewModel.sendChatMessage() },
                        enabled = viewModel.chatInput.isNotBlank() && !viewModel.isChatSending,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (viewModel.chatInput.isNotBlank() && !viewModel.isChatSending) LegalPrimary else DarkCardBg)
                            .testTag("send_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (viewModel.chatInput.isNotBlank() && !viewModel.isChatSending) Color.White else TextMuted
                        )
                    }
                }

                Text(
                    text = "Disclaimer: LAW.AI is an AI assistant, not an authorized attorney representation. Cites are generated.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ChatBubbleRow(message: ChatMessage) {
    val alignment = if (message.isUser) Alignment.End else Alignment.Start
    val containerColor = if (message.isUser) LegalPrimary else DarkCardBg
    val contentColor = TextPrimary
    val bubbleShape = if (message.isUser) {
        RoundedCornerShape(16.dp, 16.dp, 2.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 2.dp)
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            horizontalAlignment = alignment,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = containerColor),
                shape = bubbleShape,
                modifier = Modifier.border(
                    width = 1.dp,
                    color = if (message.isUser) LegalPrimary else DarkSurface,
                    shape = bubbleShape
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val displayedText = remember(message.messageText) {
                        if (message.isUser) {
                            message.messageText
                        } else {
                            com.example.utils.TextFormatter.formatAsCleanPoints(message.messageText)
                        }
                    }
                    Text(
                        text = displayedText,
                        fontSize = 14.sp,
                        color = contentColor,
                        lineHeight = 20.sp
                    )
                }
            }
            Text(
                text = if (message.isUser) "You" else "LAW.AI",
                fontSize = 10.sp,
                color = TextMuted,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
            )
        }
    }
}
