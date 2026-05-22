package com.example.presentation

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.*
import com.example.viewmodel.LawViewModel

enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    CHATBOT("Chatbot", Icons.Filled.Send),
    FIND_LAW("Find Law", Icons.Filled.Search),
    PDF_ANALYZER("PDF Legal", Icons.Filled.Info),
    CHALLANS("Challans", Icons.Filled.ShoppingCart)
}

@Composable
fun MainAppContainer(
    viewModel: LawViewModel = viewModel()
) {
    if (!viewModel.isDisclaimerAccepted) {
        DisclaimerSplashScreen(onAccept = { viewModel.acceptDisclaimer() })
    } else {
        AppDashboardScreen(viewModel = viewModel)
    }
}

@Composable
fun DisclaimerSplashScreen(onAccept: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DarkBackground, DarkSurface)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Law.AI Balance Scale Logo",
                tint = LegalPrimary,
                modifier = Modifier
                    .size(80.dp)
                    .padding(bottom = 16.dp)
            )

            Text(
                text = "LAW.AI",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                letterSpacing = 2.sp
            )

            Text(
                text = "AI Legal Assistant for Indian Law",
                fontSize = 14.sp,
                color = LegalAccent,
                modifier = Modifier.padding(top = 4.dp, bottom = 32.dp)
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LegalPrimary.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .padding(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "IMPORTANT LEGAL DISCLAIMER",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = FineWarning,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "LAW.AI is an AI-powered assistant designed to help locate relevant laws, extract vehicle details from e-challans, and summarize contracts.\n\n" +
                               "The generated summaries, references, and suggestions are for INFORMATIONAL ASSISTANCE purposes only and do NOT constitute professional legal advice. " +
                               "The AI can make mistakes. Always verify results with qualified legal experts or counsel prior to taking any actions, filing declarations, or making payments.",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = TextPrimary,
                        textAlign = TextAlign.Justify
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = LegalPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("accept_disclaimer_button")
            ) {
                Text(
                    text = "I ACCEPT & AGREE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun AppDashboardScreen(viewModel: LawViewModel) {
    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = DarkSurface,
                tonalElevation = 8.dp
            ) {
                AppTab.values().forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (selected) LegalAccent else TextMuted
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                fontSize = 11.sp,
                                color = if (selected) LegalAccent else TextMuted
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = LegalPrimary.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(innerPadding)
        ) {
            Crossfade(targetState = activeTab, label = "tab_fade") { tab ->
                when (tab) {
                    AppTab.HOME -> HomeDashboardContent(
                        viewModel = viewModel,
                        onTabRequest = { activeTab = it }
                    )
                    AppTab.CHATBOT -> ChatBotScreen(viewModel = viewModel)
                    AppTab.FIND_LAW -> LawFinderScreen(viewModel = viewModel)
                    AppTab.PDF_ANALYZER -> PdfDocumentScreen(viewModel = viewModel)
                    AppTab.CHALLANS -> ChallanReportScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardContent(
    viewModel: LawViewModel,
    onTabRequest: (AppTab) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // App header banner
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.List,
                        contentDescription = "Balance Scale",
                        tint = LegalPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "LAW.AI",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    text = "AI-Powered Legal Assistant for Indian Law",
                    fontSize = 14.sp,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // Quick Search Chat Field
        item {
            OutlinedTextField(
                value = viewModel.chatInput,
                onValueChange = { viewModel.chatInput = it },
                placeholder = { Text("Ask anything about Indian Law, e.g. Tenant rights...", color = TextMuted) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LegalPrimary,
                    unfocusedBorderColor = DarkSurface,
                    focusedLabelColor = LegalAccent,
                    unfocusedContainerColor = DarkSurface,
                    focusedContainerColor = DarkSurface
                ),
                trailingIcon = {
                    IconButton(onClick = {
                        if (viewModel.chatInput.isNotBlank()) {
                            viewModel.sendChatMessage()
                            onTabRequest(AppTab.CHATBOT)
                        }
                    }) {
                        Icon(imageVector = Icons.Filled.Send, contentDescription = "Send prompt", tint = LegalAccent)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_search_input")
            )
        }

        // Features grid
        item {
            Text(
                text = "Services",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FeatureButtonCard(
                    title = "AI Legal Chatbot",
                    description = "Interactive Q&A regarding Articles, IPC, BNS, Cyber and Family laws with instant cites.",
                    icon = Icons.Filled.Send,
                    iconColor = LegalPrimary,
                    onClick = { onTabRequest(AppTab.CHATBOT) }
                )

                FeatureButtonCard(
                    title = "Find Law / Section Finder",
                    description = "Search specific chapters, crimes, and acts of Indian Legal code.",
                    icon = Icons.Filled.Search,
                    iconColor = LegalPrimary,
                    onClick = { onTabRequest(AppTab.FIND_LAW) }
                )

                FeatureButtonCard(
                    title = "Upload PDF Legal Analyzer",
                    description = "Parse contracts, agreements, and notices. Extract key clauses, conditions, and risks.",
                    icon = Icons.Filled.Info,
                    iconColor = LegalPrimary,
                    onClick = { onTabRequest(AppTab.PDF_ANALYZER) }
                )

                FeatureButtonCard(
                    title = "Upload Challan / Ticket",
                    description = "OCR scan traffic tickets and parking receipts. Schedule secure payment reminders.",
                    icon = Icons.Filled.ShoppingCart,
                    iconColor = FineWarning,
                    onClick = { onTabRequest(AppTab.CHALLANS) }
                )
            }
        }

        // Warning advisory message
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = FineWarning.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, FineWarning.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .padding(top = 16.dp)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Filled.Warning, contentDescription = "Warning Info", tint = FineWarning)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Disclaimer: Information displayed is generated by AI and is not equivalent to certified legal support.",
                        fontSize = 12.sp,
                        color = TextMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
fun FeatureButtonCard(
    title: String,
    description: String,
    icon: ImageVector,
    iconColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DarkCardBg),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DarkSurface, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 4.dp),
                    lineHeight = 16.sp
                )
            }
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Forward arrow",
                tint = TextMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
