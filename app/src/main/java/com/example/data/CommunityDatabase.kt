package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "issues")
data class Issue(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val category: String, // e.g. "Pothole", "Water Leak", "Damaged Light", "Waste Pile", "Infrastructure"
    val severity: String, // e.g. "Low", "Medium", "High", "Critical"
    val status: String, // "Reported", "Under Review", "Scheduled", "Resolved"
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val photoPath: String, // Resource identifier or camera image path
    val timestamp: Long = System.currentTimeMillis(),
    val reportedBy: String,
    val upvotes: Int = 0,
    val validations: Int = 0,
    val aiRecommendation: String = "",
    val assignedArea: String = "",
    val assignedTo: String = ""
)

@Entity(tableName = "comments")
data class Comment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val issueId: Int,
    val author: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_reputation")
data class UserReputation(
    @PrimaryKey val id: Int = 1,
    val username: String = "Civic Hero",
    val points: Int = 50,
    val badge: String = "Local Observer"
)

@Dao
interface IssueDao {
    @Query("SELECT * FROM issues ORDER BY timestamp DESC")
    fun getAllIssues(): Flow<List<Issue>>

    @Query("SELECT * FROM issues WHERE id = :id")
    fun getIssueByIdFlow(id: Int): Flow<Issue?>

    @Query("SELECT * FROM issues WHERE id = :id")
    suspend fun getIssueById(id: Int): Issue?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssue(issue: Issue): Long

    @Update
    suspend fun updateIssue(issue: Issue)

    @Query("DELETE FROM issues WHERE id = :id")
    suspend fun deleteIssueById(id: Int)

    // Comments queries
    @Query("SELECT * FROM comments WHERE issueId = :issueId ORDER BY timestamp ASC")
    fun getCommentsForIssue(issueId: Int): Flow<List<Comment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: Comment)

    // User reputation queries
    @Query("SELECT * FROM user_reputation WHERE id = 1")
    fun getUserReputation(): Flow<UserReputation?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserReputation(reputation: UserReputation)
}

@Database(entities = [Issue::class, Comment::class, UserReputation::class], version = 1, exportSchema = false)
abstract class CommunityDatabase : RoomDatabase() {
    abstract fun issueDao(): IssueDao
}

data class LeaderboardUser(
    val name: String,
    val points: Int,
    val badge: String,
    val rank: String
)
