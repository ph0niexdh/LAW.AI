package com.example.presentation

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LawSection
import com.example.ui.theme.*
import com.example.viewmodel.LawViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LawFinderScreen(viewModel: LawViewModel) {
    val searchQuery by viewModel.lawSearchQuery.collectAsState()
    val sections by viewModel.lawSectionsState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Find Law / Section Finder", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(DarkBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Search field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setLawSearchQuery(it) },
                label = { Text("Search any law or section (e.g. 420, Cheating, Drunken driving)", color = TextMuted) },
                leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = "Search", tint = LegalAccent) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LegalPrimary,
                    unfocusedBorderColor = DarkSurface,
                    focusedLabelColor = LegalAccent,
                    focusedContainerColor = DarkSurface,
                    unfocusedContainerColor = DarkSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_law_input")
            )

            // Dynamic AI Search Action
            if (searchQuery.isNotBlank()) {
                Button(
                    onClick = { viewModel.searchLawViaAI() },
                    colors = ButtonDefaults.buttonColors(containerColor = LegalPrimary),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !viewModel.isSearchingAiLaw,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("ai_deep_search_button")
                ) {
                    if (viewModel.isSearchingAiLaw) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Searching AI Database...", fontSize = 13.sp)
                    } else {
                        Icon(imageVector = Icons.Filled.Info, contentDescription = "AI search", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Search AI Database for '$searchQuery'", fontSize = 13.sp)
                    }
                }
            }

            // AI results display
            if (viewModel.aiSearchResult.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LegalPrimary.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LegalPrimary.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.Info, contentDescription = "AI report symbol", tint = LegalAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI Legal Finder Report:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = LegalAccent)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = viewModel.aiSearchResult,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Section labels
            Text(
                text = if (searchQuery.isBlank()) "Standard Penal Code Index" else "Matching Law Sections (${sections.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextMuted
            )

            if (sections.isEmpty() && viewModel.aiSearchResult.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No local matches found. Tap the button above to request AI synthesis for '$searchQuery'.",
                        fontSize = 13.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(sections) { item ->
                        LawSectionCard(item)
                    }
                }
            }
        }
    }
}

@Composable
fun LawSectionCard(section: LawSection) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkCardBg),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DarkSurface, RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${section.actName} — Section ${section.sectionNumber}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = section.keyword.split(", ").firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "",
                        fontSize = 12.sp,
                        color = LegalAccent,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Expand info",
                        tint = TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = section.description,
                fontSize = 13.sp,
                color = TextMuted,
                lineHeight = 18.sp
            )

            // Expanded details
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Divider(color = DarkSurface, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = "⚠️ Punishments / Penalties:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = FineWarning
                    )
                    Text(
                        text = section.punishment,
                        fontSize = 12.sp,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                        lineHeight = 18.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BadgeTag(
                            text = if (section.isBailable) "Bailable" else "Non-Bailable",
                            containerColor = if (section.isBailable) SuccessGreen.copy(alpha = 0.12f) else FineAlert.copy(alpha = 0.12f),
                            textColor = if (section.isBailable) SuccessGreen else FineAlert
                        )

                        BadgeTag(
                            text = if (section.isCognizable) "Cognizable" else "Non-Cognizable",
                            containerColor = if (section.isCognizable) LegalPrimary.copy(alpha = 0.12f) else TextMuted.copy(alpha = 0.1f),
                            textColor = if (section.isCognizable) LegalAccent else TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BadgeTag(text: String, containerColor: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}
