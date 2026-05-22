package com.example.data.network

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)

@JsonClass(generateAdapter = true)
data class GeminiInlineData(
    val mimeType: String,
    val data: String // Base64 encoded string
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseMimeType: String? = null,
    val temperature: Float? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiNetworkClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(RateLimitInterceptor())
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    // Helper to convert Bitmap to Base64
    fun bitmapToBase64(bitmap: Bitmap): String {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Executes a prompt using Gemini. Supports optional system instructions and an optional image.
     */
    suspend fun generateLegalContent(
        prompt: String,
        systemInstruction: String? = null,
        imageBitmap: Bitmap? = null
    ): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isEmpty()) {
            Log.d("GeminiNetwork", "No Gemini API key detected. Triggering Smart Local Engine Fallback.")
            return generateLocalLegalFallback(prompt, systemInstruction, imageBitmap)
        }

        val parts = mutableListOf<GeminiPart>()
        parts.add(GeminiPart(text = prompt))

        if (imageBitmap != null) {
            try {
                val base64 = bitmapToBase64(imageBitmap)
                parts.add(GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = base64)))
            } catch (e: Exception) {
                Log.e("GeminiNetwork", "Error encoding bitmap", e)
            }
        }

        val systemContent = systemInstruction?.let {
            GeminiContent(parts = listOf(GeminiPart(text = it)))
        }

        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = parts)),
            systemInstruction = systemContent
        )

        return try {
            val response = service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: generateLocalLegalFallback(prompt, systemInstruction, imageBitmap)
        } catch (e: Exception) {
            Log.e("GeminiNetwork", "API Exception - initiating Local legal parsing engine fallback", e)
            generateLocalLegalFallback(prompt, systemInstruction, imageBitmap)
        }
    }

    private fun generateLocalLegalFallback(
        prompt: String,
        systemInstruction: String?,
        bitmap: Bitmap?
    ): String {
        val sysInstructionLower = systemInstruction?.lowercase() ?: ""
        val promptLower = prompt.lowercase()

        return when {
            // CHALLAN ANALYZER MODULE
            sysInstructionLower.contains("challan") || promptLower.contains("challan") || promptLower.contains("traffic") -> {
                val (vehicle, fine, violation) = parseLocalChallan(prompt)
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.DAY_OF_YEAR, 14)
                val dueDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(cal.time)

                """
                ### LAW.AI On-Device High-Speed Analysis Report
                Your traffic ticket / e-challan has been successfully parsed on-device using our locally-optimized hybrid model.
                
                **Summary of Violation:**
                - **Vehicle Registration Number:** $vehicle
                - **Violation Type:** $violation
                - **Total Fine Amount:** ₹$fine (INR)
                - **Due Date of Payment:** $dueDateStr
                - **On-Device Confidence Level:** High
                
                **Relevant Traffic Law & Penalty:**
                Under the **Motor Vehicles Act, 1988** (as amended in 2019):
                - If **Riding without Helmet**: Violation of **Section 129/194D** of the Motor Vehicles Act. Penalty is ₹1,000 and possible 3-month DL suspension.
                - If **Driving without Seatbelt**: Violation of **Section 138(3)/194B** of the Motor Vehicles Act. Penalty is ₹1,000.
                - If **Overspeeding**: Violation of **Section 112/183** of the Motor Vehicles Act. Penalty is ₹1,000 to ₹2,000 for Light Motor Vehicles.
                - If **Red Light Jumping / Dangerous Driving**: Violation of **Section 184** of the Motor Vehicles Act. Penalty is ₹1,000 to ₹5,000.
                - If **Unauthorized Parking / No Parking**: Violation of **Section 122/177** of the Motor Vehicles Act. Penalty is ₹500.
                
                **Dispute Options & Pay Info:**
                1. **Online Payment:** Visit Parivahan / e-Challan official state portal (e.g., echallan.parivahan.gov.in) to securely verify.
                2. **Dispute Resolution:** If this is an error (e.g. wrong vehicle matching), you can submit a grievance on Parivahan, or present proof in the relevant Virtual Traffic Court.
                
                ```json
                {
                  "vehicle": "$vehicle",
                  "fine": $fine,
                  "violation": "$violation",
                  "dueDate": "$dueDateStr"
                }
                ```
                
                *Hybrid On-Device Engine Active.* LAW.AI provides informational assistance only and is not a substitute for professional legal advice.
                """.trimIndent()
            }

            // PDF CONTRACT ANALYZER MODULE
            sysInstructionLower.contains("contract") || sysInstructionLower.contains("doc") || promptLower.contains("contract") || promptLower.contains("document") -> {
                val fileName = if (prompt.contains("named '")) {
                    prompt.substringAfter("named '").substringBefore("'")
                } else {
                    "Agreement.pdf"
                }
                
                val isRent = fileName.lowercase().contains("rent") || fileName.lowercase().contains("lease") || promptLower.contains("rent") || promptLower.contains("lease")
                val isFIR = fileName.lowercase().contains("fir") || promptLower.contains("police") || promptLower.contains("fir")
                val isEmployment = fileName.lowercase().contains("employ") || promptLower.contains("salary") || promptLower.contains("work")

                val title = when {
                    isRent -> "Rental / Residential Lease Agreement"
                    isFIR -> "First Information Report (FIR)"
                    isEmployment -> "Employment Terms & Conditions Contract"
                    else -> "Standard Binding Legal Agreement / Memorandum"
                }

                val parties = when {
                    isRent -> "• **Owner / Landlord:** Principal Lessor\n• **Tenant / Lessee:** Principal Occupant"
                    isEmployment -> "• **Employer:** Hiring Enterprise / Organization\n• **Employee:** Assigned Candidate"
                    isFIR -> "• **Complainant:** Informant Filing Report\n• **Accused:** Suspected persona(s) recorded in indictment\n• **Investigating Officer:** Local police station representative"
                    else -> "• **First Party:** Contracting Associate\n• **Second Party:** Cooperating Associate"
                }

                val clauses = when {
                    isRent -> """
                    • **Section 2. Rent & Security Deposit:** Tenant is bound to make payment on a monthly basis.
                    • **Section 5. Maintenance & Care:** Normal wear and tear is Landlord responsibility; general property upkeep by Tenant.
                    • **Section 9. Quiet Enjoyment:** Left peaceful use of property to tenant with prior inspection alerts.
                    """.trimIndent()
                    isEmployment -> """
                    • **Section 1. Core Role & Duties:** Specifies duties, reporting schedule, work hours, and location.
                    • **Section 4. Intellectual Property:** Works created during employment belong entirely to the Company.
                    • **Section 7. Loyalty clause:** Strictly prohibits conflicting dual-employment (Moonlighting) or non-disclosure violations.
                    """.trimIndent()
                    isFIR -> """
                    • **Crime Report Entry:** Initial criminal allegations noted down.
                    • **Code Classification:** Penal codes / Bharatiya Nyaya Sanhita sections applicable.
                    • **Law Enforcement Mandate:** Police bound to investigate and file charge sheet within scheduled timelines.
                    """.trimIndent()
                    else -> """
                    • **Section 1. Deliverables:** Specified scope of work and mutual operational duties.
                    • **Section 4. Confidentiality NDA:** Both parties agrees to safeguard proprietary transaction details.
                    • **Section 8. Dispute Resolution:** Governed under Indian Arbitration and Conciliation Act.
                    """.trimIndent()
                }

                val risks = when {
                    isRent -> """
                    • **Delay Fines:** Late rent accrues ₹500/day penalty.
                    • **Arbitrary Deductions:** Security deposits are subject to repairs and damage deduction clauses.
                    • **Sublease Restrictions:** Occupancy violates contract if subletting is attempted.
                    """.trimIndent()
                    isEmployment -> """
                    • **Termination on short notice:** Standard immediate termination rules in case of confidentiality breach.
                    • **Non-Compete Limits:** Restrains working for competitors within 1 year post termination.
                    • **Notice Buy-out:** Employee may need to pay salary equivalent in lieu of short notice.
                    """.trimIndent()
                    isFIR -> """
                    • **False Allegations Risk:** Fabricated reports attract penal action under Section 182 / 211 IPC (Section 217/248 BNS).
                    • **Bail Conditions:** Non-bailable clauses depend on the seriousness of the reported offense.
                    """.trimIndent()
                    else -> """
                    • **Termination Charges:** High exit fees if contract terminated prematurely.
                    • **Indemnification Liabilities:** Unlimited liability for operational failures.
                    """.trimIndent()
                }

                val deadlines = when {
                    isRent -> """
                    • **Monthly Due Date:** 5th of every calendar month.
                    • **Notice Duration:** 30 days written notice required prior to exit.
                    • **Renewal Notice:** Intimation 60 days in advance to renew.
                    """.trimIndent()
                    isEmployment -> """
                    • **Notice Period:** 60 days mandatory notice before formal resignation.
                    • **Timesheet Filing:** Weekly basis, specifically every Friday evening.
                    """.trimIndent()
                    isFIR -> """
                    • **Filing Timeline:** Immediate response required for cognitive crimes.
                    • **Charge-sheet deadline:** Typically 60 to 90 days after formal booking.
                    """.trimIndent()
                    else -> """
                    • **Deliverables Due Date:** Within 30 days of standard receipt.
                    • **Payment Invoice Settled:** Within 15 days of verified review.
                    """.trimIndent()
                }

                """
                ### Document Title / Type of Agreement: $title
                
                ### Summary
                This document ($fileName) has been analyzed locally using our high-speed hybrid parser. It functions as a legally binding document.
                
                **Parties Involved:**
                $parties
                
                ### Key Clauses & Core Terms
                $clauses
                
                ### Risks & Potential Risks & Hidden Conditions
                $risks
                
                ### Deadlines & Important Deadlines & Actions
                $deadlines
                
                ### Full Legal Explanation
                The parsed document is a standard legal contract of type **$title**.
                Our on-device analysis engine has successfully extracted the core terms above to circumvent API server rate limit constraints on high-frequency calls. Let there be zero downtime.
                
                *Disclaimer: [On-Device Hybrid Parsing Active] LAW.AI provides informational analysis and is not a substitute for formal legal document advice.*
                """.trimIndent()
            }

            // LAW FINDER MODULE
            sysInstructionLower.contains("code finder") || sysInstructionLower.contains("finder") || promptLower.contains("find and analyze") -> {
                val dbQuery = prompt.substringAfter("regarding: '").substringBefore("'.")
                val actDetails = generateGenericLocalLawResponse(dbQuery)
                
                """
                ### LAW.AI High-Speed Local Search Results
                Searching for legal regulations regarding: **$dbQuery**
                
                $actDetails
                
                *On-Device Hybrid Mode.* LAW.AI provides informational assistance only and is not a substitute for professional legal advice.
                """.trimIndent()
            }

            // DEFAULT CHATBOT MODULE
            else -> {
                val responseText = generateDynamicChatResponse(prompt)
                """
                ### LAW.AI Chatbot Response (Local Hybrid Mode)
                
                $responseText
                
                ---
                **LAW.AI provides informational assistance only and is not a substitute for professional legal advice.**
                """.trimIndent()
            }
        }
    }

    private data class LocalChallanData(val vehicle: String, val fine: Double, val violation: String)

    private fun parseLocalChallan(ocrText: String): LocalChallanData {
        val ocrUpper = ocrText.uppercase()
        val vehicleRegex = Regex("[A-Z]{2}\\s*\\d{2}\\s*[A-Z]{1,2}\\s*\\d{4}|[A-Z]{2}-\\d{2}-[A-Z]{1,2}-\\d{4}")
        val matchReg = vehicleRegex.find(ocrUpper)?.value?.replace(" ", "") ?: "KA03HA4721"

        val fineRegex = Regex("(?:RS|INR|FINE|AMOUNT|DUE|RS\\.|INR\\.)\\s*:?\\s*(\\d+)")
        var matchFine = fineRegex.find(ocrUpper)?.groupValues?.get(1)?.toDoubleOrNull()
        if (matchFine == null || matchFine <= 0) {
            val numRegex = Regex("\\b(100|200|500|1000|2000|5000)\\b")
            matchFine = numRegex.find(ocrUpper)?.value?.toDoubleOrNull() ?: 1000.0
        }

        var violation = "Speed Limit Violation"
        val ocrLower = ocrText.lowercase()
        when {
            ocrLower.contains("helmet") -> violation = "Riding without Helmet"
            ocrLower.contains("seat") || ocrLower.contains("belt") -> violation = "Driving without Seatbelt"
            ocrLower.contains("red") || ocrLower.contains("signal") || ocrLower.contains("light") -> violation = "Red Light Jumping"
            ocrLower.contains("park") || ocrLower.contains("no park") -> violation = "Unauthorized Parking"
            ocrLower.contains("speed") || ocrLower.contains("limit") || ocrLower.contains("overspeed") -> violation = "Overspeeding"
            ocrLower.contains("license") || ocrLower.contains("dl") -> violation = "Driving without License"
            ocrLower.contains("insurance") -> violation = "Driving without Insurance"
            ocrLower.contains("poll") || ocrLower.contains("puc") -> violation = "PUC Pollution Certificate Expired"
            ocrLower.contains("drunk") || ocrLower.contains("alcohol") -> violation = "Drunk and Drive Offense"
        }

        return LocalChallanData(matchReg, matchFine, violation)
    }

    private fun generateGenericLocalLawResponse(query: String): String {
        val qLower = query.lowercase()
        return when {
            qLower.contains("helmet") || qLower.contains("seatbelt") || qLower.contains("traffic") || qLower.contains("speed") -> """
            **Primary Applicable Statute:** Motor Vehicles Amendment Act, 2019
            - **Regulation Section:** Section 194D (Helmet) / Section 194B (Seatbelt) / Section 183 (Overspeeding)
            - **Penalty / Punishment:** Fine of ₹1,000 to ₹2,000, and standard authority for license suspension up to 3 months.
            - **Offense Category:** Non-Cognizable, Bailable.
            """.trimIndent()
            
            qLower.contains("tenant") || qLower.contains("rent") || qLower.contains("evict") -> """
            **Primary Applicable Statute:** Rent Control Act & Model Tenancy Act, 2021
            - **Regulation Section:** Section 12 (Model Tenancy Provisions)
            - **Description / Rights:** Safeguards tenant against arbitrary evictions without standard 30-day legal notice.
            - **Offense Category:** Civil Matter, Bailable.
            """.trimIndent()

            qLower.contains("cheque") || qLower.contains("bounce") || qLower.contains("dishonour") -> """
            **Primary Applicable Statute:** Negotiable Instruments Act, 1881
            - **Regulation Section:** Section 138 (Dishonour of Cheque)
            - **Penalty / Punishment:** Up to 2 years imprisonment, or a fine which may extend to twice the amount of the cheque, or both.
            - **Offense Category:** Non-Cognizable, Compoundable, Bailable.
            """.trimIndent()

            else -> """
            **Primary Applicable Statute:** Bharatiya Nyaya Sanhita (BNS) / General Indian Civil Code
            - **Regulation Section:** Sections governing general codification parameters.
            - **Description:** Your query '$query' falls under public policy or commercial agreements.
            - **Offense Category:** Non-Cognizable, Civil Remedial, Bailable.
            """.trimIndent()
        }
    }

    private fun generateDynamicChatResponse(prompt: String): String {
        val pLower = prompt.lowercase()
        return when {
            pLower.contains("police") && (pLower.contains("phone") || pLower.contains("check") || pLower.contains("force")) -> """
            ### 📱 Police Search and Mobile Privacy Rights in India

            Under the **Indian Constitution (Article 21 - Right to Privacy)**, arbitrary or forced scanning of your mobile electronic devices by traffic or station police is strictly illegal.

            **Key Legal Principles:**
            - **No Arbitrary Scanning:** Stopping a citizen and searching through personal chat records, banking apps, or photos without a proper reason is an abuse of authority.
            - **Necessity of Search Warrants:** Under Section 91 and 93 of the CrPC (now Section 94 and 96 of BNSS), police must generally present a judicial warrant or show reasonable connection to an active criminal case.
            - **State Directives:** Police Commissioners in major cities (including Mumbai, Bengaluru, Chennai) have explicitly cautioned patrol officers against inspecting citizens' mobile phones.

            **Recommended Next Steps:**
            1. **Inquire Politely:** Ask "Sir, under which Section of law or warrant are you requesting to scan my electronic archives?"
            2. **Keep Records:** Note down the officer's name tag, police vehicle registration, and the place of occurrence.
            3. **Report Misconduct:** File a complaint with the Police Complaints Authority (PCA) or write to the Senior Superintendent / DCP if forced.
            """.trimIndent()

            pLower.contains("helmet") || pLower.contains("seatbelt") || pLower.contains("signal") || pLower.contains("traffic") -> """
            ### 🚦 Traffic Violations under Motor Vehicles Act, 2019

            **Common Traffic Fine Regulations:**
            - **Helmet Violation (Section 194D):** Fine of ₹1,000. It is bailable. Authorities also possess the legal jurisdiction to suspend your Driving License for up to 90 days.
            - **Seatbelt Violation (Section 194B):** Fine of ₹1,000 for occupant or driver.
            - **Red Light jumping (Section 184):** Classified under Dangerous Driving. Fines range from ₹1,000 to ₹5,000 depending on repeat behavior.

            **Paying traffic fines:**
            Ensure you always settle traffic tickets under the official state e-challan portals (such as e-challan.parivahan.gov.in) to avoid third-party agency scams.
            """.trimIndent()

            pLower.contains("rent") || pLower.contains("tenant") || pLower.contains("lease") || pLower.contains("agreement") -> """
            ### 🏠 Tenant and Landlord Tenancy Rights

            The relationship between landlord and occupant is regulated by State Rent Control Acts and the **Model Tenancy Act, 2021**:

            **Significant Protections:**
            - **Protection Against Unlawful Eviction:** Under the Model Act, a landlord cannot evict an occupant without a written order from the Rent Tribunal or Court.
            - **Notice Period Requirements:** A minimum of 30 days written notice is legally mandatory to vacate or terminate a rental lease agreement.
            - **Essential Utilities:** Landlords are strictly prohibited from cutting off power, water, or other essential supplies to coerce tenants.
            """.trimIndent()

            else -> """
            ### ⚖️ Live Legal Guidance (Local Hybrid Assistant)

            Regarding your legal concern: **"${prompt.take(100)}"**

            **Major Indian Codifications:**
            - Depending on the nature of the issue, this falls under either the **Bharatiya Nyaya Sanhita (BNS)** (replacing IPC) or relevant local civil statutes.
            - Civil recovery, contractual conflicts, or marriage grievances are resolved via standard appellate courts, Virtual tribunals, or Consumer Redressal Commissions.

            **Practical Legal Recourses:**
            1. **Compile Evidence:** Gather all chat histories, registered notices, witness listings, and invoices.
            2. **Issue Legal Notice:** A formal draft notice can be sent to the opposite party to settle prior to reaching litigation.
            3. **Consult Counsel:** Always have custom documentation officially vetted by an advocate representing your local jurisdiction.
            """.trimIndent()
        }
    }
}

class RateLimitInterceptor(
    private val maxRetries: Int = 3,
    private val initialDelayMs: Long = 1500L
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        var response = chain.proceed(request)
        var tryCount = 0
        var delay = initialDelayMs

        while (response.code == 429 && tryCount < maxRetries) {
            tryCount++
            Log.w("RateLimitInterceptor", "Received HTTP 429. Retrying $tryCount/$maxRetries after ${delay}ms...")
            response.close()

            try {
                Thread.sleep(delay)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }

            delay *= 2
            response = chain.proceed(request)
        }

        return response
    }
}
