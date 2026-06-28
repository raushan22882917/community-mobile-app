package com.example.data

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

// Supabase REST DTOs
@JsonClass(generateAdapter = true)
data class IssueDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "title") val title: String,
    @Json(name = "description") val description: String,
    @Json(name = "category") val category: String,
    @Json(name = "severity") val severity: String,
    @Json(name = "status") val status: String,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "address") val address: String,
    @Json(name = "photoPath") val photoPath: String,
    @Json(name = "timestamp") val timestamp: Long,
    @Json(name = "reportedBy") val reportedBy: String,
    @Json(name = "upvotes") val upvotes: Int,
    @Json(name = "validations") val validations: Int,
    @Json(name = "aiRecommendation") val aiRecommendation: String,
    @Json(name = "assigned_area") val assignedArea: String = "",
    @Json(name = "assigned_worker") val assignedWorker: String = ""
)

@JsonClass(generateAdapter = true)
data class PartialIssueDto(
    @Json(name = "status") val status: String? = null,
    @Json(name = "upvotes") val upvotes: Int? = null,
    @Json(name = "validations") val validations: Int? = null,
    @Json(name = "aiRecommendation") val aiRecommendation: String? = null,
    @Json(name = "assigned_area") val assignedArea: String? = null,
    @Json(name = "assigned_worker") val assignedWorker: String? = null
)

@JsonClass(generateAdapter = true)
data class CommentDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "issueId") val issueId: Int,
    @Json(name = "author") val author: String,
    @Json(name = "text") val text: String,
    @Json(name = "timestamp") val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class UserReputationDto(
    @Json(name = "username") val username: String,
    @Json(name = "points") val points: Int,
    @Json(name = "badge") val badge: String
)

@JsonClass(generateAdapter = true)
data class ProfileDto(
    @Json(name = "id") val id: String,
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String,
    @Json(name = "role") val role: String,
    @Json(name = "assigned_area") val assignedArea: String = ""
)

@JsonClass(generateAdapter = true)
data class NotificationDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "type") val type: String,
    @Json(name = "title") val title: String,
    @Json(name = "message") val message: String,
    @Json(name = "timestamp") val timestamp: Long,
    @Json(name = "unread") val unread: Boolean = true,
    @Json(name = "colorType") val colorType: String = "primary"
)

// GoTrue Auth DTOs
@JsonClass(generateAdapter = true)
data class SignUpRequest(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String,
    @Json(name = "data") val data: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class SignInRequest(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    @Json(name = "access_token") val access_token: String? = null,
    @Json(name = "token_type") val token_type: String? = null,
    @Json(name = "expires_in") val expires_in: Long? = null,
    @Json(name = "user") val user: AuthUser? = null,
    @Json(name = "id") val id: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "user_metadata") val user_metadata: Map<String, @JvmSuppressWildcards Any>? = null
)

@JsonClass(generateAdapter = true)
data class AuthUser(
    @Json(name = "id") val id: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "user_metadata") val user_metadata: Map<String, @JvmSuppressWildcards Any>? = null
)

// Retrofit API Interfaces
interface SupabaseRestApi {
    @GET("issues")
    suspend fun getIssues(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "timestamp.desc"
    ): List<IssueDto>

    @POST("issues")
    suspend fun insertIssue(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body issue: IssueDto
    ): List<IssueDto>

    @PATCH("issues")
    suspend fun updateIssue(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("id") idFilter: String, // e.g. "eq.5"
        @Body issue: PartialIssueDto
    ): Response<Unit>

    @DELETE("issues")
    suspend fun deleteIssue(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("id") idFilter: String // e.g. "eq.5"
    ): Response<Unit>

    @GET("comments")
    suspend fun getComments(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("issueId") issueIdFilter: String, // e.g. "eq.5"
        @Query("select") select: String = "*",
        @Query("order") order: String = "timestamp.asc"
    ): List<CommentDto>

    @POST("comments")
    suspend fun insertComment(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body comment: CommentDto
    ): List<CommentDto>

    @GET("user_reputations")
    suspend fun getUserReputation(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("username") usernameFilter: String, // e.g. "eq.Sarah Jenkins"
        @Query("select") select: String = "*"
    ): List<UserReputationDto>

    @POST("user_reputations")
    suspend fun upsertUserReputation(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body reputation: UserReputationDto
    ): Response<Unit>

