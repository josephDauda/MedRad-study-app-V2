package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.CourseLibraryEntity
import com.example.data.local.entity.ExamAttemptEntity
import com.example.data.local.entity.ExamEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.StudyMaterialEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.TopicEntity
import com.example.data.local.entity.UserEntity
import com.example.data.repository.AcademicRepository
import com.example.data.repository.AdminDashboardStats
import com.example.data.repository.AdminRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CbtRepository
import com.example.data.repository.SubscriptionPlan
import com.example.data.repository.SubscriptionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.example.data.sync.CloudSyncManager
import com.example.data.sync.MockCardConfig
import com.example.data.util.LevelClassifier

sealed interface UiState<out T> {
  data object Idle : UiState<Nothing>
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

class AuthViewModel(
  private val authRepository: AuthRepository
) : ViewModel() {
  val currentUser: StateFlow<UserEntity?> = authRepository.currentUser
    .stateIn(viewModelScope, SharingStarted.Eagerly, authRepository.getCurrentUserSnapshot())

  val isSessionChecked: StateFlow<Boolean> = authRepository.isSessionChecked

  private val _authActionState = MutableStateFlow<UiState<UserEntity>>(UiState.Idle)
  val authActionState: StateFlow<UiState<UserEntity>> = _authActionState.asStateFlow()

  private val _resetPasswordState = MutableStateFlow<UiState<String>>(UiState.Idle)
  val resetPasswordState: StateFlow<UiState<String>> = _resetPasswordState.asStateFlow()

  init {
    viewModelScope.launch {
      authRepository.checkExistingSession()
    }
  }

  fun login(email: String, pass: String) {
    if (email.isBlank() || pass.isBlank()) {
      _authActionState.value = UiState.Error("Please enter both email and password.")
      return
    }
    viewModelScope.launch {
      _authActionState.value = UiState.Loading
      val result = authRepository.login(email, pass)
      result.fold(
        onSuccess = { user -> _authActionState.value = UiState.Success(user) },
        onFailure = { err -> _authActionState.value = UiState.Error(err.message ?: "Authentication failed") }
      )
    }
  }

  fun startGoogleOAuth(context: android.content.Context) {
    try {
      _authActionState.value = UiState.Loading
      val oauthUrl = authRepository.getGoogleOAuthUrl()
      val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(oauthUrl)).apply {
        flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
      }
      context.startActivity(browserIntent)
    } catch (e: Exception) {
      _authActionState.value = UiState.Error("Unable to open browser for Google authentication: ${e.message}")
    }
  }

  fun loginWithGoogle(email: String, fullName: String = "Student", idToken: String? = null) {
    if (email.isBlank() || !email.contains("@")) {
      _authActionState.value = UiState.Error("Please enter a valid Google/Gmail account.")
      return
    }
    viewModelScope.launch {
      _authActionState.value = UiState.Loading
      val result = authRepository.signInWithGoogle(email, fullName, idToken)
      result.fold(
        onSuccess = { user -> _authActionState.value = UiState.Success(user) },
        onFailure = { err -> _authActionState.value = UiState.Error(err.message ?: "Google authentication failed") }
      )
    }
  }

  fun register(
    fullName: String,
    email: String,
    phoneNumber: String,
    password: String,
    university: String = "University of Maiduguri",
    faculty: String = "College of Medical Sciences",
    department: String = "Medical Radiography",
    level: String = "100 Level",
    semester: String = "First Semester"
  ) {
    if (fullName.isBlank() || email.isBlank() || phoneNumber.isBlank() || password.isBlank()) {
      _authActionState.value = UiState.Error("Please provide your name, Gmail, phone number, and personal password.")
      return
    }
    if (password.length < 6) {
      _authActionState.value = UiState.Error("Personal password must be at least 6 characters.")
      return
    }
    viewModelScope.launch {
      _authActionState.value = UiState.Loading
      val result = authRepository.register(
        fullName = fullName,
        email = email,
        phoneNumber = phoneNumber,
        password = password,
        university = university,
        faculty = faculty,
        department = department,
        level = level,
        semester = semester
      )
      result.fold(
        onSuccess = { user -> _authActionState.value = UiState.Success(user) },
        onFailure = { err -> _authActionState.value = UiState.Error(err.message ?: "Registration failed") }
      )
    }
  }

  fun instantAccessWithEmail(email: String, fullName: String = "") {
    if (email.isBlank() || !email.contains("@")) {
      _authActionState.value = UiState.Error("Please enter a valid Gmail / student email.")
      return
    }
    viewModelScope.launch {
      _authActionState.value = UiState.Loading
      val studentName = if (fullName.isNotBlank()) fullName else email.substringBefore("@").replace(".", " ")
      val result = authRepository.signInWithGoogle(email.trim().lowercase(), studentName)
      result.fold(
        onSuccess = { user -> _authActionState.value = UiState.Success(user) },
        onFailure = { err -> _authActionState.value = UiState.Error(err.message ?: "Instant access failed") }
      )
    }
  }

  fun resetPassword(email: String, newPass: String = "MedRad123") {
    if (email.isBlank() || (newPass.isNotBlank() && newPass.length < 6)) {
      _resetPasswordState.value = UiState.Error("Enter valid email and new password (min 6 chars).")
      return
    }
    viewModelScope.launch {
      _resetPasswordState.value = UiState.Loading
      val res = authRepository.resetPassword(email, newPass)
      res.fold(
        onSuccess = { _resetPasswordState.value = UiState.Success("Password reset successfully. You can now login.") },
        onFailure = { _resetPasswordState.value = UiState.Error(it.message ?: "Password reset failed.") }
      )
    }
  }

  fun updateProfile(
    userId: Long,
    newFullName: String,
    newPhoneNumber: String,
    newLevel: String? = null,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val res = authRepository.updateProfile(userId, newFullName, newPhoneNumber, newLevel)
      res.fold(
        onSuccess = { onResult(true, null) },
        onFailure = { onResult(false, it.message) }
      )
    }
  }

  fun changePassword(userId: Long, currentPass: String, newPass: String, onResult: (Boolean, String?) -> Unit) {
    viewModelScope.launch {
      val res = authRepository.changePassword(userId, currentPass, newPass)
      res.fold(
        onSuccess = { onResult(true, null) },
        onFailure = { onResult(false, it.message) }
      )
    }
  }

  fun logout() {
    viewModelScope.launch {
      authRepository.logout()
      _authActionState.value = UiState.Idle
    }
  }

  fun clearState() {
    _authActionState.value = UiState.Idle
    _resetPasswordState.value = UiState.Idle
  }

  fun refreshUser() {
    viewModelScope.launch {
      authRepository.refreshCurrentUser()
    }
  }
}

