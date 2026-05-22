package com.example.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PdfAnalysis
import com.example.ui.theme.*
import com.example.viewmodel.LawViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfDocumentScreen(viewModel: LawViewModel) {
    val context = LocalContext.current
    val savedAnalyses by viewModel.savedPdfAnalyses.collectAsState()
    var selectedAnalysis by remember { mutableStateOf<PdfAnalysis?>(null) }

    // System Picker launcher for documents (PDFs)
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.analyzeContractPdf(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF Legal Analyzer", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface),
                actions = {
                    if (selectedAnalysis != null) {
                        IconButton(onClick = { selectedAnalysis = null }) {
                            Icon(imageVector = Icons.Filled.Share, contentDescription = "Back to list", tint = LegalAccent)
                        }
                    }
                }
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
            val activeAnalysis = selectedAnalysis ?: viewModel.latestAnalysisResult

            if (viewModel.isAnalysisLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = LegalPrimary, modifier = Modifier.size(50.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Analyzing Document Structure...",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Gemini Legal Vision AI is reading, running OCR, and extracting clauses. This may take up to 30 seconds for complex documents.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                        )
                    }
                }
            } else if (activeAnalysis != null) {
                // Analysis Details Display (Detailed document layout)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { 
                            if (selectedAnalysis != null) {
                                selectedAnalysis = null
                            } else {
                                viewModel.latestAnalysisResult = null
                            }
                        }) {
                            Icon(imageVector = Icons.Filled.Share, contentDescription = "Exit view", tint = TextMuted)
                        }
                        Text(
                            text = activeAnalysis.fileName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item {
                            AnalysisSectionCard(
                                title = "📄 Document Summary / Parties",
                                body = activeAnalysis.summary,
                                color = LegalPrimary
                            )
                        }

                        item {
                            AnalysisSectionCard(
                                title = "🔒 Core Clauses & Key Terms",
                                body = activeAnalysis.keyClauses,
                                color = LegalAccent
                            )
                        }

                        item {
                            AnalysisSectionCard(
                                title = "🚨 Potential Risks & Hidden Conditions",
                                body = activeAnalysis.risks,
                                color = FineAlert
                            )
                        }

                        item {
                            AnalysisSectionCard(
                                title = "📅 Important Deadlines & Actions",
                                body = activeAnalysis.importantDeadlines,
                                color = FineWarning
                            )
                        }

                        item {
                            AnalysisSectionCard(
                                title = "🔍 Full Legal Explanation",
                                body = activeAnalysis.simpleExplanation,
                                color = TextMuted
                            )
                        }
                    }
                }
            } else {
                // Upload Card & Archives
                Card(
                    onClick = { pickerLauncher.launch("application/pdf") },
                    colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .border(1.dp, LegalPrimary.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                        .testTag("upload_pdf_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "PDF upload file icon",
                            tint = LegalPrimary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Analyze Legal Document PDF",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Supports Rental Agreements, FIRs, Court Notices, Traffic Tickets and Employment Contracts.",
                            fontSize = 11.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { pickerLauncher.launch("application/pdf") },
                            colors = ButtonDefaults.buttonColors(containerColor = LegalPrimary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("SELECT PDF FILE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                // Archives List
                Text(
                    text = "Analyzed Contracts Portfolio (${savedAnalyses.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMuted
                )

                if (savedAnalyses.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No analyzed documents in archive. Select a file above to initiate contract OCR reviews.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(savedAnalyses) { item ->
                            Card(
                                onClick = { selectedAnalysis = item },
                                colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, DarkSurface, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = "Document summary file",
                                        tint = LegalAccent,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.fileName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = item.summary.take(80) + "...",
                                            fontSize = 11.sp,
                                            color = TextMuted,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalysisSectionCard(title: String, body: String, color: Color) {
    val cleanedBody = remember(body) {
        com.example.utils.TextFormatter.formatAsCleanPoints(body)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkCardBg),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DarkSurface, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = cleanedBody,
                fontSize = 13.sp,
                color = TextPrimary,
                lineHeight = 20.sp,
                textAlign = TextAlign.Justify
            )
        }
    }
}
