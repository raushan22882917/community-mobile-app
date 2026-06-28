package com.example.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CivicQuest(
    val id: Int,
    val title: String,
    val description: String,
    val pointsReward: Int,
    val isCompleted: Boolean = false,
    val iconName: String
)

data class CivicPoll(
    val id: Int,
    val question: String,
    val options: List<String>,
    val votes: List<Int>,
    val totalVotes: Int,
    val userVotedOptionIndex: Int? = null
)

data class CivicReward(
    val id: Int,
    val title: String,
    val description: String,
    val pointCost: Int,
    val isRedeemed: Boolean = false,
    val couponCode: String? = null
)

class CommunityViewModel(private val repository: IssueRepository) : ViewModel() {

    // All reported issues in the community
    val issues: StateFlow<List<Issue>> = repository.allIssues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Currently logged-in citizen's reputation details
    val reputation: StateFlow<UserReputation?> = repository.userReputation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Real-time top users stream for leaderboard
    val topUsers: StateFlow<List<LeaderboardUser>> = combine(
        repository.allIssues,
        repository.userReputation
    ) { allIssues, userRepState ->
        val currentRep = userRepState ?: UserReputation(username = "Civic Hero", points = 50, badge = "Local Observer")
        
        // Group reported issues by reporter's name (excluding blank ones)
        val reporterGroups = allIssues
            .filter { it.reportedBy.isNotBlank() }
            .groupBy { it.reportedBy }

        // Map each unique reporter to a LeaderboardUser
        val dynamicUsers = reporterGroups.map { (name, userIssues) ->
            // Calculate points: 20 points per issue report, plus sum of upvotes/validations (say 2 points per upvote)
            val issuePoints = userIssues.size * 20 + userIssues.sumOf { it.upvotes * 2 }
            val finalPoints = if (name == currentRep.username) {
                // Merge with actual logged-in user points
                maxOf(currentRep.points, issuePoints)
            } else {
                issuePoints
            }

            val badge = when {
                finalPoints >= 250 -> "Urban Caretaker 🌳"
                finalPoints >= 100 -> "Civic Defender 🛡️"
                else -> "Local Observer 👁️"
            }

            LeaderboardUser(
                name = name,
                points = finalPoints,
                badge = badge,
                rank = "" // Calculated below after sorting
            )
        }.toMutableList()

        // Ensure the current user is on the leaderboard
        if (dynamicUsers.none { it.name == currentRep.username }) {
            val userBadge = when {
                currentRep.points >= 250 -> "Urban Caretaker 🌳"
                currentRep.points >= 100 -> "Civic Defender 🛡️"
                else -> "Local Observer 👁️"
            }
            dynamicUsers.add(
                LeaderboardUser(
                    name = currentRep.username,
                    points = currentRep.points,
                    badge = userBadge,
                    rank = ""
                )
            )
        }

        // Add procedural base contributors so the board remains populated and realistic
        val defaultContributors = listOf(
            Pair("Sarah Jenkins", 150),
            Pair("Robert Chen", 120),
            Pair("Maya Sharma", 80),
            Pair("Marcus Vance", 40)
        )
        defaultContributors.forEach { (name, basePts) ->
            if (dynamicUsers.none { it.name == name } && name != currentRep.username) {
                val helperBadge = when {
                    basePts >= 250 -> "Urban Caretaker 🌳"
                    basePts >= 100 -> "Civic Defender 🛡️"
                    else -> "Local Observer 👁️"
                }
                dynamicUsers.add(
                    LeaderboardUser(
                        name = name,
                        points = basePts,
                        badge = helperBadge,
                        rank = ""
                    )
                )
            }
        }

        // Sort descending by points
        val sortedUsers = dynamicUsers.sortedByDescending { it.points }

        // Assign ordinal rank suffix
        sortedUsers.mapIndexed { index, u ->
            val suffix = when (val r = index + 1) {
                1 -> "1st"
                2 -> "2nd"
                3 -> "3rd"
                else -> "${r}th"
            }
            u.copy(rank = suffix)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Current screen navigation or selected details
    private val _selectedIssueId = MutableStateFlow<Int?>(null)
    val selectedIssueId: StateFlow<Int?> = _selectedIssueId.asStateFlow()

    val selectedIssue: StateFlow<Issue?> = _selectedIssueId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.getIssueByIdFlow(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedIssueComments: StateFlow<List<Comment>> = _selectedIssueId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getCommentsForIssue(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // AI analyzing status indicator
    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    // User role tracking
    private val _currentUserRole = MutableStateFlow("civilian")
    val currentUserRole: StateFlow<String> = _currentUserRole.asStateFlow()

    // Active Civic Quests
    private val _quests = MutableStateFlow(
        listOf(
            CivicQuest(1, "First Responder", "Report an active issue in your neighborhood", 30, false, "Report"),
            CivicQuest(2, "Eye of the Community", "Upvote or validate a hazard reported by another citizen", 15, false, "Upvote"),
            CivicQuest(3, "Local Consensus", "Cast your vote in the active municipal planning poll", 15, false, "Poll"),
            CivicQuest(4, "AI Auditor", "Consult the AI Advisor about ward priority issues", 20, false, "Chat")
        )
    )
    val quests: StateFlow<List<CivicQuest>> = _quests.asStateFlow()

    // Community Planning Polls
    private val _polls = MutableStateFlow(
        listOf(
            CivicPoll(
                id = 1,
                question = "Where should the ward prioritize building a new green corridor / cycling lane?",
                options = listOf("Oak Boulevard Bypass", "Southside Lake Promenade", "Downtown Civic Plaza Connection"),
                votes = listOf(145, 238, 92),
                totalVotes = 475
            ),
            CivicPoll(
                id = 2,
                question = "Which neighborhood improvement project should receive our Q3 matching budget?",
                options = listOf("Solar Streetlight Upgrades", "Rainwater Harvesting Inlets", "Community Compost Stations"),
                votes = listOf(312, 185, 243),
                totalVotes = 740
            )
        )
    )
    val polls: StateFlow<List<CivicPoll>> = _polls.asStateFlow()

    // Rewards Shop Redemptions
    private val _rewards = MutableStateFlow(
        listOf(
            CivicReward(1, "Central Park Tree Planting", "Sponsor and plant a native maple tree in Ward 14 in your name.", 100),
            CivicReward(2, "One-Day Bus Pass", "Free transit pass for any municipal bus or train route.", 150),
            CivicReward(3, "Community Garden Starter Kit", "Includes organic soil, local herb seeds, and biodegradable planters.", 80),
            CivicReward(4, "Civic Hero Premium Merch", "An eco-friendly canvas tote bag with the Civic Hero crest.", 250)
        )
    )
    val rewards: StateFlow<List<CivicReward>> = _rewards.asStateFlow()

    private val _dbNotifications = MutableStateFlow<List<com.example.data.NotificationDto>>(emptyList())
    val dbNotifications: StateFlow<List<com.example.data.NotificationDto>> = _dbNotifications.asStateFlow()

    fun fetchNotifications() {
        if (com.example.data.SupabaseService.isInitialized) {
            viewModelScope.launch {
                val list = com.example.data.SupabaseService.getNotifications()
                _dbNotifications.value = list
            }
        }
    }

    fun markNotificationAsRead(id: Int) {
        viewModelScope.launch {
            if (com.example.data.SupabaseService.isInitialized) {
                com.example.data.SupabaseService.markNotificationAsRead(id)
                _dbNotifications.value = _dbNotifications.value.map {
                    if (it.id == id) it.copy(unread = false) else it
                }
            }
        }
    }

    fun markAllNotificationsAsRead() {
        viewModelScope.launch {
            if (com.example.data.SupabaseService.isInitialized) {
                com.example.data.SupabaseService.markAllNotificationsAsRead()
                _dbNotifications.value = _dbNotifications.value.map {
                    it.copy(unread = false)
                }
            }
        }
    }

    fun completeQuest(questId: Int) {
        val currentQuests = _quests.value
        val quest = currentQuests.find { it.id == questId } ?: return
        if (quest.isCompleted) return
        
        _quests.value = currentQuests.map {
            if (it.id == questId) it.copy(isCompleted = true) else it
        }
        
        viewModelScope.launch {
            repository.updateReputationPoints(quest.pointsReward)
        }
    }

    fun voteInPoll(pollId: Int, optionIndex: Int) {
        val currentPolls = _polls.value
        val poll = currentPolls.find { it.id == pollId } ?: return
        if (poll.userVotedOptionIndex != null) return
        
        _polls.value = currentPolls.map { p ->
            if (p.id == pollId) {
                val newVotes = p.votes.mapIndexed { idx, v -> if (idx == optionIndex) v + 1 else v }
                p.copy(
                    votes = newVotes,
                    totalVotes = p.totalVotes + 1,
                    userVotedOptionIndex = optionIndex
                )
            } else p
        }
        
        completeQuest(3)
        
        viewModelScope.launch {
            repository.updateReputationPoints(15)
        }
    }

    fun redeemReward(rewardId: Int) {
        val currentRewards = _rewards.value
        val reward = currentRewards.find { it.id == rewardId } ?: return
        if (reward.isRedeemed) return
        
        viewModelScope.launch {
            val rep = repository.userReputation.firstOrNull() ?: return@launch
            if (rep.points >= reward.pointCost) {
                repository.updateReputationPoints(-reward.pointCost)
                val code = "HERO-" + (1000..9999).random().toString() + "-" + listOf("A", "B", "C", "X", "Y", "Z").shuffled().take(3).joinToString("")
                _rewards.value = currentRewards.map { r ->
                    if (r.id == rewardId) r.copy(isRedeemed = true, couponCode = code) else r
                }
            }
        }
    }

    init {
        _currentUserRole.value = com.example.data.SupabaseService.currentUserRole ?: "civilian"
        viewModelScope.launch {
            repository.initializeDefaultReputation()
            if (com.example.data.SupabaseService.isInitialized) {
                // Sync issues in real-time from Supabase
                launch {
                    repository.syncFirebaseIssues()
                }
                // Fetch Supabase notifications
                launch {
                    fetchNotifications()
                }
            } else {
                // Seed default data if database is completely empty and no Supabase is configured
                issues.take(1).collect { list ->
                    if (list.isEmpty()) {
                        seedDefaultIssues()
                    }
                }
            }
        }
    }

    fun selectIssue(issueId: Int?) {
        _selectedIssueId.value = issueId
        if (issueId != null && com.example.data.SupabaseService.isInitialized) {
            viewModelScope.launch {
                repository.syncCommentsForIssue(issueId)
            }
        }
    }

    fun reportIssue(
        title: String,
        description: String,
        latitude: Double,
        longitude: Double,
        address: String,
        presetPhotoPath: String,
        reportedBy: String,
        userSeverity: String = "Medium"
    ) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            // Call Gemini REST API for automated categorization, severity, and response mapping
            val analysis = GeminiService.analyzeDescription(description)
            _isAnalyzing.value = false

            val finalCategory = analysis?.category ?: "Other"
            val finalSeverity = if (userSeverity != "Medium") userSeverity else (analysis?.severity ?: "Medium")
            val authority = analysis?.responsibleAuthority ?: "Municipal Council"
            val action = analysis?.recommendedAction ?: "Dispatching inspection crew."
            val urgency = when (finalSeverity) {
                "Critical" -> 95
                "High" -> 80
                "Medium" -> 55
                else -> 35
            }

            val issue = Issue(
                title = title,
                description = description,
                category = finalCategory,
                severity = finalSeverity,
                status = "Reported",
                latitude = latitude,
                longitude = longitude,
                address = address,
                photoPath = presetPhotoPath,
                reportedBy = reportedBy,
                aiRecommendation = "[$authority] $action (Urgency: $urgency/100)"
            )

            repository.insertIssue(issue)
            // Reward points for filing a civic report!
            repository.updateReputationPoints(20)
            completeQuest(1)

            if (com.example.data.SupabaseService.isInitialized) {
                try {
                    com.example.data.SupabaseService.insertNotification(
                        com.example.data.NotificationDto(
                            type = "New Issue",
                            title = "Hazard Filed: $title",
                            message = "A new $finalCategory concern was reported at $address. Priority: $finalSeverity.",
                            timestamp = System.currentTimeMillis(),
                            unread = true,
                            colorType = "primary"
                        )
                    )
                    fetchNotifications()
                } catch (e: Exception) {
                    android.util.Log.e("CommunityViewModel", "Error posting notification to Supabase", e)
                }
            }
        }
    }

    fun upvoteIssue(issueId: Int) {
        viewModelScope.launch {
            val issue = repository.getIssueById(issueId) ?: return@launch
            val updated = issue.copy(upvotes = issue.upvotes + 1)
            repository.updateIssue(updated)
            // Reward reporter for receiving community support, and the voter for participating
            repository.updateReputationPoints(2)
            completeQuest(2)
        }
    }

    fun validateIssue(issueId: Int, asActive: Boolean) {
        viewModelScope.launch {
            val issue = repository.getIssueById(issueId) ?: return@launch
            val updated = if (asActive) {
                issue.copy(validations = issue.validations + 1)
            } else {
                // If marking as resolved, increase validations and change status if it passes a limit
                val newVal = issue.validations + 1
                val newStatus = if (newVal >= 3) "Resolved" else "Under Review"
                issue.copy(validations = newVal, status = newStatus)
            }
            repository.updateIssue(updated)
            // Reward citizen points for validation
            repository.updateReputationPoints(5)
            completeQuest(2)
        }
    }

    fun addComment(issueId: Int, text: String, author: String) {
        viewModelScope.launch {
            val comment = Comment(issueId = issueId, text = text, author = author)
            repository.insertComment(comment)
            // Reward points for collaborative engagement
            repository.updateReputationPoints(5)
        }
    }

    fun updateUsername(newName: String) {
        viewModelScope.launch {
            repository.setUsername(newName)
        }
    }

    // Auth States
    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating: StateFlow<Boolean> = _isAuthenticating.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    fun loginWithSupabase(email: String, password: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            _authError.value = null
            
            if (!com.example.data.SupabaseService.isInitialized) {
                // Offline sandbox mode fallback
                val nameToUse = email.substringBefore("@").replaceFirstChar { it.uppercase() }
                loginUser(nameToUse)
                _isAuthenticating.value = false
                onComplete(true)
                return@launch
            }
            
            try {
                val response = com.example.data.SupabaseService.login(email, password)
                if (response != null) {
                    val displayName = com.example.data.SupabaseService.currentUsername ?: email.substringBefore("@")
                    // Load remote reputation or create default
                    val remoteRep = com.example.data.SupabaseService.getUserReputation(displayName)
                    if (remoteRep != null) {
                        repository.setFullReputation(remoteRep.username, remoteRep.points, remoteRep.badge)
                    } else {
                        val newRep = UserReputation(username = displayName, points = 50, badge = "Local Observer")
                        com.example.data.SupabaseService.saveUserReputation(newRep)
                        repository.setFullReputation(newRep.username, newRep.points, newRep.badge)
                    }
                    _currentUserRole.value = com.example.data.SupabaseService.currentUserRole ?: "civilian"
                    onComplete(true)
                } else {
                    _authError.value = "Authentication failed."
                    onComplete(false)
                }
            } catch (e: Exception) {
                _authError.value = e.localizedMessage ?: "Invalid email or password."
                onComplete(false)
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun signupWithSupabase(username: String, email: String, password: String, role: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            _authError.value = null
            
            if (!com.example.data.SupabaseService.isInitialized) {
                // Offline sandbox mode fallback
                signupUser(username)
                _isAuthenticating.value = false
                onComplete(true)
                return@launch
            }
            
            try {
                val response = com.example.data.SupabaseService.signup(username, email, password, role)
                if (response != null) {
                    if (response.access_token != null) {
                        // Save user reputation to Supabase
                        val newRep = UserReputation(username = username, points = 50, badge = "Local Observer")
                        com.example.data.SupabaseService.saveUserReputation(newRep)
                        repository.setFullReputation(username, 50, "Local Observer")
                        _currentUserRole.value = role
                        onComplete(true)
                    } else {
                        _authError.value = "Signup successful! Please check your email to confirm your account before logging in."
                        onComplete(false)
                    }
                } else {
                    _authError.value = "User creation failed."
                    onComplete(false)
                }
            } catch (e: Exception) {
                _authError.value = e.localizedMessage ?: "Failed to sign up."
                onComplete(false)
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun loginUser(username: String) {
        viewModelScope.launch {
            val (points, badge) = when (username.trim()) {
                "Sarah Jenkins" -> Pair(480, "Urban Caretaker 🌳")
                "Robert Chen" -> Pair(395, "Civic Defender 🛡️")
                "Maya Sharma" -> Pair(320, "Civic Defender 🛡️")
                "Marcus Vance" -> Pair(240, "Local Observer 👁️")
                "Elena Rostova" -> Pair(185, "Local Observer 👁️")
                else -> Pair(85, "Local Observer")
            }
            repository.setFullReputation(username.trim(), points, badge)
        }
    }

    fun signupUser(username: String) {
        viewModelScope.launch {
            repository.setFullReputation(username.trim(), 50, "Local Observer")
        }
    }

    fun markStatus(issueId: Int, newStatus: String) {
        viewModelScope.launch {
            val issue = repository.getIssueById(issueId) ?: return@launch
            repository.updateIssue(issue.copy(status = newStatus))
            if (newStatus == "Resolved") {
                // Large bonus for contributing to resolution validation
                repository.updateReputationPoints(15)
            }
            if (com.example.data.SupabaseService.isInitialized) {
                try {
                    com.example.data.SupabaseService.insertNotification(
                        com.example.data.NotificationDto(
                            type = "Status Update",
                            title = "Issue Status: $newStatus",
                            message = "The issue '${issue.title}' has been updated to '$newStatus'.",
                            timestamp = System.currentTimeMillis(),
                            unread = true,
                            colorType = if (newStatus == "Resolved") "success" else "primary"
                        )
                    )
                    fetchNotifications()
                } catch (e: Exception) {
                    android.util.Log.e("CommunityViewModel", "Error posting status update notification to Supabase", e)
                }
            }
        }
    }

    fun changeUserRole(role: String) {
        _currentUserRole.value = role
        com.example.data.SupabaseService.currentUserRole = role
        // Also post a notification about reputation update or role assignment
        if (com.example.data.SupabaseService.isInitialized) {
            viewModelScope.launch {
                try {
                    com.example.data.SupabaseService.insertNotification(
                        com.example.data.NotificationDto(
                            type = "Reputation Update",
                            title = "Role Switched",
                            message = "Your active access role has been changed to $role.",
                            timestamp = System.currentTimeMillis(),
                            unread = true,
                            colorType = "info"
                        )
                    )
                    fetchNotifications()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun assignIssueArea(issueId: Int, area: String, worker: String) {
        viewModelScope.launch {
            val issue = repository.getIssueById(issueId) ?: return@launch
            val updated = issue.copy(assignedArea = area, assignedTo = worker)
            repository.updateIssue(updated)
            
            // Post a real-time notification
            if (com.example.data.SupabaseService.isInitialized) {
                try {
                    com.example.data.SupabaseService.insertNotification(
                        com.example.data.NotificationDto(
                            type = "AI Predictive Alert",
                            title = "Task Assigned",
                            message = "Issue '${issue.title}' has been assigned to zone '$area' and worker '$worker'.",
                            timestamp = System.currentTimeMillis(),
                            unread = true,
                            colorType = "primary"
                        )
                    )
                    fetchNotifications()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun deleteIssueById(id: Int) {
        viewModelScope.launch {
            repository.deleteIssueById(id)
        }
    }

    private suspend fun seedDefaultIssues() {
        val seedData = listOf(
            Issue(
                title = "Dangerous Main Street Pothole",
                description = "Massive pothole near the intersection. It is causing cars to swerve and could easily damage tires or cause a serious crash.",
                category = "Pothole",
                severity = "High",
                status = "Under Review",
                latitude = 37.7749,
                longitude = -122.4194,
                address = "124 Main Street, Downtown Sector",
                photoPath = "pothole",
                reportedBy = "Sarah Jenkins",
                upvotes = 18,
                validations = 4,
                aiRecommendation = "[Department of Public Works] Fill sub-base, patch with hot asphalt, and roller seal. (Urgency: 80/100)"
            ),
            Issue(
                title = "Water Leak Flooding Sidewalk",
                description = "High pressure water pipe leak spraying onto the pedestrian lane. Wasting fresh water and creating a slippery walking hazard.",
                category = "Water Leak",
                severity = "Critical",
                status = "Scheduled",
                latitude = 37.7833,
                longitude = -122.4167,
                address = "405 Pine Ave, North Springs",
                photoPath = "water_leak",
                reportedBy = "Robert Chen",
                upvotes = 25,
                validations = 8,
                aiRecommendation = "[Municipal Water Agency] Excavate walkway, repair fractured copper pipe coupling, restore paving. (Urgency: 92/100)"
            ),
            Issue(
                title = "Dark Streetlight on Corner",
                description = "The streetlight has been dead for over a week. The block is pitch black at night, making residents feel highly unsafe walking back from work.",
                category = "Damaged Light",
                severity = "Medium",
                status = "Reported",
                latitude = 37.7599,
                longitude = -122.4368,
                address = "89 Oak Boulevard, Westside Village",
                photoPath = "street_light",
                reportedBy = "Elena Rostova",
                upvotes = 7,
                validations = 2,
                aiRecommendation = "[City Electrical & Power Division] Replace burnt-out sodium vapor bulb with modern LED fixture. (Urgency: 55/100)"
            ),
            Issue(
                title = "Illegal Garbage Dumping",
                description = "A large collection of old furniture, cardboard boxes, and household plastic bags has been dumped in the back alleyway.",
                category = "Waste Pile",
                severity = "Medium",
                status = "Resolved",
                latitude = 37.7648,
                longitude = -122.4211,
                address = "Alleyway behind 322 Elm St, Eastside",
                photoPath = "garbage",
                reportedBy = "Marcus Vance",
                upvotes = 12,
                validations = 5,
                aiRecommendation = "[Environmental Services] Dispatch heavy trash pickup truck and schedule sweeping crews. (Urgency: 65/100)"
            )
        )

        for (issue in seedData) {
            repository.insertIssue(issue)
        }
    }
}

class CommunityViewModelFactory(private val repository: IssueRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CommunityViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CommunityViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
