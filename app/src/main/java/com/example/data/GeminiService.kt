package com.example.data

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseMimeType: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent?
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

// The structured response we want to parse from Gemini
@JsonClass(generateAdapter = true)
data class GeminiAnalysisResult(
    val category: String, // e.g. "Pothole", "Water Leak", "Damaged Light", "Waste Pile", "Infrastructure"
    val severity: String, // e.g. "Low", "Medium", "High", "Critical"
    val responsibleAuthority: String, // e.g. "Municipal Water Agency"
    val recommendedAction: String, // Action steps recommended
    val urgencyScore: Int // 1-100 score
)

interface GeminiApi {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun analyzeIssue(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiService {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val api: GeminiApi = retrofit.create(GeminiApi::class.java)

    suspend fun analyzeDescription(description: String): GeminiAnalysisResult? {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            // Placeholder key or empty key fallback - simulate structured analysis locally
            return getFallbackAnalysis(description)
        }

        val prompt = """
            You are a helpful hyperlocal civic AI assistant for a platform called 'Community Hero'.
            Analyze the following description of a reported neighborhood issue:
            "$description"
            
            Return a JSON object matching this schema exactly:
            {
              "category": "One of: Pothole, Water Leak, Damaged Light, Waste Pile, Infrastructure, Other",
              "severity": "One of: Low, Medium, High, Critical",
              "responsibleAuthority": "Name of the municipal department or city team responsible",
              "recommendedAction": "A brief actionable 1-sentence instruction for repair crews",
              "urgencyScore": An integer from 1 to 100 based on public safety hazard
            }
            Do not include any formatting, markdown, or text outside of the JSON object.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(text = prompt))
                )
            ),
            generationConfig = GeminiGenerationConfig(responseMimeType = "application/json")
        )

        return try {
            val response = api.analyzeIssue(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (jsonText != null) {
                moshi.adapter(GeminiAnalysisResult::class.java).fromJson(jsonText)
            } else {
                getFallbackAnalysis(description)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            getFallbackAnalysis(description)
        }
    }

    private fun getFallbackAnalysis(description: String): GeminiAnalysisResult {
        val descLower = description.lowercase()
        return when {
            descLower.contains("hole") || descLower.contains("road") || descLower.contains("pave") || descLower.contains("asphalt") -> {
                GeminiAnalysisResult(
                    category = "Pothole",
                    severity = "High",
                    responsibleAuthority = "Department of Public Works & Transit",
                    recommendedAction = "Fill the sub-base, compact, and seal the asphalt surface.",
                    urgencyScore = 75
                )
            }
            descLower.contains("water") || descLower.contains("leak") || descLower.contains("pipe") || descLower.contains("burst") || descLower.contains("flood") -> {
                GeminiAnalysisResult(
                    category = "Water Leak",
                    severity = "Critical",
                    responsibleAuthority = "Municipal Water & Sanitation Board",
                    recommendedAction = "Shut off local mainline valve, replace fractured copper/PVC section.",
                    urgencyScore = 90
                )
            }
            descLower.contains("light") || descLower.contains("lamp") || descLower.contains("dark") || descLower.contains("bulb") || descLower.contains("streetlamp") -> {
                GeminiAnalysisResult(
                    category = "Damaged Light",
                    severity = "Medium",
                    responsibleAuthority = "City Electrical & Power Division",
                    recommendedAction = "Replace bulb with energy-efficient LED and check wiring connections.",
                    urgencyScore = 55
                )
            }
            descLower.contains("garbage") || descLower.contains("waste") || descLower.contains("trash") || descLower.contains("litter") || descLower.contains("dump") -> {
                GeminiAnalysisResult(
                    category = "Waste Pile",
                    severity = "Medium",
                    responsibleAuthority = "Environmental Services & Waste Management",
                    recommendedAction = "Dispatch garbage compactor crew and schedule sanitation cleaning.",
                    urgencyScore = 60
                )
            }
            else -> {
                GeminiAnalysisResult(
                    category = "Infrastructure",
                    severity = "Low",
                    responsibleAuthority = "Municipal Planning Commission",
                    recommendedAction = "Schedule routine inspection to determine appropriate maintenance.",
                    urgencyScore = 30
                )
            }
        }
    }

    suspend fun askAdvisor(message: String, currentIssues: List<com.example.data.Issue>): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return getFallbackAdvisorResponse(message, currentIssues)
        }

        val issuesContext = if (currentIssues.isEmpty()) {
            "No active reports right now."
        } else {
            currentIssues.joinToString("\n") { issue ->
                "- [${issue.category}] \"${issue.title}\" at ${issue.address} (Status: ${issue.status}, Severity: ${issue.severity})"
            }
        }

        val prompt = """
            You are the 'Ward 14 AI Civic Advisor' for the 'Community Hero' platform.
            Here are the currently reported issues in our ward:
            $issuesContext
            
            A resident is asking:
            "$message"
            
            Provide a helpful, realistic, and positive response as a ward representative. 
            Highlight any relevant active issues if appropriate, recommend how citizens can help, or offer guidance.
            Keep the text concise, professional, friendly, and structured using bold text and bullet points. Maximum 150 words.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(text = prompt))
                )
            )
        )

        return try {
            val response = api.analyzeIssue(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: getFallbackAdvisorResponse(message, currentIssues)
        } catch (e: Exception) {
            e.printStackTrace()
            getFallbackAdvisorResponse(message, currentIssues)
        }
    }

    private fun getFallbackAdvisorResponse(message: String, currentIssues: List<com.example.data.Issue>): String {
        val lower = message.lowercase()
        val totalCount = currentIssues.size
        val potholeCount = currentIssues.count { it.category == "Pothole" }
        val leakCount = currentIssues.count { it.category == "Water Leak" }

        return when {
            lower.contains("pothole") || lower.contains("road") -> {
                "**Ward 14 AI Advisor:** We currently have **$potholeCount active pothole reports** in the queue. Our dispatch engineers generally group repairs by sub-district on Tuesdays and Thursdays. Keep voting on reports; items with >5 upvotes are prioritized for immediate cold-mix asphalt filling! 🚜"
            }
            lower.contains("leak") || lower.contains("water") -> {
                "**Ward 14 AI Advisor:** Water pressure and safety are critical! We have **$leakCount active water leaks** reported. The Municipal Water & Sanitation Board responds to critical leaks in under 4 hours. If you see flowing water, please report it immediately with a photo so they can locate the main valve."
            }
            lower.contains("status") || lower.contains("how many") || lower.contains("summary") -> {
                "**Ward 14 AI Advisor:** Currently, there are **$totalCount issues** reported in our ward. Out of these, **$potholeCount are potholes** and **$leakCount are water leaks**. Our community response rate this week is at an all-time high of **88%**! Thank you for playing your part as a local hero."
            }
            else -> {
                "**Ward 14 AI Advisor:** Hello! As your Ward 14 Advisor, I can help you understand active local repairs, municipal schedules, and civic guidelines. Feel free to ask about active potholes, leaks, safety issues, or how to level up your Civic Impact score! 🌟"
            }
        }
    }
}