class DashboardViewModel(
  private val cbtRepository: CbtRepository,
  private val academicRepository: AcademicRepository,
  private val subscriptionRepository: SubscriptionRepository,
  private val cloudSyncManager: com.example.data.sync.CloudSyncManager? = null,
  val notificationRepository: com.example.data.repository.NotificationRepository? = null
) : ViewModel() {
  private val _dailyAllowance = MutableStateFlow(15)
  val dailyAllowance: StateFlow<Int> = _dailyAllowance.asStateFlow()

  private val _recentAttempts = MutableStateFlow<List<ExamAttemptEntity>>(emptyList())
  val recentAttempts: StateFlow<List<ExamAttemptEntity>> = _recentAttempts.asStateFlow()

  val announcements = cloudSyncManager?.announcements ?: MutableStateFlow(emptyList())
  val isSyncing = cloudSyncManager?.isSyncing ?: MutableStateFlow(false)
  val syncStatusMessage = cloudSyncManager?.cloudStatusMessage ?: MutableStateFlow("Ready")

  val activeExams = academicRepository.getPublishedExams()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val courses = academicRepository.getAllCourses()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private var currentStudentLevel: String? = null

  private val _dailySprintConfig = MutableStateFlow(cloudSyncManager?.dailySprintConfig?.value ?: com.example.data.sync.DailyCbtSprintConfig())
  val dailySprintConfig: StateFlow<com.example.data.sync.DailyCbtSprintConfig> = _dailySprintConfig.asStateFlow()

  private val _practiceCardConfig = MutableStateFlow(cloudSyncManager?.practiceCardConfig?.value ?: com.example.data.sync.PracticeCardConfig())
  val practiceCardConfig: StateFlow<com.example.data.sync.PracticeCardConfig> = _practiceCardConfig.asStateFlow()

  private val _mockCardConfig = MutableStateFlow(cloudSyncManager?.mockCardConfig?.value ?: com.example.data.sync.MockCardConfig())
  val mockCardConfig: StateFlow<com.example.data.sync.MockCardConfig> = _mockCardConfig.asStateFlow()

  val globalCardStyle = cloudSyncManager?.globalCardStyle ?: MutableStateFlow("NAVY_GOLD")

  init {
    viewModelScope.launch {
      cloudSyncManager?.dailySprintConfig?.collect { sprint ->
        if (currentStudentLevel.isNullOrBlank()) {
          _dailySprintConfig.value = sprint
        }
      }
    }
    viewModelScope.launch {
      cloudSyncManager?.practiceCardConfig?.collect { practice ->
        if (currentStudentLevel.isNullOrBlank()) {
          _practiceCardConfig.value = practice
        }
      }
    }
    viewModelScope.launch {
      cloudSyncManager?.mockCardConfig?.collect { mock ->
        if (currentStudentLevel.isNullOrBlank()) {
          _mockCardConfig.value = mock
        }
      }
    }
    viewModelScope.launch {
      cloudSyncManager?.levelPipelineUpdateTrigger?.collect {
        val lvl = currentStudentLevel
        cloudSyncManager?.let { mgr ->
          if (!lvl.isNullOrBlank()) {
            _dailySprintConfig.value = mgr.getDailySprintConfigForLevel(lvl)
            _practiceCardConfig.value = mgr.getPracticeCardConfigForLevel(lvl)
            _mockCardConfig.value = mgr.getMockCardConfigForLevel(lvl)
          } else {
            _dailySprintConfig.value = mgr.dailySprintConfig.value
            _practiceCardConfig.value = mgr.practiceCardConfig.value
            _mockCardConfig.value = mgr.mockCardConfig.value
          }
        }
      }
    }
  }

  fun loadDashboard(user: UserEntity) {
    currentStudentLevel = user.level
    viewModelScope.launch {
      val remaining = cbtRepository.getRemainingAllowance(user)
      _dailyAllowance.value = remaining

      // Reactively observe user attempts so that submissions and admin deletions reflect immediately
      cbtRepository.getUserAttempts(user.id).collect { attempts ->
        _recentAttempts.value = attempts
      }
    }
    viewModelScope.launch {
      try {
        cloudSyncManager?.pullAppConfig()
        cloudSyncManager?.pullExams()
      } catch (_: Exception) {}

      cloudSyncManager?.let { mgr ->
        _dailySprintConfig.value = mgr.getDailySprintConfigForLevel(user.level)
        _practiceCardConfig.value = mgr.getPracticeCardConfigForLevel(user.level)
        _mockCardConfig.value = mgr.getMockCardConfigForLevel(user.level)
      }
    }
  }

  fun syncWithCloud(user: UserEntity, onComplete: (com.example.data.sync.SyncReport) -> Unit) {
    viewModelScope.launch {
      val report = cloudSyncManager?.pullLatestFromCloud()
        ?: com.example.data.sync.SyncReport(false, message = "Cloud sync unavailable")
      loadDashboard(user)
      onComplete(report)
    }
  }
}

data class CbtSessionState(
  val isExamMode: Boolean = false,
  val examId: Long? = null,
  val courseTitle: String = "ANA 201 — GROSS ANATOMY OF UPPER AND LOWER LIMBS",
  val examTitle: String = "Daily Practice",
  val questions: List<QuestionEntity> = emptyList(),
  val currentIndex: Int = 0,
  val userAnswers: Map<Int, String> = emptyMap(), // question index -> option "A", "B", "C", "D"
  val markedForReview: Set<Int> = emptySet(),
  val timeRemainingSeconds: Int = 0,
  val initialDurationSeconds: Int = 0,
  val dailyAllowanceRemaining: Int = 15,
  val isAllowanceExhausted: Boolean = false,
  val isSubmitted: Boolean = false,
  val submittedAttemptId: Long? = null,
  val isLoading: Boolean = false,
  val showSubmissionDialog: Boolean = false,
  val deadlineString: String = "",
  val deadlineTimestamp: Long = 0L,
  val sessionId: String = "Session 1",
  val isDeadlineExpired: Boolean = false,
  val isAlreadyAttempted: Boolean = false
)

