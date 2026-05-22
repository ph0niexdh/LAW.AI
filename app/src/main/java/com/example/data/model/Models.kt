package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

// Retrofit models for Gemini API

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String = "primary_chat",
    val isUser: Boolean,
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "challans")
data class Challan(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val vehicleNumber: String,
    val fineAmount: Double,
    val violationType: String,
    val dueDate: String, // YYYY-MM-DD
    val imageUrl: String? = null, // local path or storage uri
    val offenseExplanation: String,
    val relevantLaw: String,
    val penalties: String,
    val nextSteps: String,
    val isPaid: Boolean = false,
    val reminderState: Boolean = true, // Scheduled or not
    val createdTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "pdf_analyses")
data class PdfAnalysis(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val summary: String,
    val keyClauses: String, // JSON or formatted bullet lists
    val risks: String,
    val importantDeadlines: String,
    val simpleExplanation: String,
    val createdTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "law_sections")
data class LawSection(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val actName: String, // e.g., "IPC", "BNS", "Motor Vehicles Act"
    val sectionNumber: String, // e.g., "302", "279"
    val keyword: String, // comma-separated keywords for search matching
    val description: String,
    val punishment: String,
    val isBailable: Boolean,
    val isCognizable: Boolean,
    val articleNumber: String? = null // For constitution articles
)
