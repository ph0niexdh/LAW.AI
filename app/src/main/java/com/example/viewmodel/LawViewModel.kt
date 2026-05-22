package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.Challan
import com.example.data.model.ChatMessage
import com.example.data.model.LawSection
import com.example.data.model.PdfAnalysis
import com.example.repository.LawRepository
import com.example.utils.PdfHelper
import com.example.utils.ReminderScheduler
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

class LawViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val database = AppDatabase.getDatabase(context, viewModelScope)
    private val repository = LawRepository(context, database)

    private val sharedPrefs = context.getSharedPreferences("law_ai_prefs", Context.MODE_PRIVATE)

    // --- Disclaimer state ---
    var isDisclaimerAccepted by mutableStateOf(false)
        private set

    init {
        isDisclaimerAccepted = sharedPrefs.getBoolean("disclaimer_accepted", false)
    }

    fun acceptDisclaimer() {
        sharedPrefs.edit().putBoolean("disclaimer_accepted", true).apply()
        isDisclaimerAccepted = true
    }

    // --- Chat bot state ---
    val chatMessages: StateFlow<List<ChatMessage>> = repository.getChatMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var chatInput by mutableStateOf("")
    var isChatSending by mutableStateOf(false)
        private set

    fun sendChatMessage() {
        val prompt = chatInput.trim()
        if (prompt.isEmpty() || isChatSending) return

        chatInput = ""
        viewModelScope.launch {
            repository.saveChatMessage(prompt, isUser = true)
            isChatSending = true
            
            try {
                val response = repository.askLegalChatbot(prompt)
                repository.saveChatMessage(response, isUser = false)
            } catch (e: Exception) {
                repository.saveChatMessage("Sorry, I encountered an issue: ${e.localizedMessage}. Please try again.", isUser = false)
            } finally {
                isChatSending = false
            }
        }
    }

    fun clearChatMessages() {
        viewModelScope.launch {
            repository.clearChatHistory()
        }
    }

    // --- Law section finder state ---
    private val _lawSearchQuery = MutableStateFlow("")
    val lawSearchQuery = _lawSearchQuery.asStateFlow()

    val lawSectionsState: StateFlow<List<LawSection>> = _lawSearchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) {
                repository.getAllLawSections()
            } else {
                repository.searchLawSections(query)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var selectedLawDetails by mutableStateOf<LawSection?>(null)
    var aiSearchResult by mutableStateOf("")
        private set
    var isSearchingAiLaw by mutableStateOf(false)
        private set

    fun setLawSearchQuery(query: String) {
        _lawSearchQuery.value = query
        // Clear AI specific output upon typing new query to avoid screen clutter
        if (aiSearchResult.isNotEmpty()) {
            aiSearchResult = ""
        }
    }

    fun searchLawViaAI() {
        val query = _lawSearchQuery.value.trim()
        if (query.isEmpty() || isSearchingAiLaw) return

        viewModelScope.launch {
            isSearchingAiLaw = true
            try {
                val result = repository.searchLawViaAI(query)
                aiSearchResult = result
            } catch (e: Exception) {
                aiSearchResult = "Failed to find sections via AI: ${e.localizedMessage}"
            } finally {
                isSearchingAiLaw = false
            }
        }
    }

    // --- PDF Legal analyzer state ---
    val savedPdfAnalyses: StateFlow<List<PdfAnalysis>> = repository.getAllPdfAnalyses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var isAnalysisLoading by mutableStateOf(false)
        private set
    var latestAnalysisResult by mutableStateOf<PdfAnalysis?>(null)

    fun analyzeContractPdf(uri: Uri) {
        if (isAnalysisLoading) return

        viewModelScope.launch {
            isAnalysisLoading = true
            try {
                val fileName = PdfHelper.getFileName(context, uri)
                val bitmaps = withContext(Dispatchers.IO) {
                    PdfHelper.renderPdfPages(context, uri, maxPages = 2) // renders first 2 pages (most key details)
                }

                if (bitmaps.isEmpty()) {
                    isAnalysisLoading = false
                    return@launch
                }

                val aiResult = repository.analyzePdfWithAI(fileName, bitmaps)

                // Clean-up and break results into separate sections
                val summary = extractSection(aiResult, "Document Title / Type of Agreement", "Summary", "1.")
                val keyClauses = extractSection(aiResult, "Key Clauses", "Core Terms", "3.")
                val risks = extractSection(aiResult, "Risks", "Penalties", "4.")
                val deadlines = extractSection(aiResult, "Deadlines", "Notice Periods", "5.")

                val analysis = PdfAnalysis(
                    fileName = fileName,
                    summary = summary.ifBlank { aiResult.take(300) + "..." },
                    keyClauses = keyClauses.ifBlank { aiResult },
                    risks = risks.ifBlank { "Please review full details below." },
                    importantDeadlines = deadlines.ifBlank { "Refer to contract details." },
                    simpleExplanation = aiResult
                )

                repository.savePdfAnalysis(analysis)
                latestAnalysisResult = analysis
            } catch (e: Exception) {
                Log.e("LawViewModel", "Error analyzing PDF file", e)
            } finally {
                isAnalysisLoading = false
            }
        }
    }

    // Helper extract utility
    private fun extractSection(text: String, vararg keywords: String): String {
        for (keyword in keywords) {
            val idx = text.indexOf(keyword, ignoreCase = true)
            if (idx != -1) {
                val substring = text.substring(idx + keyword.length)
                val lineBreak = substring.indexOf("\n\n")
                return if (lineBreak != -1) {
                    substring.substring(0, lineBreak).trim()
                } else {
                    substring.take(300).trim()
                }
            }
        }
        return ""
    }

    // --- Challan / Ticket analyser state ---
    val savedChallans: StateFlow<List<Challan>> = repository.getAllChallans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var isChallanAnalyzing by mutableStateOf(false)
        private set
    var latestChallanResult by mutableStateOf<Challan?>(null)

    fun analyzeChallanImage(bitmap: Bitmap) {
        if (isChallanAnalyzing) return

        viewModelScope.launch {
            isChallanAnalyzing = true
            try {
                // Save image locally
                val imageFile = File(context.cacheDir, "challan_${System.currentTimeMillis()}.jpg")
                withContext(Dispatchers.IO) {
                    FileOutputStream(imageFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    }
                }
                val localPath = imageFile.absolutePath

                // 1. Run local ML Kit Text Recognition for robust OCR base
                val image = InputImage.fromBitmap(bitmap, 0)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val ocrText = visionText.text
                        Log.d("LawViewModel", "ML Kit OCR recognized: $ocrText")

                        // 2. Query Gemini with the visual context and local text together
                        viewModelScope.launch {
                            val aiReport = repository.analyzeChallanImageWithAI(bitmap, ocrText)
                            
                            // Parse JSON_FIELDS from report if present
                            var vehicle = "N/A"
                            var fine = 0.0
                            var violation = "Traffic Violation"
                            var dueDate = "YYYY-MM-DD"

                            try {
                                val jsonBlockStart = aiReport.indexOf("```json")
                                if (jsonBlockStart != -1) {
                                    val blockContent = aiReport.substring(jsonBlockStart + 7)
                                    val jsonBlockEnd = blockContent.indexOf("```")
                                    val jsonString = if (jsonBlockEnd != -1) {
                                        blockContent.substring(0, jsonBlockEnd).trim()
                                    } else {
                                        blockContent.trim()
                                    }
                                    
                                    val json = JSONObject(jsonString)
                                    vehicle = json.optString("vehicle", "N/A")
                                    fine = json.optDouble("fine", 0.0)
                                    violation = json.optString("violation", "Traffic Violation")
                                    dueDate = json.optString("dueDate", "")
                                    
                                    if (dueDate.isBlank()) {
                                        // Auto-generate a dummy active due date (e.g. 15 days from now) if empty
                                        val cal = java.util.Calendar.getInstance()
                                        cal.add(java.util.Calendar.DAY_OF_YEAR, 15)
                                        dueDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(cal.time)
                                    }
                                }
                            } catch (je: Exception) {
                                Log.e("LawViewModel", "Failed to parse json fields from challan report", je)
                                // Handle fallback regex match on ocr text
                                val lines = ocrText.lines()
                                for (line in lines) {
                                    if (line.contains("fine", ignoreCase = true) || line.contains("amt", ignoreCase = true)) {
                                        fine = line.filter { it.isDigit() }.toDoubleOrNull() ?: 0.0
                                    }
                                    if (line.contains("vehicle", ignoreCase = true) || line.contains("reg", ignoreCase = true)) {
                                        vehicle = line.substringAfter(":").trim()
                                    }
                                }
                            }

                            if (dueDate.isBlank() || dueDate == "YYYY-MM-DD") {
                                val cal = java.util.Calendar.getInstance()
                                cal.add(java.util.Calendar.DAY_OF_YEAR, 14)
                                dueDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(cal.time)
                            }

                            // Build final model
                            val challanId = UUID.randomUUID().toString()
                            val challan = Challan(
                                id = challanId,
                                vehicleNumber = vehicle,
                                fineAmount = fine,
                                violationType = violation,
                                dueDate = dueDate,
                                imageUrl = localPath,
                                offenseExplanation = aiReport,
                                relevantLaw = "Motor Vehicles Act Section (Details in report)",
                                penalties = "Fine amount: ₹$fine. Higher fees on delayed payment.",
                                nextSteps = "Review the offense report, view camera snap details, proceed to e-challan portals to pay online.",
                                isPaid = false
                            )

                            // Save to local Room and optional cloud
                            repository.saveChallan(challan)
                            latestChallanResult = challan

                            // Schedule Local Reminders with WorkManager
                            ReminderScheduler.scheduleChallanReminders(
                                context = context,
                                challanId = challanId,
                                violation = violation,
                                fineAmount = fine,
                                dueDateStr = dueDate
                            )
                            isChallanAnalyzing = false
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.e("LawViewModel", "ML Kit text recognition failed", e)
                        // Fallback directly to Gemini with image details only
                        viewModelScope.launch {
                            val aiReport = repository.analyzeChallanImageWithAI(bitmap, "No local OCR text available.")
                            val cal = java.util.Calendar.getInstance()
                            cal.add(java.util.Calendar.DAY_OF_YEAR, 15)
                            val dueDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(cal.time)

                            val challanId = UUID.randomUUID().toString()
                            val challan = Challan(
                                id = challanId,
                                vehicleNumber = "Parsed from Visuals",
                                fineAmount = 500.0,
                                violationType = "Traffic Offense",
                                dueDate = dueDate,
                                imageUrl = localPath,
                                offenseExplanation = aiReport,
                                relevantLaw = "Motor Vehicles Act",
                                penalties = "Fine amount details in AI explanation.",
                                nextSteps = "Scan complete, view online payment portals.",
                                isPaid = false
                            )
                            repository.saveChallan(challan)
                            latestChallanResult = challan
                            isChallanAnalyzing = false
                        }
                    }
            } catch (e: Exception) {
                Log.e("LawViewModel", "Error in image parsing lifecycle", e)
                isChallanAnalyzing = false
            }
        }
    }

    fun markChallanAsPaid(challanId: String, isPaid: Boolean) {
        viewModelScope.launch {
            savedChallans.value.firstOrNull { it.id == challanId }?.let { original ->
                val updated = original.copy(isPaid = isPaid)
                repository.saveChallan(updated)
                
                if (isPaid) {
                    // Cancel WorkManager reminders
                    ReminderScheduler.cancelRemindersForChallan(context, challanId)
                } else {
                    // Re-schedule
                    ReminderScheduler.scheduleChallanReminders(
                        context = context,
                        challanId = challanId,
                        violation = original.violationType,
                        fineAmount = original.fineAmount,
                        dueDateStr = original.dueDate
                    )
                }
            }
        }
    }

    fun deleteChallan(challanId: String) {
        viewModelScope.launch {
            repository.deleteChallan(challanId)
            ReminderScheduler.cancelRemindersForChallan(context, challanId)
        }
    }
}
