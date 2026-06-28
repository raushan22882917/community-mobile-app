package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

class IssueRepository(private val issueDao: IssueDao) {

    val allIssues: Flow<List<Issue>> = issueDao.getAllIssues()

    fun getIssueByIdFlow(id: Int): Flow<Issue?> = issueDao.getIssueByIdFlow(id)

    suspend fun getIssueById(id: Int): Issue? = issueDao.getIssueById(id)

    fun getCommentsForIssue(issueId: Int): Flow<List<Comment>> = issueDao.getCommentsForIssue(issueId)

    val userReputation: Flow<UserReputation?> = issueDao.getUserReputation()

    suspend fun insertIssue(issue: Issue): Long {
        val id = issueDao.insertIssue(issue)
        val finalIssue = if (issue.id == 0) issue.copy(id = id.toInt()) else issue
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.insertIssue(finalIssue)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return id
    }

    suspend fun updateIssue(issue: Issue) {
        issueDao.updateIssue(issue)
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.updateIssue(issue)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun deleteIssueById(id: Int) {
        issueDao.deleteIssueById(id)
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.deleteIssue(id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun insertComment(comment: Comment) {
        val commentsList = issueDao.getCommentsForIssue(comment.issueId).firstOrNull() ?: emptyList()
        val nextId = (commentsList.maxOfOrNull { it.id } ?: 0) + 1
        val finalComment = comment.copy(id = nextId)
        issueDao.insertComment(finalComment)
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.insertComment(finalComment)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun syncFirebaseIssues() {
        if (!SupabaseService.isInitialized) return
        try {
            val sbIssues = SupabaseService.getIssues()
            for (issue in sbIssues) {
                issueDao.insertIssue(issue)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun syncCommentsForIssue(issueId: Int) {
        if (!SupabaseService.isInitialized) return
        try {
            val sbComments = SupabaseService.getComments(issueId)
            for (comment in sbComments) {
                issueDao.insertComment(comment)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun updateReputationPoints(pointsToAdd: Int) {
        val currentRep = issueDao.getUserReputation().firstOrNull() ?: UserReputation()
        val newPoints = currentRep.points + pointsToAdd
        val newBadge = when {
            newPoints < 100 -> "Local Observer"
            newPoints in 100..249 -> "Civic Defender"
            newPoints in 250..499 -> "Urban Caretaker"
            else -> "Master Problem Solver"
        }
        val updatedRep = currentRep.copy(points = newPoints, badge = newBadge)
        issueDao.insertUserReputation(updatedRep)
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.saveUserReputation(updatedRep)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun setUsername(newName: String) {
        val currentRep = issueDao.getUserReputation().firstOrNull() ?: UserReputation()
        val updatedRep = currentRep.copy(username = newName)
        issueDao.insertUserReputation(updatedRep)
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.saveUserReputation(updatedRep)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun setFullReputation(username: String, points: Int, badge: String) {
        val rep = UserReputation(id = 1, username = username, points = points, badge = badge)
        issueDao.insertUserReputation(rep)
        if (SupabaseService.isInitialized) {
            try {
                SupabaseService.saveUserReputation(rep)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun initializeDefaultReputation() {
        val currentRep = issueDao.getUserReputation().firstOrNull()
        if (currentRep == null) {
            issueDao.insertUserReputation(UserReputation())
        }
    }
}