class CbtViewModel(
  private val cbtRepository: CbtRepository,
  private val academicRepository: AcademicRepository? = null,
  private val cloudSyncManager: CloudSyncManager? = null
) : ViewModel() {
  private val _sessionState = MutableStateFlow(CbtSessionState())
  val sessionState: StateFlow<CbtSessionState> = _sessionState.asStateFlow()

  private var timerJob: Job? = null

  fun startPractice(
    courseId: Long,
    user: UserEntity,
    questionCount: Int = 15,
    customTitle: String? = null,
    customCode: String? = null,
    specificQuestionIds: List<Long> = emptyList(),
    fetchAllAvailable: Boolean = false
  ) {
    viewModelScope.launch {
      _sessionState.value = CbtSessionState(isLoading = true)
      val remaining = if (user.isPremium || user.role == "ADMIN") 9999 else cbtRepository.getRemainingAllowance(user)
      if (!user.isPremium && user.role != "ADMIN" && remaining <= 0) {
        _sessionState.value = CbtSessionState(
          isAllowanceExhausted = true,
          dailyAllowanceRemaining = 0,
          isLoading = false
        )
        return@launch
      }

      val allCourses = academicRepository?.getCoursesList() ?: emptyList()
      val levelMatchingCourse = allCourses.firstOrNull { LevelClassifier.matchesUserLevel(user, it.code, it.level) }

      val rawCourse = if (!customCode.isNullOrBlank()) {
        academicRepository?.getCourseByCode(customCode) ?: academicRepository?.getCourseById(courseId)
      } else {
        academicRepository?.getCourseById(courseId)
      }

      val effectiveCourse = rawCourse ?: levelMatchingCourse

      val effectiveCourseId = effectiveCourse?.id ?: courseId
      val code = if (fetchAllAvailable && !customCode.isNullOrBlank()) {
        customCode
      } else if (!customCode.isNullOrBlank() && !customCode.contains(courseId.toString())) {
        customCode
      } else {
        effectiveCourse?.code ?: "${user.level} CBT"
      }
      val title = if (fetchAllAvailable && !customTitle.isNullOrBlank()) {
        customTitle
      } else if (!customTitle.isNullOrBlank() && !customTitle.contains(courseId.toString())) {
        customTitle
      } else {
        effectiveCourse?.title ?: "${user.level} Practice Session"
      }

      // Pull latest questions from cloud if network is available
      try {
        cloudSyncManager?.pullQuestions(effectiveCourseId)
      } catch (_: Exception) {}

      val effectiveLimit = if (fetchAllAvailable) 0 else questionCount
      val courseLevel = effectiveCourse?.let { it.level.ifBlank { LevelClassifier.getLevelFromCourseCode(it.code) } }
      val effectiveLevelFilter = if (fetchAllAvailable) null else (courseLevel ?: user.level)

      var questions = if (specificQuestionIds.isNotEmpty()) {
        val specific = cbtRepository.getQuestionsByIds(specificQuestionIds)
        if (specific.isNotEmpty()) specific else cbtRepository.getPracticeQuestions(effectiveCourseId, effectiveLimit, effectiveLevelFilter)
      } else {
        cbtRepository.getPracticeQuestions(effectiveCourseId, effectiveLimit, effectiveLevelFilter)
      }

      if (questions.isEmpty()) {
        val isGeneral = effectiveCourseId == 0L || effectiveCourseId == 9999L
        val fallback = cbtRepository.getExamQuestions(
          courseId = effectiveCourseId,
          totalQuestions = if (fetchAllAvailable) 100 else questionCount,
          allowDepartmentalFallback = isGeneral,
          studentLevel = effectiveLevelFilter
        )
        val levelFiltered = fallback.filter { q ->
          val matchesCourse = if (effectiveCourseId > 0 && !isGeneral) q.courseId == effectiveCourseId else true
          val parentCourse = academicRepository?.getCourseById(q.courseId)
          if (fetchAllAvailable) {
            matchesCourse
          } else {
            matchesCourse && LevelClassifier.matchesUserLevel(user, parentCourse?.code, parentCourse?.level)
          }
        }
        questions = if (levelFiltered.isNotEmpty()) {
          levelFiltered
        } else if (isGeneral) {
          val allPublished = academicRepository?.getAllQuestionsList()?.filter { it.isPublished } ?: emptyList()
          val filtered = allPublished.filter { q ->
            val parentCourse = academicRepository?.getCourseById(q.courseId)
            LevelClassifier.matchesUserLevel(user, parentCourse?.code, parentCourse?.level)
          }
          if (fetchAllAvailable) filtered else filtered.take(questionCount)
        } else {
          emptyList()
        }
      }

      val displayExamTitle = if (effectiveCourse != null) {
        "${effectiveCourse.code} — ${effectiveCourse.title}"
      } else if (!customTitle.isNullOrBlank() && !customCode.isNullOrBlank()) {
        "$customCode — $customTitle"
      } else {
        "$code — $title"
      }

      _sessionState.value = CbtSessionState(
        isExamMode = false,
        examTitle = displayExamTitle,
        courseTitle = "$code — $title",
        questions = questions,
        currentIndex = 0,
        dailyAllowanceRemaining = remaining,
        isLoading = false
      )
    }
  }

  fun startMockExam(
    exam: ExamEntity,
    user: UserEntity,
    specificQuestionIds: List<Long> = emptyList()
  ) {
    viewModelScope.launch {
      _sessionState.value = CbtSessionState(isLoading = true)

      val allCourses = academicRepository?.getCoursesList() ?: emptyList()
      val levelMatchingCourse = allCourses.firstOrNull { LevelClassifier.matchesUserLevel(user, it.code, it.level) }
      val rawCourse = academicRepository?.getCourseById(exam.courseId)
      val effectiveCourse = rawCourse ?: levelMatchingCourse
      val effectiveExamCourseId = effectiveCourse?.id ?: exam.courseId

      // 1. Pull latest questions, exams and configurations from cloud and flush pending submissions
      try {
        cloudSyncManager?.pushPendingExamAttempts()
        cloudSyncManager?.pullExams()
        cloudSyncManager?.pullQuestions(effectiveExamCourseId)
        cloudSyncManager?.pullAppConfig()
      } catch (e: Exception) {
        Log.w("CbtViewModel", "Cloud sync on mock exam start notice: ${e.message}")
      }

      val mockConfig = cloudSyncManager?.getMockCardConfigForLevel(user.level)
        ?: cloudSyncManager?.mockCardConfig?.value
        ?: com.example.data.sync.MockCardConfig()
      val isExpired = mockConfig.deadlineTimestamp > 0 && System.currentTimeMillis() >= mockConfig.deadlineTimestamp
      val code = effectiveCourse?.code ?: mockConfig.courseCode.ifBlank { "${user.level} CBT" }
      val title = effectiveCourse?.title ?: mockConfig.courseTitle.ifBlank { "${user.level} Mock Examination" }
      val displayExamTitle = if (mockConfig.isConfigured && mockConfig.examTitle.isNotBlank()) {
        mockConfig.examTitle
      } else if (exam.title.isNotBlank()) {
        exam.title
      } else {
        "$code — $title Mock Exam"
      }

      if (isExpired) {
        _sessionState.value = CbtSessionState(
          isExamMode = true,
          isDeadlineExpired = true,
          isLoading = false,
          deadlineString = mockConfig.deadlineString,
          deadlineTimestamp = mockConfig.deadlineTimestamp,
          sessionId = mockConfig.sessionId.ifBlank { "Session 1" },
          examTitle = displayExamTitle
        )
        return@launch
      }

      // 0. Database-enforced Single Attempt Policy per Session:
      // Allow users to take new exam sessions (Session 1, Session 2, etc.) created by admins
      val activeSession = mockConfig.sessionId.trim().ifBlank { "Session 1" }
      val existingAttempt = cbtRepository.getExistingAttemptForUserAndExam(
        userId = user.id,
        examId = exam.id.takeIf { it > 0 },
        examTitle = displayExamTitle,
        courseCode = code,
        sessionId = activeSession,
        userEmail = user.email
      )
      if (existingAttempt != null) {
        _sessionState.value = CbtSessionState(
          isExamMode = true,
          examId = exam.id,
          examTitle = displayExamTitle,
          courseTitle = "$code — $title",
          isSubmitted = true,
          isAlreadyAttempted = true,
          submittedAttemptId = existingAttempt.id,
          sessionId = activeSession,
          isLoading = false
        )
        return@launch
      }

      val durationSecs = if (exam.durationMinutes > 0) exam.durationMinutes * 60 else maxOf(30, mockConfig.durationMinutes) * 60

      // 2. Resolve questions: Check specificQuestionIds parameter, then mockConfig.questionIds, then exam / course questions with departmental fallback
      val targetIds = if (specificQuestionIds.isNotEmpty()) specificQuestionIds else mockConfig.questionIds
      var resolvedQuestions: List<QuestionEntity> = if (targetIds.isNotEmpty()) {
        val specific = cbtRepository.getQuestionsByIds(targetIds)
        val matchingSpecific = specific.filter { q ->
          val parentCourse = academicRepository?.getCourseById(q.courseId)
          parentCourse == null || LevelClassifier.matchesUserLevel(user, parentCourse.code, parentCourse.level)
        }
        matchingSpecific
      } else {
        emptyList()
      }

      if (resolvedQuestions.isEmpty()) {
        val qLimit = maxOf(exam.totalQuestions, mockConfig.questionCount.takeIf { it > 0 } ?: 15)
        val isGeneralExam = (effectiveExamCourseId == 0L || effectiveExamCourseId == 9999L) && !code.contains("RAD", ignoreCase = true) && !code.contains("BIO", ignoreCase = true)
        val examQuestions = cbtRepository.getExamQuestions(
          courseId = effectiveExamCourseId,
          totalQuestions = qLimit,
          examRemoteId = exam.remoteId,
          allowDepartmentalFallback = isGeneralExam,
          studentLevel = user.level
        )
        // Strictly filter candidate questions to the student's registered level and course ID
        val levelMatchingExamQ = examQuestions.filter { q ->
          val matchesCourse = if (effectiveExamCourseId > 0 && !isGeneralExam) q.courseId == effectiveExamCourseId else true
          val parentCourse = academicRepository?.getCourseById(q.courseId)
          matchesCourse && LevelClassifier.matchesUserLevel(user, parentCourse?.code, parentCourse?.level)
        }
        resolvedQuestions = if (levelMatchingExamQ.isNotEmpty()) {
          levelMatchingExamQ
        } else if (isGeneralExam) {
          val allQ = academicRepository?.getAllQuestionsList() ?: emptyList()
          allQ.filter { q ->
            q.isPublished && LevelClassifier.matchesUserLevel(user, academicRepository?.getCourseById(q.courseId)?.code, academicRepository?.getCourseById(q.courseId)?.level)
          }.take(qLimit)
        } else {
          // Strictly empty for course-specific exam with no questions set yet
          emptyList()
        }
      }

      _sessionState.value = CbtSessionState(
        isExamMode = true,
        examId = exam.id,
        examTitle = displayExamTitle,
        courseTitle = "$code — $title",
        questions = resolvedQuestions,
        currentIndex = 0,
        timeRemainingSeconds = durationSecs,
        initialDurationSeconds = durationSecs,
        dailyAllowanceRemaining = if (user.isPremium || user.role == "ADMIN") 9999 else cbtRepository.getRemainingAllowance(user),
        deadlineString = mockConfig.deadlineString,
        deadlineTimestamp = mockConfig.deadlineTimestamp,
        sessionId = mockConfig.sessionId,
        isDeadlineExpired = false,
        isLoading = false
      )

      startTimer(user)
    }
  }

  private fun startTimer(user: UserEntity) {
    timerJob?.cancel()
    timerJob = viewModelScope.launch {
      val mockConfig = cloudSyncManager?.getMockCardConfigForLevel(user.level) ?: cloudSyncManager?.mockCardConfig?.value
      while (_sessionState.value.timeRemainingSeconds > 0 && !_sessionState.value.isSubmitted) {
        delay(1000)
        val newTime = _sessionState.value.timeRemainingSeconds - 1
        val currentDeadline = _sessionState.value.deadlineTimestamp.takeIf { it > 0 }
          ?: (mockConfig?.deadlineTimestamp?.takeIf { it > 0 } ?: 0L)
        val isDeadlineElapsed = currentDeadline > 0 && System.currentTimeMillis() >= currentDeadline

        _sessionState.value = _sessionState.value.copy(
          timeRemainingSeconds = newTime,
          isDeadlineExpired = isDeadlineElapsed
        )

        if (isDeadlineElapsed) {
          Log.i("CbtViewModel", "Mock exam session deadline elapsed during exam. Auto-submitting now.")
          break
        }
      }
      if (!_sessionState.value.isSubmitted) {
        // Auto submit when time reaches zero or session deadline elapsed
        submitExam(user)
      }
    }
  }

  fun selectAnswer(option: String, user: UserEntity) {
    val state = _sessionState.value
    if (state.isSubmitted || state.questions.isEmpty()) return

    val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
    val alreadyAnsweredThisQ = state.userAnswers.containsKey(state.currentIndex)

    // Decrement allowance for free student practice if this question wasn't answered yet
    if (!state.isExamMode && !alreadyAnsweredThisQ && !user.isPremium && user.role != "ADMIN") {
      viewModelScope.launch {
        val remaining = cbtRepository.recordQuestionAnswered(user)
        val updatedAnswers = state.userAnswers + (state.currentIndex to option)
        _sessionState.value = state.copy(
          userAnswers = updatedAnswers,
          dailyAllowanceRemaining = remaining,
          isAllowanceExhausted = remaining <= 0
        )
      }
      return
    }

    val updatedAnswers = state.userAnswers + (state.currentIndex to option)
    _sessionState.value = state.copy(userAnswers = updatedAnswers)
  }

  fun toggleMarkForReview() {
    val state = _sessionState.value
    val cur = state.currentIndex
    val marked = state.markedForReview.toMutableSet()
    if (marked.contains(cur)) {
      marked.remove(cur)
    } else {
      marked.add(cur)
    }
    _sessionState.value = state.copy(markedForReview = marked)
  }

  fun navigateTo(index: Int) {
    val state = _sessionState.value
    if (index in state.questions.indices) {
      _sessionState.value = state.copy(currentIndex = index)
    }
  }

  fun nextQuestion() {
    val state = _sessionState.value
    if (state.currentIndex < state.questions.size - 1) {
      _sessionState.value = state.copy(currentIndex = state.currentIndex + 1)
    }
  }

  fun previousQuestion() {
    val state = _sessionState.value
    if (state.currentIndex > 0) {
      _sessionState.value = state.copy(currentIndex = state.currentIndex - 1)
    }
  }

  fun showSubmissionPrompt(show: Boolean) {
    _sessionState.value = _sessionState.value.copy(showSubmissionDialog = show)
  }

  fun submitExam(user: UserEntity, submissionReason: String? = null) {
    timerJob?.cancel()
    val state = _sessionState.value
    if (state.isSubmitted || state.questions.isEmpty()) return

    viewModelScope.launch {
      var correctCount = 0
      var incorrectCount = 0
      var unansweredCount = 0
      val jsonAnswers = JSONObject()

      state.questions.forEachIndexed { index, question ->
        val chosen = state.userAnswers[index]?.trim()
        val correct = question.correctAnswer.trim()
        val isCorrect = chosen != null && (
          chosen.equals(correct, ignoreCase = true) ||
          (correct.length == 1 && chosen.startsWith(correct, ignoreCase = true)) ||
          (chosen.length == 1 && correct.startsWith(chosen, ignoreCase = true)) ||
          (chosen.equals("A", ignoreCase = true) && question.optionA.isNotBlank() && correct.equals(question.optionA.trim(), ignoreCase = true)) ||
          (chosen.equals("B", ignoreCase = true) && question.optionB.isNotBlank() && correct.equals(question.optionB.trim(), ignoreCase = true)) ||
          (chosen.equals("C", ignoreCase = true) && question.optionC.isNotBlank() && correct.equals(question.optionC.trim(), ignoreCase = true)) ||
          (chosen.equals("D", ignoreCase = true) && question.optionD.isNotBlank() && correct.equals(question.optionD.trim(), ignoreCase = true))
        )
        if (chosen == null) {
          unansweredCount++
        } else if (isCorrect) {
          correctCount++
        } else {
          incorrectCount++
        }

        val qObj = JSONObject()
        qObj.put("chosen", chosen ?: "")
        qObj.put("correct", question.correctAnswer)
        qObj.put("isCorrect", isCorrect)
        qObj.put("question_text", question.questionText)
        qObj.put("option_a", question.optionA)
        qObj.put("option_b", question.optionB)
        qObj.put("option_c", question.optionC)
        qObj.put("option_d", question.optionD)
        qObj.put("explanation", question.explanation)
        qObj.put("image_url", question.imageUrl ?: "")
        jsonAnswers.put(question.id.toString(), qObj)
      }

      val total = state.questions.size
      val scorePercentage = if (total > 0) (correctCount * 100) / total else 0
      val timeSpent = if (state.isExamMode) {
        state.initialDurationSeconds - state.timeRemainingSeconds
      } else {
        60
      }

      val isMockExam = state.isExamMode && (
        state.examTitle.contains("Mock", ignoreCase = true) ||
        state.examTitle.contains("CBT", ignoreCase = true) ||
        state.examTitle.contains("Assessment", ignoreCase = true) ||
        state.examTitle.contains("Continuous", ignoreCase = true) ||
        state.examTitle.contains("Exam", ignoreCase = true) ||
        state.sessionId.isNotBlank() ||
        state.examId != null
      )
      val mockConfig = cloudSyncManager?.getMockCardConfigForLevel(user.level)
        ?: cloudSyncManager?.mockCardConfig?.value
        ?: com.example.data.sync.MockCardConfig()
      val activeSession = state.sessionId.takeIf { it.isNotBlank() }
        ?: (if (isMockExam && mockConfig.sessionId.isNotBlank()) mockConfig.sessionId else "Session 1")

      // Attach detailed candidate & session metadata for isolated score sheet generation
      val metaObj = JSONObject().apply {
        put("student_name", user.fullName)
        put("student_email", user.email)
        put("student_level", user.level)
        put("student_phone", user.phoneNumber)
        put("matric_number", if (user.phoneNumber.isNotBlank()) user.phoneNumber else user.email)
        put("session_id", activeSession)
        put("reveal_mode", if (isMockExam) mockConfig.revealMode else "INSTANT")
        put("deadline_string", if (isMockExam) mockConfig.deadlineString else "")
        put("deadline_timestamp", if (isMockExam) mockConfig.deadlineTimestamp else 0L)
        put("is_mock_exam", isMockExam)
        put("admin_level", user.level)
        put("assigned_level", user.level)
        put("secondary_admin_level", user.level)
        put("question_ids", state.questions.map { it.id }.joinToString(","))
        put("time_spent_seconds", if (timeSpent < 0) 0 else timeSpent)
        put("submitted_at", System.currentTimeMillis())
        if (!submissionReason.isNullOrBlank()) {
          put("auto_submitted_reason", submissionReason)
        }
      }
      jsonAnswers.put("_meta", metaObj)

      val attempt = ExamAttemptEntity(
        userId = user.id,
        examId = state.examId,
        courseTitle = state.courseTitle,
        examTitle = state.examTitle,
        score = scorePercentage,
        totalQuestions = total,
        correctAnswers = correctCount,
        incorrectAnswers = incorrectCount,
        unansweredQuestions = unansweredCount,
        timeSpentSeconds = if (timeSpent < 0) 0 else timeSpent,
        answersJson = jsonAnswers.toString()
      )

      val attemptId = cbtRepository.submitExamAttempt(attempt)

      // Background push ensuring Supabase receives the submission even if initial socket was busy
      viewModelScope.launch {
        try {
          cloudSyncManager?.pushPendingExamAttempts()
        } catch (_: Exception) {}
      }

      _sessionState.value = state.copy(
        isSubmitted = true,
        submittedAttemptId = attemptId,
        showSubmissionDialog = false
      )
    }
  }

  override fun onCleared() {
    super.onCleared()
    timerJob?.cancel()
  }
}