    @GET("user_reputations")
    suspend fun getTopUsers(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "points.desc",
        @Query("limit") limit: Int = 10
    ): List<UserReputationDto>

    @GET("profiles")
    suspend fun getProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("id") idFilter: String,
        @Query("select") select: String = "*"
    ): List<ProfileDto>

    @POST("profiles")
    suspend fun insertProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body profile: ProfileDto
    ): List<ProfileDto>

    @GET("notifications")
    suspend fun getNotifications(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "timestamp.desc"
    ): List<NotificationDto>

    @POST("notifications")
    suspend fun insertNotification(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body notification: NotificationDto
    ): List<NotificationDto>

    @PATCH("notifications")
    suspend fun updateNotification(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Query("id") idFilter: String,
        @Body fields: Map<String, Boolean>
    ): Response<Unit>
}

interface SupabaseAuthApi {
    @POST("signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body request: SignUpRequest
    ): AuthResponse

    @POST("token")
    suspend fun signInWithPassword(
        @Header("apikey") apiKey: String,
        @Query("grant_type") grantType: String = "password",
        @Body request: SignInRequest
    ): AuthResponse
}

object SupabaseService {
    private const val TAG = "SupabaseService"
    
    // Default fallback public credentials provided by the user
    private const val DEFAULT_URL = "https://scskhphceenayicysjyx.supabase.co"
    private const val DEFAULT_KEY = "sb_publishable_Bfo_9x5LuFCaA1XEh8I9_A_6tZVsBmq"

    var supabaseUrl: String = ""
        private set
    var supabaseKey: String = ""
        private set
        
    var isInitialized = false
        private set

    // Current logged-in user token and metadata
    var currentAccessToken: String? = null
        private set
    var currentUserEmail: String? = null
    var currentUsername: String? = null
    var currentUserRole: String? = "civilian"

    private var restApi: SupabaseRestApi? = null
    private var authApi: SupabaseAuthApi? = null

