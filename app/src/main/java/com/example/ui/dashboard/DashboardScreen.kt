package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarToday
import com.example.data.util.CalendarUtil
import com.example.data.util.CalendarDayItem
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.ExamAttemptEntity
import com.example.data.local.entity.ExamEntity
import com.example.data.local.entity.UserEntity
import com.example.ui.components.MedicalRadiographyEmblem
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.getCardTheme
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.ProfessionalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondarySlate
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.DashboardViewModel
import com.example.data.util.LevelClassifier
import java.text.SimpleDateFormat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import java.util.Calendar
import java.util.Date
import java.util.Locale
com.example.ui.components.DashboardPageSkeleton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
  user: UserEntity,
  dashboardViewModel: DashboardViewModel,
  onStartPractice: (courseId: Long) -> Unit,
  onStartExam: (ExamEntity) -> Unit,
  onNavigateToMaterials: () -> Unit,
  onNavigateToSubscription: () -> Unit,
  onNavigateToResults: (attemptId: Long) -> Unit,
  onNavigateToCourses: () -> Unit,
  onNavigateToNotifications: () -> Unit = {},
  onStartPracticeAdvanced: (courseId: Long, questionCount: Int, customTitle: String?, customCode: String?, questionIds: List<Long>) -> Unit = { id, _, _, _, _ -> onStartPractice(id) }
) {
  var showInitialSkeleton by remember { mutableStateOf(true) }
  LaunchedEffect(Unit) { kotlinx.coroutines.delay(650); showInitialSkeleton = false }

  LaunchedEffect(user.id, user.level) {
    dashboardViewModel.loadDashboard(user)
  }

  val dailyAllowance by dashboardViewModel.dailyAllowance.collectAsState()
  val recentAttempts by dashboardViewModel.recentAttempts.collectAsState()
  val activeExams by dashboardViewModel.activeExams.collectAsState()
  val announcements by dashboardViewModel.announcements.collectAsState()
  val isSyncing by dashboardViewModel.isSyncing.collectAsState()
  val dailySprint by dashboardViewModel.dailySprintConfig.collectAsState()
  val practiceCard by dashboardViewModel.practiceCardConfig.collectAsState()
  val mockCard by dashboardViewModel.mockCardConfig.collectAsState()
  val globalCardStyle by dashboardViewModel.globalCardStyle.collectAsState()
  val sprintTheme = getCardTheme(dailySprint.theme.ifBlank { globalCardStyle })

  val greeting = rememberGreeting()
  val firstName = user.fullName.split(" ").firstOrNull() ?: user.fullName
  var pendingMockExam by remember { mutableStateOf<ExamEntity?>(null) }

  if (pendingMockExam != null) {
    val exam = pendingMockExam!!
    val isDeadlinePassed = mockCard.deadlineTimestamp > 0L && System.currentTimeMillis() >= mockCard.deadlineTimestamp
    val targetSession = mockCard.sessionId.trim().ifBlank { "Session 1" }
    val incomingCode = LevelClassifier.extractCourseCode(mockCard.courseCode)
      ?: LevelClassifier.extractCourseCode(exam.title)

    val existingAttempt = recentAttempts.firstOrNull { att ->
      val meta = try {
        if (att.answersJson.startsWith("{")) org.json.JSONObject(att.answersJson).optJSONObject("_meta") else null
      } catch (_: Exception) { null }

      val attemptSession = meta?.optString("session_id")?.takeIf { it.isNotBlank() } ?: "Session 1"
      val matchesSession = attemptSession.equals(targetSession, ignoreCase = true)
      if (!matchesSession) return@firstOrNull false

      val attemptCode = LevelClassifier.extractCourseCode(att.courseTitle)
        ?: LevelClassifier.extractCourseCode(att.examTitle)

      val isAttemptMock = (att.examId != null && att.examId > 0) ||
        att.examTitle.contains("Mock", ignoreCase = true) ||
        att.examTitle.contains("CBT", ignoreCase = true) ||
        att.examTitle.contains("Assessment", ignoreCase = true) ||
        att.examTitle.contains("Exam", ignoreCase = true) ||
        att.examTitle.contains("Continuous", ignoreCase = true) ||
        (meta?.optBoolean("is_mock_exam") == true)

      val matchesCourse = when {
        incomingCode != null && attemptCode != null -> incomingCode.equals(attemptCode, ignoreCase = true)
        incomingCode != null -> att.courseTitle.contains(incomingCode, ignoreCase = true) || att.examTitle.contains(incomingCode, ignoreCase = true)
        attemptCode != null && mockCard.courseCode.isNotBlank() -> mockCard.courseCode.contains(attemptCode, ignoreCase = true) || exam.title.contains(attemptCode, ignoreCase = true)
        else -> (att.examId == exam.id) || att.examTitle.equals(exam.title, ignoreCase = true) || isAttemptMock
      }

      matchesCourse
    }
    val isAlreadyAttempted = existingAttempt != null

    AlertDialog(
      onDismissRequest = { pendingMockExam = null },
      icon = {
        Surface(
          shape = CircleShape,
          color = when {
            isAlreadyAttempted -> Color(0xFF0F766E).copy(alpha = 0.15f)
            isDeadlinePassed -> Color(0xFFEF4444).copy(alpha = 0.12f)
            else -> Color(0xFF0F766E).copy(alpha = 0.12f)
          },
          modifier = Modifier.size(52.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = when {
                isAlreadyAttempted -> Icons.Default.CheckCircle
                isDeadlinePassed -> Icons.Default.Lock
                else -> Icons.Default.Assignment
              },
              contentDescription = null,
              tint = if (isDeadlinePassed && !isAlreadyAttempted) Color(0xFFEF4444) else Color(0xFF0F766E),
              modifier = Modifier.size(28.dp)
            )
          }
        }
      },
      title = {
        Text(
          text = when {
            isAlreadyAttempted -> "Examination Already Completed"
            isDeadlinePassed -> "Mock CBT Session Closed"
            else -> "Ready to Begin Examination?"
          },
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth()
        )
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = exam.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Course: ${mockCard.courseCode.ifBlank { exam.title }} • ${mockCard.courseTitle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Text(
                text = "Live Session: ${mockCard.sessionId.ifBlank { "Session 1" }}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ProfessionalBlue
              )
              Text(
                text = "Duration: ${exam.durationMinutes} Minutes (Strict Auto-Submit)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Text(
                text = "Questions: ${exam.totalQuestions} Departmental Questions",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              if (mockCard.deadlineString.isNotBlank()) {
                Text(
                  text = "Session Deadline: ${mockCard.deadlineString}",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (isDeadlinePassed) Color(0xFFEF4444) else Color(0xFFB45309)
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "Candidate: ${user.fullName}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "ID / Phone: ${user.phoneNumber.ifBlank { user.email }} • Level: ${user.level}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          if (isAlreadyAttempted && existingAttempt != null) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(0xFF0F766E).copy(alpha = 0.12f),
              border = BorderStroke(1.dp, Color(0xFF0F766E).copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "Score Achieved: ${existingAttempt.score}%",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color(0xFF0F766E)
                )
                Text(
                  text = "One Attempt Rule: You have already submitted your official examination for this session. Review your official grading and answers below.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
            }
          } else if (isDeadlinePassed) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(0xFFEF4444).copy(alpha = 0.1f),
              border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.3f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "This examination session has closed. Submissions are no longer accepted for this session.",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFDC2626),
                modifier = Modifier.padding(10.dp)
              )
            }
          } else {
            Text(
              text = "• One-Attempt Rule: You can take this examination once per session.\n• Anti-Cheating & Exam Lockdown: Leaving the exam window or switching apps will immediately terminate and submit your test.\n• Strict Deadline & Duration: Once started, the timer runs continuously.\n• Your score is logged securely on the departmental score sheet.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      },
      confirmButton = {
        if (isAlreadyAttempted && existingAttempt != null) {
          Button(
            onClick = {
              val attemptId = existingAttempt.id
              pendingMockExam = null
              onNavigateToResults(attemptId)
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.testTag("view_mock_result_btn")
          ) {
            Text("View Official Result")
          }
        } else if (!isDeadlinePassed) {
          Button(
            onClick = {
              val current = pendingMockExam
              pendingMockExam = null
              if (current != null) {
                onStartExam(current)
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.testTag("start_mock_exam_btn")
          ) {
            Text("Begin Examination")
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingMockExam = null }) {
          Text(if (isDeadlinePassed || isAlreadyAttempted) "Close" else "Cancel")
        }
      }
    )
  }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background
  ) {
    PullToRefreshBox(
      isRefreshing = isSyncing,
      onRefresh = { dashboardViewModel.syncWithCloud(user) {}       }
},
      modifier = Modifier.fillMaxSize()
    ) {
      if (showInitialSkeleton && recentAttempts.isEmpty() && announcements.isEmpty() && activeExams.isEmpty()) {
        DashboardPageSkeleton()
      } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 14.dp)
      ) {
      // 1. Top Bar (Avatar + Hello Greeting + Date Pill + Sync, inspired by reference image images (4).jpeg)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          // Circular Avatar
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
          ) {
            val initial = firstName.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
            Text(
              text = initial,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          }

          Spacer(modifier = Modifier.width(12.dp))

          Column {
            Text(
              text = "Hello, $firstName 👋",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.padding(top = 2.dp)
            ) {
              Text(
                text = "Today, ${SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date())} • ${user.level}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
        }

        // Live Cloud Sync Action Button
        Surface(
          onClick = { dashboardViewModel.syncWithCloud(user) {} },
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (isSyncing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ProfessionalBlue)
            } else {
              Icon(Icons.Default.Sync, contentDescription = "Sync", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 2. Daily Challenge Hero Banner (matching Phone 1 in images (4).jpeg)
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .clickable {
            onStartPracticeAdvanced(
              dailySprint.courseId,
              dailySprint.questionCount,
              dailySprint.title,
              dailySprint.courseCode,
              dailySprint.questionIds
            )
          },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = sprintTheme.primaryColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, sprintTheme.accentColor.copy(alpha = 0.4f))
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                colors = sprintTheme.gradientColors
              )
            )
            .padding(20.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = sprintTheme.accentColor.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, sprintTheme.accentColor.copy(alpha = 0.5f))
              ) {
                Text(
                  text = dailySprint.badge,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = sprintTheme.accentColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }

              Spacer(modifier = Modifier.height(8.dp))

              Text(
                text = dailySprint.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                  fontWeight = FontWeight.Bold,
                  lineHeight = 28.sp
                ),
                color = Color.White
              )

              Text(
                text = dailySprint.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
              )

              Spacer(modifier = Modifier.height(14.dp))

              // Student Avatar Row + Action Button
              Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                  repeat(3) { i ->
                    Box(
                      modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                          when (i) {
                            0 -> MedicalTeal
                            1 -> WarningAmber
                            else -> ProfessionalBlue
                          }
                        ),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(
                        text = ('A' + i).toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        fontSize = 10.sp
                      )
                    }
                  }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                  text = dailySprint.activeStudentsText,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFC7D2FE)
                )
              }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Visual 3D Caduceus Accent
            MedicalRadiographyEmblem(
              size = 64.dp,
              showBorder = true,
              borderColor = WarningAmber
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 3. Weekday Calendar / Study Streak Strip (matching reference images (4).jpeg)
      WeekdayCalendarStrip()

      Spacer(modifier = Modifier.height(16.dp))

      // 4. "Your Plan" / Core Academic Modules Section (Asymmetric cards matching reference image)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Your Plan & Courses",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground
        )
        Text(
          text = "View All",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.clickable { onNavigateToCourses() }
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Taller Left Card: Active Department Practice Course or "Coming Soon..."
        if (practiceCard.isConfigured && practiceCard.courseId > 0L && LevelClassifier.matchesUserLevel(user, practiceCard.courseCode, null)) {
          Surface(
            modifier = Modifier
              .weight(1f)
              .height(190.dp)
              .clickable {
                onStartPracticeAdvanced(
                  practiceCard.courseId,
                  practiceCard.questionCount,
                  practiceCard.courseTitle,
                  practiceCard.courseCode,
                  practiceCard.questionIds
                )
              },
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFFFEF3C7), // Warm soft amber
            border = BorderStroke(1.dp, Color(0xFFFDE68A))
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = Color(0xFFF59E0B).copy(alpha = 0.2f)
                ) {
                  Text(
                    text = practiceCard.courseCode.ifBlank { "ANA 201" },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFB45309),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = practiceCard.courseTitle.ifBlank { "Clinical Practice Questions" },
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color(0xFF78350F),
                  maxLines = 2
                )
                Text(
                  text = "${practiceCard.questionCount} Questions",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF92400E)
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Practice",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = Color(0xFFB45309)
                )
                Surface(
                  shape = CircleShape,
                  color = Color(0xFFB45309),
                  modifier = Modifier.size(32.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.PlayArrow,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            }
          }
        } else {
          // Professional Coming Soon... state
          Surface(
            modifier = Modifier
              .weight(1f)
              .height(190.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                  Text(
                    text = "PRACTICE CARD",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "Coming soon..",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "New clinical questions and case scenarios will appear here once published.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 3
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Pending",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                  modifier = Modifier.size(32.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Lock,
                      contentDescription = "Coming Soon",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
              }
            }
          }
        }

        // Right Stacked Column (Mock Exam + Study Notes)
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Card: Mock Exams (Filtered strictly to student's academic level)
          val isMockCardLevelMatch = mockCard.isConfigured && (mockCard.courseId > 0L || mockCard.questionIds.isNotEmpty()) && LevelClassifier.matchesUserLevel(user, mockCard.courseCode, null)
          val levelMatchingExams = activeExams.filter { LevelClassifier.matchesUserLevel(user, it.title, null) }
          val isMockActive = isMockCardLevelMatch || levelMatchingExams.isNotEmpty()

          if (isMockActive) {
            val resolvedCourseId = if (isMockCardLevelMatch && mockCard.courseId > 0L) mockCard.courseId else (levelMatchingExams.firstOrNull()?.courseId ?: 0L)
            val cardTargetSession = mockCard.sessionId.trim().ifBlank { "Session 1" }
            val cardIncomingCode = LevelClassifier.extractCourseCode(mockCard.courseCode)
            val completedCardAttempt = recentAttempts.firstOrNull { att ->
              val meta = try {
                if (att.answersJson.startsWith("{")) org.json.JSONObject(att.answersJson).optJSONObject("_meta") else null
              } catch (_: Exception) { null }
              val attSession = meta?.optString("session_id")?.takeIf { it.isNotBlank() } ?: "Session 1"
              if (!attSession.equals(cardTargetSession, ignoreCase = true)) return@firstOrNull false

              val attCode = LevelClassifier.extractCourseCode(att.courseTitle)
                ?: LevelClassifier.extractCourseCode(att.examTitle)
              val isAttemptMock = (att.examId != null && att.examId > 0) ||
                att.examTitle.contains("Mock", ignoreCase = true) ||
                att.examTitle.contains("CBT", ignoreCase = true) ||
                att.examTitle.contains("Assessment", ignoreCase = true) ||
                att.examTitle.contains("Exam", ignoreCase = true) ||
                att.examTitle.contains("Continuous", ignoreCase = true) ||
                (meta?.optBoolean("is_mock_exam") == true)

              if (cardIncomingCode != null && attCode != null) {
                cardIncomingCode.equals(attCode, ignoreCase = true)
              } else {
                isAttemptMock
              }
            }
            val isCardAttemptCompleted = completedCardAttempt != null

            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .clickable {
                  val exam = if (isMockCardLevelMatch || mockCard.isConfigured) {
                    ExamEntity(
                      id = if (mockCard.examId > 0) mockCard.examId else System.currentTimeMillis(),
                      courseId = resolvedCourseId,
                      title = mockCard.examTitle.ifBlank { "${mockCard.courseCode.ifBlank { "${user.level} CBT" }} Mock CBT" },
                      description = "Official departmental timed CBT examination simulation.",
                      durationMinutes = if (mockCard.durationMinutes > 0) mockCard.durationMinutes else 30,
                      totalQuestions = if (mockCard.questionCount > 0) mockCard.questionCount else 15,
                      isPublished = true
                    )
                  } else {
                    levelMatchingExams.firstOrNull() ?: ExamEntity(
                      id = System.currentTimeMillis(),
                      courseId = resolvedCourseId,
                      title = "${user.level} Mock CBT",
                      description = "Official departmental timed CBT examination simulation.",
                      durationMinutes = 30,
                      totalQuestions = 15,
                      isPublished = true
                    )
                  }
                  pendingMockExam = exam
                },
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFFCCFBF1), // Soft teal
              border = BorderStroke(1.dp, Color(0xFF99F6E4))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = if (isCardAttemptCompleted) "${mockCard.examTitle.ifBlank { "Mock CBT" }} • Completed" else mockCard.examTitle.ifBlank { "Mock CBT" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0F766E),
                    maxLines = 1
                  )
                  Text(
                    text = if (isCardAttemptCompleted) "Score: ${completedCardAttempt.score}% • Submitted for $cardTargetSession" else "${if (isMockCardLevelMatch) mockCard.courseCode else (levelMatchingExams.firstOrNull()?.title ?: user.level)} • ${mockCard.durationMinutes}m Timed",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF115E59)
                  )
                }
                Surface(
                  shape = CircleShape,
                  color = Color(0xFF0F766E),
                  modifier = Modifier.size(28.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(if (isCardAttemptCompleted) Icons.Default.CheckCircle else Icons.Default.Assignment, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          } else {
            // Professional Coming Soon... state for Mock CBT
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .height(90.dp),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Mock CBT",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "Coming soon for ${user.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                  modifier = Modifier.size(28.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Lock, contentDescription = "Coming Soon", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                  }
                }
              }
            }
          }

          // Card: Study Notes (Soft Sky Blue)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .height(90.dp)
              .clickable(onClick = onNavigateToMaterials),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFE0E7FF), // Soft lavender
            border = BorderStroke(1.dp, Color(0xFFC7D2FE))
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Lecture Notes",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color(0xFF3730A3)
                )
                Text(
                  text = "Curated Packs",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF4338CA)
                )
              }
              Surface(
                shape = CircleShape,
                color = Color(0xFF3730A3),
                modifier = Modifier.size(28.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 5. Daily Allowance Counter
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text(
                text = "Daily Practice Allowance",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = if (user.isPremium || user.role == "ADMIN") "Unlimited questions active (Premium Account)" else "$dailyAllowance / 15 questions remaining today",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(
              imageVector = if (user.isPremium) Icons.Default.Stars else Icons.Default.Timer,
              contentDescription = null,
              tint = if (user.isPremium) WarningAmber else ProfessionalBlue
            )
          }

          if (!user.isPremium && user.role != "ADMIN") {
            Spacer(modifier = Modifier.height(10.dp))
            val progress = (dailyAllowance.toFloat() / 15f).coerceIn(0f, 1f)
            LinearProgressIndicator(
              progress = { progress },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
              color = if (dailyAllowance > 4) ProfessionalBlue else WarningAmber,
              trackColor = Color(0xFFE2E8F0)
            )
          }
        }
      }

      // 6. Live Announcements (if any)
      if (announcements.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        val latestAnn = announcements.first()
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onNavigateToNotifications() },
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
          ) {
            Box(
              modifier = Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = latestAnn.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                  color = WarningAmber.copy(alpha = 0.2f),
                  shape = RoundedCornerShape(4.dp)
                ) {
                  Text(
                    text = latestAnn.priority,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = WarningAmber,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.height(3.dp))
              Text(
                text = latestAnn.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      // 7. Recent Result Review
      if (recentAttempts.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Latest Assessment",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Full Review",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable {
              val first = recentAttempts.firstOrNull()
              if (first != null) onNavigateToResults(first.id)
            }
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        val firstAttempt = recentAttempts.first()
        val percent = if (firstAttempt.totalQuestions > 0) (firstAttempt.score * 100) / firstAttempt.totalQuestions else 0
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onNavigateToResults(firstAttempt.id) },
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = firstAttempt.examTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = firstAttempt.courseTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (percent >= 50) SuccessGreen.copy(alpha = 0.15f) else Color(0xFFEF4444).copy(alpha = 0.15f)
            ) {
              Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (percent >= 50) SuccessGreen else Color(0xFFEF4444),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}
}

/**
 * Modern Weekday Calendar Strip inspired by reference image images (4).jpeg
 */
/**
 * Modern Weekday Calendar Strip
 * Automatically and precisely calculates the 7 days of the week (Monday through Sunday)
 * using true calendar math across all month boundaries, leap years, and year-ends.
 * Enables interactive date selection, week navigation, and persistent "Today" tracking.
 */
@Composable
fun WeekdayCalendarStrip() {
  var weekOffset by remember { mutableStateOf(0) }
  val weekDays = remember(weekOffset) {
    CalendarUtil.getWeekDays(weekOffset = weekOffset)
  }
  val todayKey = remember { CalendarUtil.getTodayKey() }
  var selectedDateKey by remember { mutableStateOf(todayKey) }
  val monthYearHeader = remember(weekDays) {
    CalendarUtil.getWeekHeaderLabel(weekDays)
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
      // Sleek Header with Month/Year and navigation arrows
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.CalendarToday,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = monthYearHeader,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (weekOffset != 0) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
              modifier = Modifier
                .padding(end = 4.dp)
                .clickable {
                  weekOffset = 0
                  selectedDateKey = todayKey
                }
            ) {
              Text(
                text = "Today",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
          IconButton(
            onClick = { weekOffset-- },
            modifier = Modifier.size(26.dp)
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Previous Week",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp)
            )
          }
          IconButton(
            onClick = { weekOffset++ },
            modifier = Modifier.size(26.dp)
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Next Week",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      // 7-day strip (Mon - Sun) with equal proportional weights for responsive across-device layout
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        weekDays.forEach { day ->
          val isSelected = (day.dateKey == selectedDateKey)
          val isToday = day.isToday

          Box(
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 2.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable { selectedDateKey = day.dateKey },
            contentAlignment = Alignment.Center
          ) {
            if (isSelected) {
              // Active pill matching reference image design
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 8.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = day.dayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    fontSize = 11.sp
                  )
                  Spacer(modifier = Modifier.height(3.dp))
                  Text(
                    text = "${day.dayNumber}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary
                  )
                }
              }
            } else {
              // Inactive day
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = day.dayName,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                  fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                  text = "${day.dayNumber}",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                  color = MaterialTheme.colorScheme.onSurface
                )
                if (isToday) {
                  Spacer(modifier = Modifier.height(3.dp))
                  Box(
                    modifier = Modifier
                      .size(4.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primary)
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun rememberGreeting(): String {
  val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
  return when {
    hour < 12 -> "Good morning"
    hour < 17 -> "Good afternoon"
    else -> "Good evening"
  }
}