class ResultsViewModel(
  private val cbtRepository: CbtRepository,
  private val academicRepository: AcademicRepository
) : ViewModel() {
  private val _attempt = MutableStateFlow<ExamAttemptEntity?>(null)
  val attempt: StateFlow<ExamAttemptEntity?> = _attempt.asStateFlow()

  private val _questions = MutableStateFlow<List<QuestionEntity>>(emptyList())
  val questions: StateFlow<List<QuestionEntity>> = _questions.asStateFlow()

  fun loadAttempt(attemptId: Long) {
    viewModelScope.launch {
      val res = cbtRepository.getAttemptById(attemptId)
      _attempt.value = res
      if (res != null) {
        val answersJson = try {
          JSONObject(res.answersJson)
        } catch (_: Exception) {
          JSONObject()
        }
        val meta = answersJson.optJSONObject("_meta")
        val qIdsStr = meta?.optString("question_ids", "") ?: ""
        val qIds = if (qIdsStr.isNotBlank()) {
          qIdsStr.split(",").mapNotNull { it.trim().toLongOrNull() }
        } else {
          answersJson.keys().asSequence().mapNotNull { it.toLongOrNull() }.toList()
        }

        val dbQuestions = if (qIds.isNotEmpty()) {
          val fetched = cbtRepository.getQuestionsByIds(qIds)
          if (fetched.isNotEmpty()) {
            val qMap = fetched.associateBy { it.id }
            qIds.mapNotNull { qMap[it] }
          } else {
            emptyList()
          }
        } else {
          emptyList()
        }

        if (dbQuestions.isNotEmpty()) {
          _questions.value = dbQuestions
        } else {
          // Reconstruct QuestionEntity list directly from answersJson snapshots so review is never empty
          val reconstructed = mutableListOf<QuestionEntity>()
          val keys = if (qIds.isNotEmpty()) qIds.map { it.toString() } else answersJson.keys().asSequence().filter { it != "_meta" }.toList()

          for (k in keys) {
            val qObj = answersJson.optJSONObject(k) ?: continue
            val qText = qObj.optString("question_text", "").ifBlank { "Question $k" }
            val optA = qObj.optString("option_a", "Option A")
            val optB = qObj.optString("option_b", "Option B")
            val optC = qObj.optString("option_c", "Option C")
            val optD = qObj.optString("option_d", "Option D")
            val correct = qObj.optString("correct", "A").ifBlank { "A" }
            val explanation = qObj.optString("explanation", "Standard radiographic clinical rationale.")
            val imgUrl = qObj.optString("image_url", "").takeIf { it.isNotBlank() }
            val qId = k.toLongOrNull() ?: (reconstructed.size + 1L)

            reconstructed.add(
              QuestionEntity(
                id = qId,
                courseId = 0L,
                topicId = 0L,
                questionText = qText,
                optionA = optA,
                optionB = optB,
                optionC = optC,
                optionD = optD,
                correctAnswer = correct,
                explanation = explanation,
                imageUrl = imgUrl
              )
            )
          }

          if (reconstructed.isNotEmpty()) {
            _questions.value = reconstructed
          } else {
            val fallbackCourseId = res.examId ?: 1L
            val qList = cbtRepository.getPracticeQuestions(fallbackCourseId, 20)
            _questions.value = qList
          }
        }
      }
    }
  }
}