    fun initialize(context: Context) {
        if (isInitialized) return
        
        try {
            // Read from BuildConfig. Use default fallback if buildconfig has placeholders
            val configUrl = try { BuildConfig.SUPABASE_URL } catch (e: Exception) { "" }
            val configKey = try { BuildConfig.SUPABASE_ANON_KEY } catch (e: Exception) { "" }

            supabaseUrl = if (configUrl.isNotBlank() && configUrl != "YOUR_SUPABASE_URL") {
                configUrl.trim().removeSuffix("/")
            } else {
                DEFAULT_URL
            }

            supabaseKey = if (configKey.isNotBlank() && configKey != "YOUR_SUPABASE_ANON_KEY") {
                configKey.trim()
            } else {
                DEFAULT_KEY
            }

            if (supabaseUrl.isEmpty() || supabaseKey.isEmpty()) {
                Log.w(TAG, "Supabase credentials missing or invalid. Running in offline fallback.")
                return
            }

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            val restRetrofit = Retrofit.Builder()
                .baseUrl("$supabaseUrl/rest/v1/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()

            val authRetrofit = Retrofit.Builder()
                .baseUrl("$supabaseUrl/auth/v1/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()

            restApi = restRetrofit.create(SupabaseRestApi::class.java)
            authApi = authRetrofit.create(SupabaseAuthApi::class.java)
            isInitialized = true
            
            Log.d(TAG, "Supabase Service initialized successfully on URL: $supabaseUrl")
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing Supabase Service", e)
        }
    }

    private fun getAuthHeader(): String {
        return currentAccessToken?.let { "Bearer $it" } ?: "Bearer $supabaseKey"
    }

    // AUTH ACTIONS
    suspend fun login(email: String, password: String): AuthResponse? {
        val api = authApi ?: return null
        return try {
            val response = api.signInWithPassword(apiKey = supabaseKey, request = SignInRequest(email, password))
            currentAccessToken = response.access_token
            currentUserEmail = response.user?.email ?: email
            currentUsername = response.user?.user_metadata?.get("username")?.toString() ?: email.substringBefore("@")
            
            val userId = response.user?.id ?: response.id ?: ""
            if (userId.isNotEmpty()) {
                var profile = getProfileByUserId(userId)
                if (profile == null) {
                    val metadataRole = response.user?.user_metadata?.get("role")?.toString() ?: "civilian"
                    val metadataUsername = response.user?.user_metadata?.get("username")?.toString() ?: email.substringBefore("@")
                    val newProfile = ProfileDto(
                        id = userId,
                        username = metadataUsername,
                        email = email,
                        role = metadataRole
                    )
                    try {
                        profile = insertProfile(newProfile)
                        Log.d(TAG, "Automatic profile created for user $userId upon login: $newProfile")
                    } catch (pe: Exception) {
                        Log.e(TAG, "Failed to automatically create profile for user $userId upon login", pe)
                    }
                }
                currentUserRole = profile?.role ?: "civilian"
                currentUsername = profile?.username ?: currentUsername
            } else {
                currentUserRole = "civilian"
            }
            Log.d(TAG, "Login successful: $currentUserEmail, role: $currentUserRole, username: $currentUsername")
            response
        } catch (e: Exception) {
            Log.e(TAG, "Login error", e)
            throw e
        }
    }

    suspend fun signup(username: String, email: String, password: String, role: String = "civilian"): AuthResponse? {
        val api = authApi ?: return null
        return try {
            val response = api.signUp(
                apiKey = supabaseKey,
                request = SignUpRequest(
                    email = email,
                    password = password,
                    data = mapOf("username" to username, "role" to role)
                )
            )
            val userId = response.user?.id ?: response.id
            if (response.access_token != null) {
                currentAccessToken = response.access_token
                currentUserEmail = response.user?.email ?: email
                currentUsername = response.user?.user_metadata?.get("username")?.toString() ?: username
                currentUserRole = role
            } else {
                currentUserEmail = response.email ?: email
                currentUsername = response.user_metadata?.get("username")?.toString() ?: username
                currentUserRole = role
            }
            
            if (userId != null) {
                try {
                    insertProfile(ProfileDto(id = userId, username = username, email = email, role = role))
                } catch (pe: Exception) {
                    Log.e(TAG, "Error inserting profile upon signup", pe)
                }
            }
            Log.d(TAG, "Signup successful: $currentUserEmail, access_token present: ${response.access_token != null}, role: $currentUserRole")
            response
        } catch (e: Exception) {
            Log.e(TAG, "Signup error", e)
            throw e
        }
    }

    fun logout() {
        currentAccessToken = null
        currentUserEmail = null
        currentUsername = null
        currentUserRole = null
    }

    suspend fun getProfileByUserId(userId: String): ProfileDto? {
        val api = restApi ?: return null
        return try {
            val profiles = api.getProfile(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                idFilter = "eq.$userId"
            )
            profiles.firstOrNull()
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching profile for user $userId", e)
            null
        }
    }

    suspend fun insertProfile(profile: ProfileDto): ProfileDto? {
        val api = restApi ?: return null
        return try {
            val profiles = api.insertProfile(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                profile = profile
            )
            profiles.firstOrNull()
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting profile", e)
            null
        }
    }

    // DATABASE ACTIONS
    suspend fun getIssues(): List<Issue> {
        val api = restApi ?: return emptyList()
        return try {
            val dtos = api.getIssues(apiKey = supabaseKey, authorization = getAuthHeader())
            dtos.map { it.toDomain() }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching issues from Supabase", e)
            emptyList()
        }
    }

    suspend fun insertIssue(issue: Issue): Issue? {
        val api = restApi ?: return null
        return try {
            val dtos = api.insertIssue(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                issue = issue.toDto()
            )
            dtos.firstOrNull()?.toDomain()
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting issue to Supabase", e)
            null
        }
    }

    suspend fun updateIssue(issue: Issue) {
        val api = restApi ?: return
        try {
            api.updateIssue(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                idFilter = "eq.${issue.id}",
                issue = PartialIssueDto(
                    status = issue.status,
                    upvotes = issue.upvotes,
                    validations = issue.validations,
                    aiRecommendation = issue.aiRecommendation,
                    assignedArea = issue.assignedArea,
                    assignedWorker = issue.assignedTo
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error updating issue on Supabase", e)
        }
    }

    suspend fun deleteIssue(id: Int) {
        val api = restApi ?: return
        try {
            api.deleteIssue(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                idFilter = "eq.$id"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting issue on Supabase", e)
        }
    }

    suspend fun getComments(issueId: Int): List<Comment> {
        val api = restApi ?: return emptyList()
        return try {
            val dtos = api.getComments(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                issueIdFilter = "eq.$issueId"
            )
            dtos.map { it.toDomain() }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching comments from Supabase", e)
            emptyList()
        }
    }

    suspend fun insertComment(comment: Comment): Comment? {
        val api = restApi ?: return null
        return try {
            val dtos = api.insertComment(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                comment = comment.toDto()
            )
            dtos.firstOrNull()?.toDomain()
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting comment to Supabase", e)
            null
        }
    }

    suspend fun getUserReputation(username: String): UserReputation? {
        val api = restApi ?: return null
        return try {
            val dtos = api.getUserReputation(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                usernameFilter = "eq.$username"
            )
            dtos.firstOrNull()?.toDomain()
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching user reputation from Supabase", e)
            null
        }
    }

    suspend fun saveUserReputation(reputation: UserReputation) {
        val api = restApi ?: return
        try {
            api.upsertUserReputation(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                reputation = reputation.toDto()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error upserting user reputation to Supabase", e)
        }
    }

    suspend fun getTopUsers(): List<LeaderboardUser> {
        val api = restApi ?: return emptyList()
        return try {
            val dtos = api.getTopUsers(apiKey = supabaseKey, authorization = getAuthHeader())
            dtos.mapIndexed { index, dto ->
                val rank = when (index) {
                    0 -> "1st"
                    1 -> "2nd"
                    2 -> "3rd"
                    else -> "${index + 1}th"
                }
                LeaderboardUser(dto.username, dto.points, dto.badge, rank)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching top users from Supabase", e)
            emptyList()
        }
    }

    suspend fun getNotifications(): List<NotificationDto> {
        val api = restApi ?: return emptyList()
        return try {
            api.getNotifications(apiKey = supabaseKey, authorization = getAuthHeader())
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching notifications from Supabase", e)
            emptyList()
        }
    }

    suspend fun insertNotification(notification: NotificationDto): NotificationDto? {
        val api = restApi ?: return null
        return try {
            val results = api.insertNotification(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                notification = notification
            )
            results.firstOrNull()
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting notification to Supabase", e)
            null
        }
    }

    suspend fun markNotificationAsRead(id: Int) {
        val api = restApi ?: return
        try {
            api.updateNotification(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                idFilter = "eq.$id",
                fields = mapOf("unread" to false)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error marking notification as read on Supabase", e)
        }
    }

    suspend fun markAllNotificationsAsRead() {
        val api = restApi ?: return
        try {
            api.updateNotification(
                apiKey = supabaseKey,
                authorization = getAuthHeader(),
                idFilter = "neq.0",
                fields = mapOf("unread" to false)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error marking all notifications as read on Supabase", e)
        }
    }
}

// Extension Conversions DTO <-> Domain Models
fun IssueDto.toDomain(): Issue = Issue(
    id = id ?: 0,
    title = title,
    description = description,
    category = category,
    severity = severity,
    status = status,
    latitude = latitude,
    longitude = longitude,
    address = address,
    photoPath = photoPath,
    timestamp = timestamp,
    reportedBy = reportedBy,
    upvotes = upvotes,
    validations = validations,
    aiRecommendation = aiRecommendation,
    assignedArea = assignedArea,
    assignedTo = assignedWorker
)

fun Issue.toDto(): IssueDto = IssueDto(
    id = if (id == 0) null else id,
    title = title,
    description = description,
    category = category,
    severity = severity,
    status = status,
    latitude = latitude,
    longitude = longitude,
    address = address,
    photoPath = photoPath,
    timestamp = timestamp,
    reportedBy = reportedBy,
    upvotes = upvotes,
    validations = validations,
    aiRecommendation = aiRecommendation,
    assignedArea = assignedArea,
    assignedWorker = assignedTo
)

fun CommentDto.toDomain(): Comment = Comment(
    id = id ?: 0,
    issueId = issueId,
    author = author,
    text = text,
    timestamp = timestamp
)

fun Comment.toDto(): CommentDto = CommentDto(
    id = if (id == 0) null else id,
    issueId = issueId,
    author = author,
    text = text,
    timestamp = timestamp
)

fun UserReputationDto.toDomain(): UserReputation = UserReputation(
    id = 1,
    username = username,
    points = points,
    badge = badge
)

fun UserReputation.toDto(): UserReputationDto = UserReputationDto(
    username = username,
    points = points,
    badge = badge
)
