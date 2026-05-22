package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.Challan
import com.example.data.model.ChatMessage
import com.example.data.model.LawSection
import com.example.data.model.PdfAnalysis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.UUID

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getSessionMessages(sessionId: String): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun clearSession(sessionId: String)
}

@Dao
interface ChallanDao {
    @Query("SELECT * FROM challans ORDER BY createdTimestamp DESC")
    fun getAllChallans(): Flow<List<Challan>>

    @Query("SELECT * FROM challans WHERE id = :id LIMIT 1")
    suspend fun getChallanById(id: String): Challan?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChallan(challan: Challan)

    @Query("DELETE FROM challans WHERE id = :id")
    suspend fun deleteChallanById(id: String)
}

@Dao
interface PdfAnalysisDao {
    @Query("SELECT * FROM pdf_analyses ORDER BY createdTimestamp DESC")
    fun getAllAnalyses(): Flow<List<PdfAnalysis>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: PdfAnalysis)

    @Query("DELETE FROM pdf_analyses WHERE id = :id")
    suspend fun deleteAnalysisById(id: String)
}

@Dao
interface LawSectionDao {
    @Query("SELECT * FROM law_sections ORDER BY actName ASC, sectionNumber ASC")
    fun getAllSections(): Flow<List<LawSection>>

    @Query("SELECT * FROM law_sections WHERE actName LIKE :query OR sectionNumber LIKE :query OR keyword LIKE :query OR description LIKE :query")
    fun searchSections(query: String): Flow<List<LawSection>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSection(section: LawSection)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSections(sections: List<LawSection>)
}

@Database(
    entities = [ChatMessage::class, Challan::class, PdfAnalysis::class, LawSection::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun challanDao(): ChallanDao
    abstract fun pdfAnalysisDao(): PdfAnalysisDao
    abstract fun lawSectionDao(): LawSectionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "law_ai_database"
                )
                    .addCallback(AppDatabaseCallback(scope) { INSTANCE })
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class AppDatabaseCallback(
        private val scope: CoroutineScope,
        private val databaseProvider: () -> AppDatabase?
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            scope.launch(Dispatchers.IO) {
                var retries = 0
                var database = databaseProvider()
                while (database == null && retries < 15) {
                    kotlinx.coroutines.delay(100)
                    database = databaseProvider()
                    retries++
                }
                database?.lawSectionDao()?.let { dao ->
                    populateInitialLawSections(dao)
                }
            }
        }

        private suspend fun populateInitialLawSections(dao: LawSectionDao) {
            val sections = listOf(
                LawSection(
                    actName = "IPC",
                    sectionNumber = "279",
                    keyword = "rash driving, accident, speeding, road safety",
                    description = "Driving or riding any vehicle on a public way in a manner so rash or negligent as to endanger human life or cause hurt or injury.",
                    punishment = "Imprisonment of either description for a term which may extend to six months, or with fine which may extend to one thousand rupees, or with both.",
                    isBailable = true,
                    isCognizable = true
                ),
                LawSection(
                    actName = "BNS / IPC",
                    sectionNumber = "106 / 304A",
                    keyword = "hit and run, negligent death, accident",
                    description = "Causing death by rash or negligent act not amounting to culpable homicide. Under BNS (Bharatiya Nyaya Sanhita) Section 106, if the offender escapes without reporting the accident to the police, severe penalties are prescribed.",
                    punishment = "Under IPC: Up to 2 years imprisonment, or fine, or both. Under BNS 106(2) (Hit-and-run): Up to 10 years imprisonment and fine.",
                    isBailable = false,
                    isCognizable = true
                ),
                LawSection(
                    actName = "IPC",
                    sectionNumber = "420",
                    keyword = "cheating, cheating case, dishonesty, fraud, online scam",
                    description = "Cheating and dishonestly inducing delivery of property or alteration of valuable security.",
                    punishment = "Imprisonment of either description for a term which may extend to seven years, and shall also be liable to fine.",
                    isBailable = false,
                    isCognizable = true
                ),
                LawSection(
                    actName = "IPC",
                    sectionNumber = "498A",
                    keyword = "domestic violence, cruelty, dowry harassment, marital abuse",
                    description = "Husband or relative of husband of a woman subjecting her to cruelty, mental harassment, or physical violence.",
                    punishment = "Imprisonment for a term which may extend to three years and shall also be liable to fine.",
                    isBailable = false,
                    isCognizable = true
                ),
                LawSection(
                    actName = "IPC",
                    sectionNumber = "379",
                    keyword = "theft, stealing, robbery, theft case",
                    description = "Commitment of theft of property, vehicle, or cash.",
                    punishment = "Imprisonment of either description for a term which may extend to three years, or with fine, or with both.",
                    isBailable = true,
                    isCognizable = true
                ),
                LawSection(
                    actName = "Indian Constitution",
                    sectionNumber = "Article 21",
                    keyword = "right to life, personal liberty, fundamental rights, privacy",
                    description = "Protection of Life and Personal Liberty: No person shall be deprived of his life or personal liberty except according to procedure established by law.",
                    punishment = "Fundamental constitutional guarantee protecting personal liberty, privacy, dignity, and prevention of arbitrary state actions.",
                    isBailable = true,
                    isCognizable = true,
                    articleNumber = "21"
                ),
                LawSection(
                    actName = "Indian Constitution",
                    sectionNumber = "Article 19",
                    keyword = "speech, freedom of speech, assembly, movement, fundamental rights",
                    description = "Protection of certain rights regarding freedom of speech and expression, peaceful assembly, forming associations, free movement, and profession.",
                    punishment = "Fundamental Right guaranteed to all Indian citizens, subject to reasonable restrictions.",
                    isBailable = true,
                    isCognizable = true,
                    articleNumber = "19"
                ),
                LawSection(
                    actName = "Motor Vehicles Act",
                    sectionNumber = "Section 185",
                    keyword = "drink and drive, drunken driving, alcohol test, police check",
                    description = "Driving by a drunken person or by a person under the influence of drugs exceeding 30mg per 100ml in blood alcohol test.",
                    punishment = "First offense: Imprisonment up to 6 months and/or fine up to Rs. 10,000. Second offense: Imprisonment up to 2 years and/or fine of Rs. 15,000.",
                    isBailable = true,
                    isCognizable = true
                ),
                LawSection(
                    actName = "Information Technology Act",
                    sectionNumber = "Section 66D",
                    keyword = "cyber crime, online fraud, phishing, cheating online, identity theft",
                    description = "Punishment for cheating by personation by using any communication device or computer resource.",
                    punishment = "Imprisonment of either description for a term which may extend to three years, and shall also be liable to fine which may extend to one lakh rupees.",
                    isBailable = true,
                    isCognizable = true
                ),
                LawSection(
                    actName = "Information Technology Act",
                    sectionNumber = "Section 66E",
                    keyword = "cyber privacy, hidden camera, leaking photos, viral video, content abuse",
                    description = "Punishment for violating privacy by intentionally capturing, publishing, or transmitting an image of a private area of any person without consent.",
                    punishment = "Imprisonment which may extend to three years, or with fine which may extend to two lakh rupees, or with both.",
                    isBailable = true,
                    isCognizable = true
                ),
                LawSection(
                    actName = "IPC",
                    sectionNumber = "302",
                    keyword = "murder, homicide, assault",
                    description = "Punishment for murder of a human being.",
                    punishment = "Death sentence or imprisonment for life, and shall also be liable to fine.",
                    isBailable = false,
                    isCognizable = true
                )
            )
            dao.insertSections(sections)
        }
    }
}
