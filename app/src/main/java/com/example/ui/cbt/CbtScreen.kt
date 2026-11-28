package com.example.ui.cbt

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.UserEntity
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ProfessionalBlue
import com.example.ui.theme.ProfessionalBlueLight
import com.example.ui.theme.ReviewPurple
import com.example.ui.theme.ReviewPurpleLight
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenLight
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.MedicalTeal
import com.example.ui.viewmodel.CbtViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CbtScreen(
  user: UserEntity,
  cbtViewModel: CbtViewModel,
  onExamSubmitted: (attemptId: Long) -> Unit,
  onNavigateBack: () -> Unit,
  onNavigateToSubscription: () -> Unit
) {
  val sessionState by cbtViewModel.sessionState.collectAsState()
  var showNavigatorSheet by remember { mutableStateOf(false) }
  var showExitConfirmDialog by remember { mutableStateOf(false) }

  BackHandler {
    if (showExitConfirmDialog) {
      showExitConfirmDialog = false
    } else if (showNavigatorSheet) {
      showNavigatorSheet = false
    } else if (sessionState.showSubmissionDialog) {
      cbtViewModel.showSubmissionPrompt(false)
    } else if (sessionState.isExamMode && !sessionState.isSubmitted) {
      showExitConfirmDialog = true
    } else {
      onNavigateBack()
    }
  }

  if (showExitConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showExitConfirmDialog = false },
      title = { Text("Leave Examination?", fontWeight = FontWeight.Bold) },
      text = { Text("Are you sure you want to exit? Your active exam progress will be cancelled.") },
      confirmButton = {
        Button(
          onClick = {
            showExitConfirmDialog = false
            onNavigateBack()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Leave Exam")
        }
      },
      dismissButton = {
        TextButton(onClick = { showExitConfirmDialog = false }) {
          Text("Continue Exam")
        }
      }
    )
  }

  // Navigate when submitted
  LaunchedEffect(sessionState.isSubmitted, sessionState.submittedAttemptId, sessionState.isAlreadyAttempted) {
    if (sessionState.isSubmitted && sessionState.submittedAttemptId != null && !sessionState.isAlreadyAttempted) {
      onExamSubmitted(sessionState.submittedAttemptId!!)
    }
  }

  // Anti-Cheating & Exam Lockdown:
  // Leaving the exam window or switching apps terminates and auto-submits the exam immediately.
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, sessionState.isExamMode, sessionState.isSubmitted) {
    val observer = LifecycleEventObserver { _, event ->
      if (sessionState.isExamMode && !sessionState.isSubmitted && !sessionState.isLoading && sessionState.questions.isNotEmpty()) {
        if (event == Lifecycle.Event.ON_STOP) {
          Log.w("CbtScreen", "User switched app or minimized window during live examination. Auto-submitting due to anti-cheating policy.")
          cbtViewModel.submitExam(user, "TERMINATED_APP_SWITCH")
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  // Allowance Exhausted State check
  if (sessionState.isAllowanceExhausted && !sessionState.isExamMode) {
    AllowanceExhaustedDialog(
      onUpgrade = onNavigateToSubscription,
      onClose = onNavigateBack
    )
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = sessionState.examTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = if (sessionState.isExamMode) "Timed Mock Examination" else {
                if (user.isPremium || user.role == "ADMIN") "Unlimited Practice (Premium)"
                else "${sessionState.dailyAllowanceRemaining} free questions remaining today"
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = {
            if (showNavigatorSheet) {
              showNavigatorSheet = false
            } else if (sessionState.isExamMode && !sessionState.isSubmitted) {
              showExitConfirmDialog = true
            } else {
              onNavigateBack()
            }
          }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
          }
        },
        actions = {
          // Timer if exam mode
          if (sessionState.isExamMode) {
            val minutes = sessionState.timeRemainingSeconds / 60
            val seconds = sessionState.timeRemainingSeconds % 60
            val isUrgent = sessionState.timeRemainingSeconds < 180

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (isUrgent) Color(0xFFEF4444) else MaterialTheme.colorScheme.primaryContainer,
              border = BorderStroke(1.dp, if (isUrgent) Color.White else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
              modifier = Modifier.padding(end = 8.dp)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = if (isUrgent) Color.White else MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "%02d:%02d".format(minutes, seconds),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = if (isUrgent) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                )
              }
            }
          }

          // Navigator Button for mobile
          Button(
            onClick = { showNavigatorSheet = true },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.padding(end = 8.dp)
          ) {
            Text(
              text = "${sessionState.currentIndex + 1}/${sessionState.questions.size}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onBackground,
          navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
      )
    },
    bottomBar = {
      // Bottom Action Controls
      CbtBottomBar(
        hasPrevious = sessionState.currentIndex > 0,
        hasNext = sessionState.currentIndex < sessionState.questions.size - 1,
        isMarked = sessionState.markedForReview.contains(sessionState.currentIndex),
        onPrevious = { cbtViewModel.previousQuestion() },
        onNext = { cbtViewModel.nextQuestion() },
        onToggleMark = { cbtViewModel.toggleMarkForReview() },
        onSubmit = { cbtViewModel.showSubmissionPrompt(true) }
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .background(MaterialTheme.colorScheme.background)
    ) {
      if (sessionState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
      } else if (sessionState.isAlreadyAttempted) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Icon(
              imageVector = Icons.Default.CheckCircle,
              contentDescription = null,
              modifier = Modifier.size(56.dp),
              tint = Color(0xFF0F766E)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = "Examination Already Completed",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "You have already completed and submitted your examination for ${sessionState.sessionId}. In accordance with departmental rules, only one attempt is permitted per session.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              if (sessionState.submittedAttemptId != null) {
                Button(
                  onClick = { onExamSubmitted(sessionState.submittedAttemptId!!) },
                  colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                  shape = RoundedCornerShape(10.dp)
                ) {
                  Text("View Official Result")
                }
              }
              OutlinedButton(
                onClick = onNavigateBack,
                shape = RoundedCornerShape(10.dp)
              ) {
                Text("Return to Dashboard")
              }
            }
          }
        }
      } else if (sessionState.isDeadlineExpired) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = null,
              modifier = Modifier.size(56.dp),
              tint = ErrorRed
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = "Examination Session Closed",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (sessionState.deadlineString.isNotBlank()) {
                "The scheduled deadline (${sessionState.deadlineString}) for this departmental mock examination has passed. Candidate submissions are closed."
              } else {
                "This mock examination session has elapsed. Submissions are no longer accepted."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
              onClick = onNavigateBack,
              shape = RoundedCornerShape(10.dp)
            ) {
              Text("Return to Dashboard")
            }
          }
        }
      } else if (sessionState.questions.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center
        ) {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, BorderSubtle),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              Box(
                modifier = Modifier
                  .size(64.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Default.HelpOutline,
                  contentDescription = null,
                  modifier = Modifier.size(36.dp),
                  tint = MaterialTheme.colorScheme.primary
                )
              }

              Spacer(modifier = Modifier.height(16.dp))

              Surface(
                shape = RoundedCornerShape(20.dp),
                color = ProfessionalBlue.copy(alpha = 0.12f)
              ) {
                Text(
                  text = "Course Curriculum Isolated",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = ProfessionalBlue,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
              }

              Spacer(modifier = Modifier.height(10.dp))

              Text(
                text = "Questions Not Ready Yet • Coming Soon",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
              )

              Spacer(modifier = Modifier.height(8.dp))

              Text(
                text = "Official examination questions for ${sessionState.courseTitle.ifBlank { "this course" }} are currently being curated by departmental examiners and lecturers. Questions from other courses are strictly isolated to preserve exam standards and curriculum integrity.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
              )

              Spacer(modifier = Modifier.height(20.dp))

              Button(
                onClick = onNavigateBack,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Return to Dashboard", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
              }
            }
          }
        }
      } else {
        val currentQuestion = sessionState.questions.getOrNull(sessionState.currentIndex)
        if (currentQuestion != null) {
          QuestionView(
            questionIndex = sessionState.currentIndex,
            totalQuestions = sessionState.questions.size,
            question = currentQuestion,
            selectedOption = sessionState.userAnswers[sessionState.currentIndex],
            isMarked = sessionState.markedForReview.contains(sessionState.currentIndex),
            onSelectOption = { option -> cbtViewModel.selectAnswer(option, user) },
            onToggleMark = { cbtViewModel.toggleMarkForReview() }
          )
        }
      }
    }
  }

  // Pre-submission confirmation dialog (Section 7)
  if (sessionState.showSubmissionDialog) {
    val total = sessionState.questions.size
    val answered = sessionState.userAnswers.size
    val unanswered = total - answered
    val marked = sessionState.markedForReview.size

    AlertDialog(
      onDismissRequest = { cbtViewModel.showSubmissionPrompt(false) },
      title = {
        Text("Submit Examination?", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
      },
      text = {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Review your progress before final evaluation. Once submitted, your scores and explanations will be generated.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(16.dp))

          // Summary Badges
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            SubmissionMetricItem("Answered", "$answered", SuccessGreen, SuccessGreenLight)
            SubmissionMetricItem("Unanswered", "$unanswered", ErrorRed, Color(0xFFFEE2E2))
            SubmissionMetricItem("Marked", "$marked", ReviewPurple, ReviewPurpleLight)
          }

          if (unanswered > 0) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
              text = "⚠️ You have $unanswered unanswered question(s).",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = WarningAmber
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { cbtViewModel.submitExam(user) },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
          ),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("confirm_submit_exam_button")
        ) {
          Text("Submit Now")
        }
      },
      dismissButton = {
        TextButton(onClick = { cbtViewModel.showSubmissionPrompt(false) }) {
          Text("Return to Exam")
        }
      }
    )
  }

  // Question Navigator Bottom Sheet
  if (showNavigatorSheet) {
    ModalBottomSheet(
      onDismissRequest = { showNavigatorSheet = false },
      sheetState = rememberModalBottomSheetState()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Question Navigator",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "${sessionState.userAnswers.size} / ${sessionState.questions.size} Answered",
            style = MaterialTheme.typography.labelMedium,
            color = ProfessionalBlue
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Legend
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          LegendIndicator("Answered", SuccessGreen)
          LegendIndicator("Current", MaterialTheme.colorScheme.primary)
          LegendIndicator("Marked", ReviewPurple)
          LegendIndicator("Unanswered", Color(0xFFCBD5E1))
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyVerticalGrid(
          columns = GridCells.Fixed(5),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
        ) {
          itemsIndexed(sessionState.questions) { index, _ ->
            val isCurrent = index == sessionState.currentIndex
            val isAnswered = sessionState.userAnswers.containsKey(index)
            val isMarked = sessionState.markedForReview.contains(index)

            val bgColor = when {
              isCurrent -> MaterialTheme.colorScheme.primary
              isAnswered -> SuccessGreen
              isMarked -> ReviewPurple
              else -> MaterialTheme.colorScheme.surfaceVariant
            }

            val textColor = when {
              isCurrent || isAnswered || isMarked -> Color.White
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .border(
                  width = if (isCurrent) 2.dp else 1.dp,
                  color = if (isCurrent) WarningAmber else Color.Transparent,
                  shape = RoundedCornerShape(8.dp)
                )
                .clickable {
                  cbtViewModel.navigateTo(index)
                  showNavigatorSheet = false
                },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = textColor
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
          onClick = {
            showNavigatorSheet = false
            cbtViewModel.showSubmissionPrompt(true)
          },
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
          ),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Finish & Submit Exam")
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
fun QuestionView(
  questionIndex: Int,
  totalQuestions: Int,
  question: QuestionEntity,
  selectedOption: String?,
  isMarked: Boolean,
  onSelectOption: (String) -> Unit,
  onToggleMark: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp)
  ) {
    // Top question meta row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
          Text(
            text = "Question ${questionIndex + 1} of $totalQuestions",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }

      IconButton(onClick = onToggleMark) {
        Icon(
          imageVector = if (isMarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
          contentDescription = "Mark for Review",
          tint = if (isMarked) ReviewPurple else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Question Prompt Card
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp)
      ) {
        Text(
          text = question.questionText,
          style = MaterialTheme.typography.titleMedium.copy(lineHeight = 24.sp, fontWeight = FontWeight.Medium),
          color = MaterialTheme.colorScheme.onSurface
        )

        if (!question.imageUrl.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(14.dp))
          Surface(
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              com.example.ui.components.QuestionDiagramImage(
                imageUrl = question.imageUrl,
                contentDescription = "Radiographic anatomical diagram or question illustration",
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 240.dp)
                  .clip(RoundedCornerShape(8.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Clinical Reference / Diagram",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    val isDrawingQuestion = question.difficulty.equals("DRAWING", ignoreCase = true) ||
        question.correctAnswer.startsWith("DRAWING", ignoreCase = true) ||
        question.optionA == "[DRAWING_CANVAS]" ||
        (question.optionA.isBlank() && question.optionB.isBlank())

    if (isDrawingQuestion) {
      com.example.ui.components.RadiographicDrawingCanvas(
        instructionText = if (question.explanation.isNotBlank()) question.explanation else "Annotate or sketch your clinical radiographic answer on the canvas above.",
        isSubmitted = !selectedOption.isNullOrBlank(),
        onDrawingSubmitted = { strokeCount ->
          onSelectOption("DRAWING_COMPLETED ($strokeCount strokes)")
        }
      )
    } else {
      Text(
        text = "Select one answer option:",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
      )

      // Option Cards: A, B, C, D
      val options = listOf(
        "A" to question.optionA,
        "B" to question.optionB,
        "C" to question.optionC,
        "D" to question.optionD
      )

      options.forEach { (key, text) ->
        OptionCard(
          optionKey = key,
          optionText = text,
          isSelected = selectedOption.equals(key, ignoreCase = true),
          onSelect = { onSelectOption(key) }
        )
        Spacer(modifier = Modifier.height(10.dp))
      }
    }

    Spacer(modifier = Modifier.height(80.dp)) // Space for bottom bar
  }
}

@Composable
fun OptionCard(
  optionKey: String,
  optionText: String,
  isSelected: Boolean,
  onSelect: () -> Unit
) {
  val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
  val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable { onSelect() }
      .testTag("option_${optionKey}"),
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = optionKey,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      Text(
        text = optionText,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f)
      )

      if (isSelected) {
        Icon(
          Icons.Default.CheckCircle,
          contentDescription = "Selected",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp)
        )
      }
    }
  }
}

@Composable
fun CbtBottomBar(
  hasPrevious: Boolean,
  hasNext: Boolean,
  isMarked: Boolean,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onToggleMark: () -> Unit,
  onSubmit: () -> Unit
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 8.dp,
    shadowElevation = 8.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      OutlinedButton(
        onClick = onPrevious,
        enabled = hasPrevious,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.testTag("cbt_previous_button")
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Prev")
      }

      OutlinedButton(
        onClick = onToggleMark,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
          contentColor = if (isMarked) ReviewPurple else MaterialTheme.colorScheme.onSurfaceVariant
        )
      ) {
        Icon(
          if (isMarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
          contentDescription = null,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(if (isMarked) "Marked" else "Review")
      }

      if (hasNext) {
        Button(
          onClick = onNext,
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
          ),
          modifier = Modifier.testTag("cbt_next_button")
        ) {
          Text("Next")
          Spacer(modifier = Modifier.width(4.dp))
          Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
      } else {
        Button(
          onClick = onSubmit,
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
          modifier = Modifier.testTag("cbt_submit_button")
        ) {
          Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Submit")
        }
      }
    }
  }
}

@Composable
fun SubmissionMetricItem(
  label: String,
  value: String,
  tintColor: Color,
  bgColor: Color
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(bgColor)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = tintColor
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = tintColor
      )
    }
  }
}

@Composable
fun LegendIndicator(label: String, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(10.dp)
        .clip(CircleShape)
        .background(color)
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
  }
}

@Composable
fun AllowanceExhaustedDialog(
  onUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onClose,
    icon = {
      Icon(Icons.Default.Lock, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(36.dp))
    },
    title = {
      Text(
        "You've used today's free practice questions.",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center
      )
    },
    text = {
      Text(
        "You have reached today’s practice allowance. It resets tomorrow. Explore Medical Feeds for discussions, study resources, and updates in the meantime.",
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center
      )
    },
    confirmButton = {
      Button(
        onClick = onUpgrade,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        shape = RoundedCornerShape(8.dp)
      ) {
        Icon(Icons.Default.Newspaper, contentDescription = null, tint = MedicalTeal, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Explore Medical Feeds")
      }
    },
    dismissButton = {
      TextButton(onClick = onClose) {
        Text("Done for Today")
      }
    }
  )
}
