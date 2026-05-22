package com.example.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.model.Challan
import com.example.data.model.ChatMessage
import com.example.data.model.LawSection
import com.example.data.model.PdfAnalysis
import com.example.data.network.GeminiNetworkClient
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.UUID

class LawRepository(
    private val context: Context,
    private val database: AppDatabase
) {
    private val chatDao = database.chatDao()
    private val challanDao = database.challanDao()
    private val pdfAnalysisDao = database.pdfAnalysisDao()
    private val lawSectionDao = database.lawSectionDao()

    // --- CHAT MODULE ---
    fun getChatMessages(sessionId: String = "primary_chat"): Flow<List<ChatMessage>> =
        chatDao.getSessionMessages(sessionId)

    suspend fun saveChatMessage(messageText: String, isUser: Boolean, sessionId: String = "primary_chat") {
        chatDao.insertMessage(ChatMessage(messageText = messageText, isUser = isUser, sessionId = sessionId))
    }

    suspend fun clearChatHistory(sessionId: String = "primary_chat") {
        chatDao.clearSession(sessionId)
    }

    suspend fun askLegalChatbot(prompt: String): String {
        val systemInstruction = """
            You are "LAW.AI", a premium legal chatbot assistant trained on the Indian legal system, Constitution, and major law categories:
            - Indian Constitution (Articles)
            - IPC (Indian Penal Code) & BNS (Bharatiya Nyaya Sanhita)
            - CrPC & BNSS (Bharatiya Nagarik Suraksha Sanhita)
            - Indian Evidence Act & Bharatiya Sakshya Adhiniyam
            - Motor Vehicles Act & Traffic Regulations
            - Information Technology Act (Cyber Laws)
            - Consumer Protection Act, Property Laws, Family Laws (Hindu/Muslim Marriage & Succession Acts, Dowry Prohibition), Employment Laws, RTI (Right to Information), and GST/Basic Taxes.

            Style instructions:
            1. Respond clearly with professional, informative legal details.
            2. When explaining, show relevant Section numbers, Act names, or Constitution Articles.
            3. Structure your response with appropriate bold Markdown headers, bullet points, bailable/non-bailable categorization, and cognitive classification where applicable.
            4. Keep explanations in simple, understandable English with practical next steps.
            5. ALWAYS append the following exact advisory line at the very end of your response, separate from context:
               "LAW.AI provides informational assistance only and is not a substitute for professional legal advice."
        """.trimIndent()

        // Call Gemini
        val aiResponse = GeminiNetworkClient.generateLegalContent(prompt, systemInstruction)
        
        // Optionally save to Firestore if configured
        try {
            val firestore = FirebaseFirestore.getInstance()
            // Saving is optional - we wrap with try-catch so it doesn't crash if google-services.json is missing
            val chatRef = firestore.collection("chat_history").document()
            chatRef.set(mapOf(
                "prompt" to prompt,
                "response" to aiResponse,
                "timestamp" to System.currentTimeMillis()
            ))
        } catch (e: Exception) {
            Log.d("LawRepository", "Firestore not initialized or missing config. Skipping sync.")
        }

        return aiResponse
    }

    // --- LAW FINDER MODULE ---
    fun getAllLawSections(): Flow<List<LawSection>> = lawSectionDao.getAllSections()

    fun searchLawSections(query: String): Flow<List<LawSection>> {
        val dbQuery = "%$query%"
        return lawSectionDao.searchSections(dbQuery)
    }

    suspend fun searchLawViaAI(query: String): String {
        val prompt = "Find and analyze the Indian law or section regarding: '$query'. Respond with structured information including: Act Name, Section Number, Description, Punishment, Bailable/Non-bailable, Cognizable/Non-cognizable status in a highly concise markdown table or list."
        return GeminiNetworkClient.generateLegalContent(prompt, "You are a professional Indian legal code finder.")
    }

    // --- CHALLAN ANALYZER MODULE ---
    fun getAllChallans(): Flow<List<Challan>> = challanDao.getAllChallans()

    suspend fun saveChallan(challan: Challan) {
        challanDao.insertChallan(challan)

        // Upload to Firestore if configured
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.collection("challans").document(challan.id).set(challan)
        } catch (e: Exception) {
            Log.d("LawRepository", "Firestore not initialized. Skipping challan cloud sync.")
        }
    }

    suspend fun deleteChallan(id: String) {
        challanDao.deleteChallanById(id)

        // Delete from Firestore if configured
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.collection("challans").document(id).delete()
        } catch (e: Exception) {
            Log.d("LawRepository", "Firestore not initialized. Skipping cloud deletion.")
        }
    }

    suspend fun uploadChallanImageToStorage(challanId: String, bitmap: Bitmap): String? {
        // Mock upload or real upload to Firebase Storage
        try {
            val storage = FirebaseStorage.getInstance()
            val ref = storage.reference.child("challans/$challanId.jpg")
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos)
            val data = baos.toByteArray()
            
            // Wait for success
            ref.putBytes(data).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            return downloadUrl
        } catch (e: Exception) {
            Log.d("LawRepository", "Firebase Storage not configured. Image saved locally only.")
            return null
        }
    }

    suspend fun analyzeChallanImageWithAI(bitmap: Bitmap, ocrText: String): String {
        val systemInstruction = """
            You are a traffic challan analyzer. You will be given the raw local OCR text of a traffic ticket, e-challan screenshot, or parking ticket, and an image bitmap.
            Your task is to extract the details in a strict structured format. Do your best to extract:
            1. Vehicle Number
            2. Fine Amount (in Rupees)
            3. Violation Type
            4. Due Date (Strictly attempt to find the due date of payment or appearance. Format of output should suggest YYYY-MM-DD format if parsed, else describe)
            5. Offense Explanation & Relevant Traffic Law (which section of Motor Vehicles Act, etc.)
            6. Penalty description and next steps
            
            Format your entire response in clear sections using Markdown text layout. Start your response with a summary section, followed by a JSON representation of the key fields in a markdown code block labeled `JSON_FIELDS`, so our app can parse it for local scheduling.
            
            Example of JSON_FIELDS code block:
            ```json
            {
              "vehicle": "KA03HA1234",
              "fine": 1000.0,
              "violation": "Riding without Helmet",
              "dueDate": "2026-06-15"
            }
            ```
            
            Ensure the JSON fields are clean and fully populated if possible. If some fields are completely missing, use "N/A" for strings and 0.0 for fine.
        """.trimIndent()

        val prompt = "Analyze this traffic challan. OCR text: '$ocrText'."
        return GeminiNetworkClient.generateLegalContent(prompt, systemInstruction, bitmap)
    }

    // --- PDF ANALYZER MODULE ---
    fun getAllPdfAnalyses(): Flow<List<PdfAnalysis>> = pdfAnalysisDao.getAllAnalyses()

    suspend fun savePdfAnalysis(analysis: PdfAnalysis) {
        pdfAnalysisDao.insertAnalysis(analysis)

        // Save to Firestore if configured
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.collection("pdf_analysis").document(analysis.id).set(analysis)
        } catch (e: Exception) {
            Log.d("LawRepository", "Firestore not initialized. Skipping PDF summary cloud sync.")
        }
    }

    suspend fun deletePdfAnalysis(id: String) {
        pdfAnalysisDao.deleteAnalysisById(id)
    }

    suspend fun analyzePdfWithAI(fileName: String, pageBitmaps: List<Bitmap>): String {
        val systemInstruction = """
            You are a contract and legal document expert analyzing a PDF document page-by-page.
            Your goal is to parse the contract / notices / agreements and provide a highly readable, simplified explanation in English.
            Extract and format:
            1. Document Title / Type of Agreement
            2. Parties Involved
            3. Key Clauses and Core Terms
            4. Notable Risks, Penalties, or Hidden Conditions
            5. Important Deadlines or Notice Periods
            6. Summary in simple layman's English
            
            Structure your response elegantly with bullet points and bold headers. Always add a warning at the end:
            "LAW.AI provides informational analysis and is not a substitute for formal legal document advice."
        """.trimIndent()

        val pagesText = "This is a document named '$fileName'. Rendered pages are enclosed."
        
        // We can send the layout of the first page as a visual asset, or combine multiple if needed.
        val primaryBitmap = pageBitmaps.firstOrNull()
        
        return GeminiNetworkClient.generateLegalContent(pagesText, systemInstruction, primaryBitmap)
    }
}
