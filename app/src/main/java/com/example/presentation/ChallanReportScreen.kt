package com.example.presentation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.Challan
import com.example.ui.theme.*
import com.example.viewmodel.LawViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallanReportScreen(viewModel: LawViewModel) {
    val context = LocalContext.current
    val savedChallans by viewModel.savedChallans.collectAsState()
    var selectedChallan by remember { mutableStateOf<Challan?>(null) }

    // Storage Picker for Challan Images
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        viewModel.analyzeChallanImage(bitmap)
                    }
                }
            } catch (e: Exception) {
                Log.e("ChallanScreen", "Failed to load challan image", e)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Challan Image Analyzer", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface),
                actions = {
                    if (selectedChallan != null) {
                        IconButton(onClick = { selectedChallan = null }) {
                            Icon(imageVector = Icons.Filled.Share, contentDescription = "Close detailed view", tint = LegalAccent)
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
            val activeChallan = selectedChallan ?: viewModel.latestChallanResult

            if (viewModel.isChallanAnalyzing) {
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
                        CircularProgressIndicator(color = FineWarning, modifier = Modifier.size(50.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Analyzing Challan Structure...",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Extracting vehicle plates, violation offenses, and running OCR fine analysis to set local WorkManager notifications.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                        )
                    }
                }
            } else if (activeChallan != null) {
                // Challan Scan Report Display (Individual Ticket analysis)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (selectedChallan != null) {
                                selectedChallan = null
                            } else {
                                viewModel.latestChallanResult = null
                            }
                        }) {
                            Icon(imageVector = Icons.Filled.Share, contentDescription = "Exit detailed view", tint = TextMuted)
                        }
                        Text(
                            text = "Challan AI Report",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.deleteChallan(activeChallan.id) }) {
                            Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete Challan", tint = FineAlert)
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item {
                            // Ticket visual metadata card
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, FineWarning.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (activeChallan.imageUrl != null) {
                                        val file = File(activeChallan.imageUrl)
                                        if (file.exists()) {
                                            Image(
                                                painter = rememberAsyncImagePainter(file),
                                                contentDescription = "Scan snap thumbnail",
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(DarkSurface),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(DarkSurface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(imageVector = Icons.Filled.Share, contentDescription = "Receipt icon", tint = TextMuted)
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeChallan.violationType,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Plate: ${activeChallan.vehicleNumber}",
                                            fontSize = 12.sp,
                                            color = LegalAccent,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                        Text(
                                            text = "Amount Due: ₹${activeChallan.fineAmount}",
                                            fontSize = 13.sp,
                                            color = FineAlert,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            // Due details
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(imageVector = Icons.Filled.Star, contentDescription = "Alarm clock icon", tint = FineWarning)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Automatic Alarms & Reminders", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = FineWarning)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Due Date: ${activeChallan.dueDate}\n" +
                                               "WorkManager has pre-scheduled notifications for:\n" +
                                               "- 3 Days Before due date\n" +
                                               "- 1 Day Before due date\n" +
                                               "- On the Due date of payment",
                                        fontSize = 12.sp,
                                        color = TextPrimary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }

                        item {
                            AnalysisSectionCard(
                                title = "⚖️ AI Vehicle Offense Breakdown",
                                body = activeChallan.offenseExplanation,
                                color = LegalPrimary
                            )
                        }

                        item {
                            AnalysisSectionCard(
                                title = "🏁 Steps to Dispute or Pay Info",
                                body = activeChallan.nextSteps,
                                color = SuccessGreen
                            )
                        }
                    }
                }
            } else {
                // Upload ticket or display existing list
                Card(
                    onClick = { pickerLauncher.launch("image/*") },
                    colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .border(1.dp, FineWarning.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                        .testTag("upload_challan_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Challan slip upload icon",
                            tint = FineWarning,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Import Traffic Challan Image",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Upload traffic receipts, e-challan screenshot, or police notices to extract fines & due alarms.",
                            fontSize = 11.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { pickerLauncher.launch("image/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = FineWarning),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("SELECT CHALLAN SNAP", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkBackground)
                        }
                    }
                }

                // Saved Challans list
                Text(
                    text = "Saved Challans Ledger (${savedChallans.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMuted
                )

                if (savedChallans.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No saved challans found. Upload a ticket above to configure automatic notifications.",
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
                        items(savedChallans) { item ->
                            Card(
                                onClick = { selectedChallan = item },
                                colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (item.isPaid) SuccessGreen.copy(alpha = 0.2f) else FineAlert.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (item.isPaid) SuccessGreen.copy(alpha = 0.12f) else FineAlert.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (item.isPaid) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                            contentDescription = "Offense Category icon",
                                            tint = if (item.isPaid) SuccessGreen else FineAlert
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.violationType,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Vehicle: ${item.vehicleNumber} | Due: ${item.dueDate}",
                                            fontSize = 11.sp,
                                            color = TextMuted,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                        Text(
                                            text = "₹${item.fineAmount}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (item.isPaid) SuccessGreen else FineAlert,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }

                                    IconButton(onClick = { viewModel.deleteChallan(item.id) }) {
                                        Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete challan item", tint = TextMuted.copy(alpha = 0.4f))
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