class SubscriptionViewModel(
  private val subscriptionRepository: SubscriptionRepository,
  private val authRepository: AuthRepository
) : ViewModel() {
  val availablePlans = subscriptionRepository.availablePlans

  private val _subscribeState = MutableStateFlow<UiState<SubscriptionEntity>>(UiState.Idle)
  val subscribeState: StateFlow<UiState<SubscriptionEntity>> = _subscribeState.asStateFlow()

  fun subscribe(
    user: UserEntity,
    plan: SubscriptionPlan,
    channel: String = "CARD",
    customReference: String? = null
  ) {
    viewModelScope.launch {
      _subscribeState.value = UiState.Loading
      val result = subscriptionRepository.processSubscription(user.id, plan, channel, customReference)
      result.fold(
        onSuccess = { sub ->
          _subscribeState.value = UiState.Success(sub)
          authRepository.refreshCurrentUser()
        },
        onFailure = { err ->
          _subscribeState.value = UiState.Error(err.message ?: "Subscription payment processing failed")
        }
      )
    }
  }

  fun resetState() {
    _subscribeState.value = UiState.Idle
  }
}

class AdminViewModel(
  private val adminRepository: AdminRepository,
  private val academicRepository: AcademicRepository,
  private val cloudSyncManager: com.example.data.sync.CloudSyncManager? = null,
  val notificationRepository: com.example.data.repository.NotificationRepository? = null
) : ViewModel() {
  private val _stats = MutableStateFlow(AdminDashboardStats())
  val stats: StateFlow<AdminDashboardStats> = _stats.asStateFlow()

  val isSyncing = cloudSyncManager?.isSyncing ?: MutableStateFlow(false)
  val lastSyncReport = cloudSyncManager?.lastSyncReport ?: MutableStateFlow(null)
  val cloudStatusMessage = cloudSyncManager?.cloudStatusMessage ?: MutableStateFlow("Ready")
  val announcements = cloudSyncManager?.announcements ?: MutableStateFlow(emptyList())

  val allAdminNotifications = notificationRepository?.getAllAdminNotificationsFlow()
    ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    ?: MutableStateFlow(emptyList())

  val allQuestions = academicRepository.getAllQuestions()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allExams = academicRepository.getAllExams()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allMaterials = academicRepository.getAllMaterials()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allStudents = adminRepository.getAllStudents()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allSubscriptions = adminRepository.getAllSubscriptions()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allCourses = academicRepository.getAllCourses()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allAttempts = adminRepository.getAllExamAttempts()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allLibraries = academicRepository.getAllLibraries()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allAdmins = adminRepository.getAllAdmins()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allUsers = adminRepository.getAllUsers()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val globalCardStyle = cloudSyncManager?.globalCardStyle ?: MutableStateFlow("NAVY_GOLD")
  val aboutAppContent = cloudSyncManager?.aboutAppContent ?: MutableStateFlow(com.example.data.sync.AboutAppContent())
  val studentFeedbackList = cloudSyncManager?.studentFeedbackList ?: MutableStateFlow(emptyList())
  val dailySprintConfig = cloudSyncManager?.dailySprintConfig ?: MutableStateFlow(com.example.data.sync.DailyCbtSprintConfig())
  val practiceCardConfig = cloudSyncManager?.practiceCardConfig ?: MutableStateFlow(com.example.data.sync.PracticeCardConfig())
  val mockCardConfig = cloudSyncManager?.mockCardConfig ?: MutableStateFlow(com.example.data.sync.MockCardConfig())

  val allTopics = adminRepository.getAllTopics()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  fun updateDailySprint(config: com.example.data.sync.DailyCbtSprintConfig, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updateDailySprintConfig(config)
      onDone()
    }
  }

  fun getDailySprintForLevel(level: String): com.example.data.sync.DailyCbtSprintConfig =
    cloudSyncManager?.getDailySprintConfigForLevel(level) ?: com.example.data.sync.DailyCbtSprintConfig()

  fun getPracticeCardForLevel(level: String): com.example.data.sync.PracticeCardConfig =
    cloudSyncManager?.getPracticeCardConfigForLevel(level) ?: com.example.data.sync.PracticeCardConfig()

  fun getMockCardForLevel(level: String): com.example.data.sync.MockCardConfig =
    cloudSyncManager?.getMockCardConfigForLevel(level) ?: com.example.data.sync.MockCardConfig()

  fun updateDailySprintForLevel(level: String, config: com.example.data.sync.DailyCbtSprintConfig, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updateDailySprintConfigForLevel(level, config)
      onDone()
    }
  }

  fun updatePracticeCardForLevel(level: String, config: com.example.data.sync.PracticeCardConfig, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updatePracticeCardConfigForLevel(level, config)
      onDone()
    }
  }

  fun updateMockCardForLevel(level: String, config: com.example.data.sync.MockCardConfig, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updateMockCardConfigForLevel(level, config)
      onDone()
    }
  }

  fun updatePracticeCard(config: com.example.data.sync.PracticeCardConfig, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updatePracticeCardConfig(config)
      onDone()
    }
  }

  fun updateMockCard(config: com.example.data.sync.MockCardConfig, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updateMockCardConfig(config)
      onDone()
    }
  }

  fun setGlobalCardStyle(style: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.setGlobalCardStyle(style)
      onDone()
    }
  }

  fun updateAboutAppManagement(content: com.example.data.sync.AboutAppContent, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.updateAboutAppManagement(content)
      onDone()
    }
  }

  fun broadcastNotification(
    title: String,
    message: String,
    category: String,
    priority: String,
    target: String,
    author: String = "Department of Medical Radiography",
    onResult: (Result<com.example.data.local.entity.NotificationEntity>) -> Unit
  ) {
    viewModelScope.launch {
      val res = notificationRepository?.publishNotification(
        title = title,
        message = message,
        category = category,
        priority = priority,
        target = target,
        author = author
      ) ?: cloudSyncManager?.broadcastAnnouncement(title, message, priority, author, target)?.map {
        com.example.data.local.entity.NotificationEntity(
          id = java.util.UUID.randomUUID().toString(),
          title = title,
          message = message,
          category = category,
          priority = priority,
          target = target,
          author = author
        )
      } ?: Result.failure(Exception("Notification service unavailable"))
      onResult(res)
    }
  }

  fun editNotification(
    id: String,
    title: String,
    message: String,
    category: String,
    priority: String,
    target: String,
    onResult: (Result<Boolean>) -> Unit
  ) {
    viewModelScope.launch {
      val res = notificationRepository?.editNotification(id, title, message, category, priority, target)
        ?: Result.failure(Exception("Notification service unavailable"))
      onResult(res)
    }
  }

  fun deleteNotification(
    id: String,
    onResult: (Result<Boolean>) -> Unit
  ) {
    viewModelScope.launch {
      val res = notificationRepository?.deleteNotification(id)
        ?: cloudSyncManager?.deleteAnnouncement(id)
        ?: Result.failure(Exception("Notification service unavailable"))
      onResult(res)
    }
  }

  fun sendPushNotification(title: String, message: String, target: String, priority: String, onDone: (Result<Boolean>) -> Unit = {}) {
    viewModelScope.launch {
      val res = notificationRepository?.publishNotification(
        title = title,
        message = message,
        category = if (priority.contains("Exam", ignoreCase = true)) "Exam Alert" else "General Announcement",
        priority = priority,
        target = target
      )?.map { true } ?: cloudSyncManager?.sendPushNotification(title, message, target, priority)
      ?: Result.failure(Exception("Cloud sync unavailable"))
      onDone(res)
    }
  }

  fun exportStudentScores(courseTitle: String?, onResult: (String) -> Unit) {
    viewModelScope.launch {
      val report = cloudSyncManager?.exportStudentScores(courseTitle) ?: "No records found."
      onResult(report)
    }
  }

  fun deleteAttempt(attempt: ExamAttemptEntity, onComplete: ((Boolean) -> Unit)? = null) {
    viewModelScope.launch {
      val res = adminRepository.deleteAttempt(attempt)
      onComplete?.invoke(res.isSuccess)
    }
  }

  fun deleteAttempts(attempts: List<ExamAttemptEntity>, onComplete: ((Int) -> Unit)? = null) {
    viewModelScope.launch {
      val res = adminRepository.deleteAttempts(attempts)
      onComplete?.invoke(res.getOrDefault(0))
    }
  }

  fun loadStats() {
    viewModelScope.launch {
      cloudSyncManager?.pullProfiles()
      cloudSyncManager?.pullExamAttempts()
      _stats.value = adminRepository.getDashboardStats()
    }
  }

  fun syncProfilesFromCloud(onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.pullProfiles()
      cloudSyncManager?.pullExamAttempts()
      _stats.value = adminRepository.getDashboardStats()
      onDone()
    }
  }

  fun syncAttemptsFromCloud(onDone: () -> Unit = {}) {
    viewModelScope.launch {
      cloudSyncManager?.pullProfiles()
      cloudSyncManager?.pullExamAttempts()
      _stats.value = adminRepository.getDashboardStats()
      onDone()
    }
  }

  fun createUniversity(name: String, shortName: String, onDone: () -> Unit) {
    viewModelScope.launch {
      adminRepository.addUniversity(name, shortName)
      loadStats()
      onDone()
    }
  }

  fun createFaculty(uniId: Long, name: String, onDone: () -> Unit) {
    viewModelScope.launch {
      adminRepository.addFaculty(uniId, name)
      loadStats()
      onDone()
    }
  }

  fun createDepartment(facId: Long, name: String, onDone: () -> Unit) {
    viewModelScope.launch {
      adminRepository.addDepartment(facId, name)
      loadStats()
      onDone()
    }
  }

  fun createCourse(deptId: Long, code: String, title: String, level: String, semester: String, desc: String, onDone: () -> Unit) {
    viewModelScope.launch {
      val id = adminRepository.addCourse(deptId, code, title, level, semester, desc)
      val newCourse = CourseEntity(
        id = id,
        departmentId = deptId,
        code = code,
        title = title,
        level = level,
        semester = semester,
        description = desc
      )
      cloudSyncManager?.broadcastCourse(newCourse)
      loadStats()
      onDone()
    }
  }

  fun deleteCourse(course: CourseEntity) {
    viewModelScope.launch {
      cloudSyncManager?.deleteCourseCloud(course)
      adminRepository.deleteCourse(course)
      loadStats()
    }
  }

  fun createTopic(courseId: Long, name: String, orderIndex: Int = 1, description: String = "", onDone: () -> Unit = {}) {
    viewModelScope.launch {
      adminRepository.addTopic(courseId, name, orderIndex, description)
      loadStats()
      onDone()
    }
  }

  fun updateTopic(topic: TopicEntity, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      adminRepository.updateTopic(topic)
      loadStats()
      onDone()
    }
  }

  fun deleteTopic(topic: TopicEntity, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      adminRepository.deleteTopic(topic)
      loadStats()
      onDone()
    }
  }

  fun createQuestion(
    courseId: Long,
    topicId: Long,
    text: String,
    optA: String,
    optB: String,
    optC: String,
    optD: String,
    correct: String,
    explanation: String,
    difficulty: String,
    isPremium: Boolean,
    questionType: String = "MULTIPLE_CHOICE",
    assessmentTitle: String = "General Practice",
    marks: Int = 1,
    timeLimitSeconds: Int = 60,
    publishTarget: String = "COURSE_BANK",
    imageUrl: String? = null,
    onDone: () -> Unit
  ) {
    viewModelScope.launch {
      val course = academicRepository.getCourseById(courseId)
      val q = QuestionEntity(
        courseId = courseId,
        topicId = topicId,
        questionText = text,
        optionA = optA,
        optionB = optB,
        optionC = optC,
        optionD = optD,
        correctAnswer = correct,
        explanation = explanation,
        difficulty = difficulty,
        isPremium = isPremium,
        isPublished = true,
        isDemo = false,
        questionType = questionType,
        assessmentTitle = assessmentTitle,
        marks = marks,
        timeLimitSeconds = timeLimitSeconds,
        imageUrl = imageUrl?.trim()?.ifBlank { null },
        remoteCourseId = course?.remoteId
      )
      val remoteUuid = java.util.UUID.randomUUID().toString()
      val stableId = com.example.data.supabase.FlexibleIdHelper.toPositiveLong(remoteUuid)
      val qWithStable = q.copy(id = stableId, remoteId = remoteUuid)
      val insertedId = adminRepository.saveQuestion(qWithStable)
      val actualId = if (insertedId > 0) insertedId else stableId
      val savedQuestion = qWithStable.copy(id = actualId)
      cloudSyncManager?.broadcastQuestion(savedQuestion)

      val courseCode = course?.code ?: "ANA 201"
      val courseTitle = course?.title ?: "GROSS ANATOMY OF UPPER AND LOWER LIMBS"

      val courseLevel = course?.level?.takeIf { it.isNotBlank() }
        ?: com.example.data.util.LevelClassifier.getLevelFromCourseCode(courseCode)
        ?: "200 Level"

      val targetQuestionId = actualId

      if (publishTarget == "DAILY_SPRINT" || publishTarget == "ALL_SECTIONS") {
        val curSprint = getDailySprintForLevel(courseLevel)
        val baseIds = if (curSprint.courseId == courseId) curSprint.questionIds else emptyList()
        val updatedIds = (baseIds + targetQuestionId).distinct()
        val updatedSprint = curSprint.copy(
          courseId = courseId,
          courseCode = courseCode,
          title = if (assessmentTitle.isNotBlank()) assessmentTitle else "$courseCode Daily CBT Sprint",
          subtitle = "${updatedIds.size} High-Yield Questions • $courseTitle",
          questionCount = updatedIds.size,
          questionIds = updatedIds
        )
        cloudSyncManager?.updateDailySprintConfigForLevel(courseLevel, updatedSprint)
        cloudSyncManager?.updateDailySprintConfig(updatedSprint)
      }

      if (publishTarget == "PRACTICE_CARD" || publishTarget == "ALL_SECTIONS") {
        val curPractice = getPracticeCardForLevel(courseLevel)
        val baseIds = if (curPractice.courseId == courseId) curPractice.questionIds else emptyList()
        val updatedIds = (baseIds + targetQuestionId).distinct()
        val updatedPractice = curPractice.copy(
          isConfigured = true,
          courseId = courseId,
          courseCode = courseCode,
          courseTitle = if (assessmentTitle.isNotBlank()) assessmentTitle else courseTitle,
          questionCount = updatedIds.size,
          questionIds = updatedIds
        )
        cloudSyncManager?.updatePracticeCardConfigForLevel(courseLevel, updatedPractice)
        cloudSyncManager?.updatePracticeCardConfig(updatedPractice)
      }

      if (publishTarget == "MOCK_EXAM" || publishTarget == "ALL_SECTIONS") {
        val curMock = getMockCardForLevel(courseLevel)
        val baseIds = if (curMock.courseId == courseId) curMock.questionIds else emptyList()
        val updatedIds = (baseIds + targetQuestionId).distinct()
        val updatedMock = curMock.copy(
          isConfigured = true,
          courseId = courseId,
          courseCode = courseCode,
          courseTitle = courseTitle,
          examTitle = if (assessmentTitle.isNotBlank()) assessmentTitle else "$courseCode Mock CBT Exam",
          questionCount = updatedIds.size,
          durationMinutes = 30,
          questionIds = updatedIds
        )
        cloudSyncManager?.updateMockCardConfigForLevel(courseLevel, updatedMock)
        cloudSyncManager?.updateMockCardConfig(updatedMock)
      }

      loadStats()
      onDone()
    }
  }

  fun deleteQuestion(q: QuestionEntity) {
    viewModelScope.launch {
      cloudSyncManager?.deleteQuestionCloud(q)
      adminRepository.deleteQuestion(q)
      loadStats()
    }
  }

  fun clearAllQuestions() {
    viewModelScope.launch {
      cloudSyncManager?.clearAllQuestionsCloud()
      adminRepository.clearAllQuestions()
      loadStats()
    }
  }

  fun createExam(
    courseId: Long,
    title: String,
    desc: String,
    durationMinutes: Int,
    questionCount: Int,
    isPremium: Boolean,
    onDone: () -> Unit
  ) {
    viewModelScope.launch {
      val course = academicRepository.getCourseById(courseId)
      val exam = ExamEntity(
        courseId = courseId,
        title = title,
        description = desc,
        durationMinutes = durationMinutes,
        totalQuestions = questionCount,
        isPremium = isPremium,
        isPublished = true,
        remoteCourseId = course?.remoteId
      )
      val id = adminRepository.saveExam(exam)
      cloudSyncManager?.broadcastExam(exam.copy(id = id))
      loadStats()
      onDone()
    }
  }

  fun deleteExam(exam: ExamEntity) {
    viewModelScope.launch {
      cloudSyncManager?.deleteExamCloud(exam)
      adminRepository.deleteExam(exam)
      loadStats()
    }
  }

  fun createMaterial(
    courseId: Long,
    topicId: Long,
    title: String,
    desc: String,
    type: String,
    body: String,
    isPremium: Boolean,
    externalUrl: String? = null,
    onDone: () -> Unit
  ) {
    viewModelScope.launch {
      val course = academicRepository.getCourseById(courseId)
      val mat = StudyMaterialEntity(
        courseId = courseId,
        topicId = topicId,
        title = title,
        description = desc,
        contentType = type,
        contentBody = body,
        externalUrl = externalUrl,
        isPremium = isPremium,
        remoteCourseId = course?.remoteId
      )
      val id = adminRepository.saveMaterial(mat)
      cloudSyncManager?.broadcastMaterial(mat.copy(id = id))
      loadStats()
      onDone()
    }
  }

  fun deleteMaterial(mat: StudyMaterialEntity) {
    viewModelScope.launch {
      cloudSyncManager?.deleteMaterialCloud(mat)
      adminRepository.deleteMaterial(mat)
      loadStats()
    }
  }

  // Google Drive & Course Libraries Management
  fun createLibrary(
    courseId: Long,
    courseCode: String,
    name: String,
    desc: String,
    url: String,
    onDone: () -> Unit
  ) {
    viewModelScope.launch {
      val lib = CourseLibraryEntity(
        courseId = courseId,
        courseCode = courseCode,
        name = name,
        description = desc,
        externalUrl = url,
        isPublished = true
      )
      val id = adminRepository.saveLibrary(lib)
      cloudSyncManager?.broadcastLibrary(lib.copy(id = id))
      loadStats()
      onDone()
    }
  }

  fun updateLibrary(lib: CourseLibraryEntity, onDone: () -> Unit) {
    viewModelScope.launch {
      adminRepository.updateLibrary(lib)
      cloudSyncManager?.broadcastLibrary(lib)
      loadStats()
      onDone()
    }
  }

  fun deleteLibrary(lib: CourseLibraryEntity) {
    viewModelScope.launch {
      cloudSyncManager?.deleteLibraryCloud(lib)
      adminRepository.deleteLibrary(lib)
      loadStats()
    }
  }

  // Primary & Secondary Admin Management
  fun addSecondaryAdmin(
    creator: UserEntity,
    fullName: String,
    email: String,
    phone: String,
    pass: String,
    permissions: String,
    assignedCourses: String,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val res = adminRepository.addSecondaryAdmin(creator, fullName, email, phone, pass, permissions, assignedCourses)
      res.fold(
        onSuccess = { newAdminId ->
          val newAdmin = adminRepository.getAdminById(newAdminId)
          if (newAdmin != null) {
            cloudSyncManager?.broadcastProfile(newAdmin)
          }
          loadStats()
          onResult(true, null)
        },
        onFailure = { onResult(false, it.message) }
      )
    }
  }

  fun updateAdminPermissions(
    modifier: UserEntity,
    adminId: Long,
    permissions: String,
    assignedCourses: String,
    isActive: Boolean,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val res = adminRepository.updateAdminPermissions(modifier, adminId, permissions, assignedCourses, isActive)
      res.fold(
        onSuccess = {
          val updated = adminRepository.getAdminById(adminId)
          if (updated != null) {
            cloudSyncManager?.broadcastProfile(updated)
          }
          loadStats()
          onResult(true, null)
        },
        onFailure = { onResult(false, it.message) }
      )
    }
  }

  fun removeAdmin(
    remover: UserEntity,
    adminId: Long,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val res = adminRepository.removeAdmin(remover, adminId)
      res.fold(
        onSuccess = {
          val demoted = adminRepository.getUserById(adminId)
          if (demoted != null) {
            cloudSyncManager?.broadcastProfile(demoted)
          }
          loadStats()
          onResult(true, null)
        },
        onFailure = { onResult(false, it.message) }
      )
    }
  }

  // Live Cloud Synchronization & Push Methods
  fun pushAllToCloud(onComplete: (com.example.data.sync.SyncReport) -> Unit) {
    viewModelScope.launch {
      val report = cloudSyncManager?.pushAllContentToCloud()
        ?: com.example.data.sync.SyncReport(false, message = "Cloud sync manager unavailable")
      loadStats()
      onComplete(report)
    }
  }

  fun pullLatestFromCloud(onComplete: (com.example.data.sync.SyncReport) -> Unit) {
    viewModelScope.launch {
      val report = cloudSyncManager?.pullLatestFromCloud()
        ?: com.example.data.sync.SyncReport(false, message = "Cloud sync manager unavailable")
      loadStats()
      onComplete(report)
    }
  }

  fun testCloudConnection(onResult: (String) -> Unit) {
    viewModelScope.launch {
      val res = cloudSyncManager?.testSupabaseConnection() ?: "Cloud sync manager unavailable"
      onResult(res)
    }
  }

  fun broadcastAnnouncement(title: String, message: String, priority: String, onDone: () -> Unit) {
    viewModelScope.launch {
      cloudSyncManager?.broadcastAnnouncement(title, message, priority)
      onDone()
    }
  }

  fun exportQuestionsJson(onResult: (String) -> Unit) {
    viewModelScope.launch {
      val json = cloudSyncManager?.exportQuestionsToJson() ?: "{}"
      onResult(json)
    }
  }

  fun importQuestionsJson(json: String, onResult: (Result<Int>) -> Unit) {
    viewModelScope.launch {
      val result: Result<Int> = cloudSyncManager?.importQuestionsFromJson(json)
        ?: Result.failure(Exception("Cloud sync unavailable"))
      loadStats()
      onResult(result)
    }
  }

  fun tutorAdminRequest(action: String, payload: org.json.JSONObject = org.json.JSONObject(), onResult: (Result<String>) -> Unit = {}) {
    viewModelScope.launch {
      onResult(adminRepository.tutorAdminRequest(action, payload))
    }
  }

  fun getSupabaseProjectId(): String = cloudSyncManager?.getSupabaseProjectId() ?: "zvmiquntlxmiotlfpumc"
  fun getSupabaseUrl(): String = cloudSyncManager?.getSupabaseUrl() ?: "https://zvmiquntlxmiotlfpumc.supabase.co"
  fun getSupabaseKey(): String = cloudSyncManager?.getSupabaseKey() ?: ""
  fun updateSupabaseKey(key: String) { cloudSyncManager?.setSupabaseKey(key) }

  fun getFirebaseProjectId(): String = cloudSyncManager?.getFirebaseProjectId() ?: "zvmiquntlxmiotlfpumc"
  fun updateFirebaseProjectId(id: String) { cloudSyncManager?.setSupabaseKey(id) }
}
