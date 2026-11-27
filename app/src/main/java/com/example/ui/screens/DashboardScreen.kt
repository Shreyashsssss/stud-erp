package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AcademicRecord
import com.example.model.Department
import com.example.model.LeaveRequest
import com.example.model.LeaveStatus
import com.example.model.MentorDirectoryEntry
import com.example.model.StudentStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationStatus
import com.example.ui.components.CampusHeaderGradient
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.RolePortalSwitcher
import com.example.ui.components.StudentStatusDotBadge
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SkyInfo

@Composable
fun DashboardScreen(
    profile: UserProfile,
    activeRole: UserRole,
    canSwitchRoles: Boolean,
    managedStudentsState: UiState<List<UserProfile>>,
    departmentMentorsState: UiState<List<MentorDirectoryEntry>>,
    recordsState: UiState<List<AcademicRecord>>,
    leavesState: UiState<List<LeaveRequest>>,
    aiPulseState: UiState<String>?,
    onSwitchRole: (UserRole) -> Unit,
    onNavigateToLeave: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onNavigateToAi: () -> Unit,
    onGenerateAiPulse: () -> Unit,
    onAddStudent: (String, String, Department, String, Int, Double, Double, String, String, () -> Unit) -> Unit,
    onRegisterMentor: (String, String, Department, String, () -> Unit) -> Unit,
    onAssignMentor: (String, String, String) -> Unit,
    onUpdateStudentStats: (String, Double, Double, StudentStatus, () -> Unit) -> Unit
) {
    val students = (managedStudentsState as? UiState.Success)?.data.orEmpty()
    val mentors = (departmentMentorsState as? UiState.Success)?.data.orEmpty()
    val records = (recordsState as? UiState.Success)?.data.orEmpty()
    val leaves = (leavesState as? UiState.Success)?.data.orEmpty()

    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showAddMentorDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<UserProfile?>(null) }
    var assigningStudent by remember { mutableStateOf<UserProfile?>(null) }

    val pendingLeaveCount = leaves.count {
        when (activeRole) {
            UserRole.MENTOR -> it.parsedStatus == LeaveStatus.PENDING_MENTOR
            UserRole.HOD -> it.parsedStatus == LeaveStatus.MENTOR_APPROVED || it.parsedStatus == LeaveStatus.PENDING_MENTOR
            UserRole.STUDENT -> it.parsedStatus == LeaveStatus.PENDING_MENTOR || it.parsedStatus == LeaveStatus.MENTOR_APPROVED
        }
    }
    val verifiedRecordsCount = records.count { it.parsedStatus == VerificationStatus.VERIFIED }
    val pendingRecordsCount = records.count { it.parsedStatus == VerificationStatus.PENDING }
    val studentRoster = students.filter { it.parsedRole == UserRole.STUDENT }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Curved Navy Banner + Overlapping Identity Card
        item {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(CampusHeaderGradient())
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 52.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "CampusERP",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "${profile.parsedDepartment.fullName} • ${activeRole.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = profile.parsedDepartment.code,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (canSwitchRoles) {
                            RolePortalSwitcher(
                                activeRole = activeRole,
                                onSelectRole = onSwitchRole
                            )
                        }
                    }
                }

                // Floating Identity Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .offset(y = (-34).dp),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonogramAvatar(
                            name = profile.fullName,
                            size = 52.dp,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${profile.rollNumber.ifBlank { profile.parsedDepartment.code }} • ${
                                    if (profile.semester > 0) "Sem ${profile.semester}" else activeRole.label
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StudentStatusDotBadge(status = profile.parsedStatus)
                    }
                }
            }
        }

        // Role-Specific KPI Overview
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .offset(y = (-24).dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = when (activeRole) {
                        UserRole.STUDENT -> "Academic Overview"
                        UserRole.MENTOR -> "Assigned Mentee Statistics"
                        UserRole.HOD -> "${profile.parsedDepartment.code} Department Analytics"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                when (activeRole) {
                    UserRole.STUDENT -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProgressMetricCard(
                                title = "Attendance",
                                primaryValue = "${"%.1f".format(profile.attendancePercent)}%",
                                subtitle = if (profile.attendancePercent >= 75.0) "Eligible (≥75%)" else "Below 75% alert",
                                progress = (profile.attendancePercent / 100.0).toFloat().coerceIn(0f, 1f),
                                accentColor = if (profile.attendancePercent >= 75.0) EmeraldSuccess else CoralError,
                                modifier = Modifier.weight(1f)
                            )
                            ProgressMetricCard(
                                title = "CGPA",
                                primaryValue = "%.2f".format(profile.cgpa),
                                subtitle = "Out of 10.00",
                                progress = (profile.cgpa / 10.0).toFloat().coerceIn(0f, 1f),
                                accentColor = RoyalIndigo,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricStatTile(
                                label = "Leaves Left",
                                value = "${profile.availableLeaves}",
                                subtitle = "${profile.usedLeaves} used",
                                dotColor = EmeraldSuccess,
                                icon = Icons.Filled.EventNote,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatTile(
                                label = "Vault Records",
                                value = "${records.size}",
                                subtitle = "$verifiedRecordsCount verified",
                                dotColor = SkyInfo,
                                icon = Icons.Filled.Description,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Quick Action Shortcuts
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onNavigateToLeave,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_apply_leave_btn")
                            ) {
                                Icon(Icons.Filled.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Apply Leave", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onNavigateToRecords,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_records_btn")
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Records", maxLines = 1)
                            }
                        }

                        // Assigned Mentor Card
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SupervisorAccount,
                                    contentDescription = "Assigned Mentor",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Assigned Faculty Mentor",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = profile.assignedMentorName.ifBlank { "Awaiting HOD Assignment" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(onClick = onNavigateToAi) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ask AI")
                                }
                            }
                        }
                    }

                    UserRole.MENTOR, UserRole.HOD -> {
                        val avgAtt = if (studentRoster.isNotEmpty()) {
                            studentRoster.map { it.attendancePercent }.average()
                        } else 0.0
                        val lowAttCount = studentRoster.count { it.attendancePercent < 75.0 }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricStatTile(
                                label = if (activeRole == UserRole.MENTOR) "My Mentees" else "Dept Students",
                                value = "${studentRoster.size}",
                                subtitle = if (activeRole == UserRole.HOD) "${mentors.size} mentors" else "Assigned to you",
                                dotColor = RoyalIndigo,
                                icon = Icons.Filled.Groups,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatTile(
                                label = "Pending Leaves",
                                value = "$pendingLeaveCount",
                                subtitle = "Action needed",
                                dotColor = AmberAccent,
                                icon = Icons.Filled.EventNote,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateToLeave() }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricStatTile(
                                label = "Avg Attendance",
                                value = if (studentRoster.isEmpty()) "—" else "${"%.1f".format(avgAtt)}%",
                                subtitle = "$lowAttCount below 75%",
                                dotColor = if (lowAttCount > 0) CoralError else EmeraldSuccess,
                                icon = if (lowAttCount > 0) Icons.Filled.Warning else Icons.Filled.TrendingUp,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatTile(
                                label = "Pending Docs",
                                value = "$pendingRecordsCount",
                                subtitle = "$verifiedRecordsCount verified",
                                dotColor = SkyInfo,
                                icon = Icons.Filled.CheckCircle,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateToRecords() }
                            )
                        }

                        // Low-Latency Gemini AI Pulse Card
                        AiDepartmentPulseCard(
                            roleLabel = activeRole.label,
                            aiPulseState = aiPulseState,
                            onGenerate = onGenerateAiPulse
                        )

                        // HOD Management Actions
                        if (activeRole == UserRole.HOD) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showAddStudentDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("hod_add_student_btn")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Student", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showAddMentorDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("hod_add_mentor_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Mentor", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scoped Student Roster (Mentor sees ONLY assigned students; HOD sees ONLY department students)
        if (activeRole == UserRole.MENTOR || activeRole == UserRole.HOD) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeRole == UserRole.MENTOR) {
                            "Assigned Students (${studentRoster.size})"
                        } else {
                            "${profile.parsedDepartment.code} Department Roster (${studentRoster.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Live Firestore",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSuccess
                    )
                }
            }

            if (managedStudentsState is UiState.Loading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (studentRoster.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Groups,
                        title = if (activeRole == UserRole.MENTOR) "No assigned mentees yet" else "No department students yet",
                        message = if (activeRole == UserRole.HOD) {
                            "Tap \"Add Student\" above to onboard students into ${profile.parsedDepartment.code} and assign them to mentors."
                        } else {
                            "Your HOD will assign students from your department to your mentor queue."
                        },
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            } else {
                items(studentRoster, key = { it.id }) { student ->
                    StudentRosterCard(
                        student = student,
                        isHod = activeRole == UserRole.HOD,
                        onEditStats = { editingStudent = student },
                        onAssignMentor = { assigningStudent = student },
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }

    // HOD: Add Student Dialog
    if (showAddStudentDialog) {
        AddStudentDialog(
            defaultDepartment = profile.parsedDepartment,
            mentors = mentors,
            hodProfile = profile,
            onDismiss = { showAddStudentDialog = false },
            onSubmit = { name, email, dept, roll, sem, att, cgpa, mId, mName ->
                onAddStudent(name, email, dept, roll, sem, att, cgpa, mId, mName) {
                    showAddStudentDialog = false
                }
            }
        )
    }

    // HOD: Add Mentor Dialog
    if (showAddMentorDialog) {
        AddMentorDialog(
            defaultDepartment = profile.parsedDepartment,
            onDismiss = { showAddMentorDialog = false },
            onSubmit = { name, email, dept, empId ->
                onRegisterMentor(name, email, dept, empId) {
                    showAddMentorDialog = false
                }
            }
        )
    }

    // Mentor / HOD: Edit Student Attendance & CGPA Dialog
    editingStudent?.let { target ->
        EditStudentMetricsDialog(
            student = target,
            onDismiss = { editingStudent = null },
            onSave = { att, cgpa, status ->
                onUpdateStudentStats(target.id, att, cgpa, status) {
                    editingStudent = null
                }
            }
        )
    }

    // HOD: Assign Mentor to Student Dialog
    assigningStudent?.let { target ->
        AssignMentorDialog(
            student = target,
            mentors = mentors,
            hodProfile = profile,
            onDismiss = { assigningStudent = null },
            onSelect = { mId, mName ->
                onAssignMentor(target.id, mId, mName)
                assigningStudent = null
            }
        )
    }
}

@Composable
private fun ProgressMetricCard(
    title: String,
    primaryValue: String,
    subtitle: String,
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = accentColor,
                trackColor = accentColor.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiDepartmentPulseCard(
    roleLabel: String,
    aiPulseState: UiState<String>?,
    onGenerate: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "AI Pulse",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Gemini Instant Pulse",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Low-latency insights • gemini-3.1-flash-lite",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                }
                TextButton(
                    onClick = onGenerate,
                    modifier = Modifier.testTag("generate_ai_pulse_btn")
                ) {
                    Text(if (aiPulseState == null) "Generate" else "Refresh")
                }
            }

            when (aiPulseState) {
                null -> Text(
                    text = "Tap Generate for an instant $roleLabel briefing on attendance risks, pending leaves, and verification backlog.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                is UiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Analyzing live metrics…", style = MaterialTheme.typography.bodySmall)
                }
                is UiState.Success -> Text(
                    text = aiPulseState.data,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                is UiState.Error -> Text(
                    text = aiPulseState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun StudentRosterCard(
    student: UserProfile,
    isHod: Boolean,
    onEditStats: () -> Unit,
    onAssignMentor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        student.attendancePercent < 75.0 -> CoralError
        student.parsedStatus == StudentStatus.ON_LEAVE -> AmberAccent
        else -> EmeraldSuccess
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatusDotBadge(status = student.parsedStatus)
                }
                Text(
                    text = "${student.rollNumber.ifBlank { "—" }} • Sem ${student.semester} • Mentor: ${student.assignedMentorName.ifBlank { "Unassigned" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Att: ${"%.1f".format(student.attendancePercent)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (student.attendancePercent < 75.0) CoralError else EmeraldSuccess
                    )
                    Text(
                        text = "CGPA: ${"%.2f".format(student.cgpa)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Leaves: ${student.usedLeaves}/${student.availableLeaves + student.usedLeaves}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onEditStats,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Update Stats")
                    }
                    if (isHod) {
                        TextButton(
                            onClick = onAssignMentor,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Filled.SupervisorAccount, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Assign Mentor")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddStudentDialog(
    defaultDepartment: Department,
    mentors: List<MentorDirectoryEntry>,
    hodProfile: UserProfile,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Department, String, Int, Double, Double, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var roll by remember { mutableStateOf("${defaultDepartment.code}2026") }
    var semester by remember { mutableStateOf("5") }
    var attendance by remember { mutableStateOf("86.5") }
    var cgpa by remember { mutableStateOf("8.4") }
    var selectedMentorId by remember { mutableStateOf(hodProfile.userId) }
    var selectedMentorName by remember { mutableStateOf(hodProfile.fullName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add ${defaultDepartment.code} Student") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Student Name") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Student Email") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = roll,
                        onValueChange = { roll = it },
                        label = { Text("Roll No") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = semester,
                        onValueChange = { semester = it.filter { c -> c.isDigit() } },
                        label = { Text("Sem") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = attendance,
                        onValueChange = { attendance = it },
                        label = { Text("Att %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cgpa,
                        onValueChange = { cgpa = it },
                        label = { Text("CGPA") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Assign Mentor:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedMentorId == hodProfile.userId,
                        onClick = {
                            selectedMentorId = hodProfile.userId
                            selectedMentorName = hodProfile.fullName
                        },
                        label = { Text("Me (HOD)") }
                    )
                    mentors.take(2).forEach { m ->
                        FilterChip(
                            selected = selectedMentorId == m.mentorUid,
                            onClick = {
                                selectedMentorId = m.mentorUid
                                selectedMentorName = m.displayName
                            },
                            label = { Text(m.displayName.substringBefore(" ")) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length >= 2 && email.trim().length >= 3) {
                        onSubmit(
                            name.trim(),
                            email.trim(),
                            defaultDepartment,
                            roll.trim(),
                            semester.toIntOrNull()?.coerceIn(1, 12) ?: 5,
                            attendance.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 85.0,
                            cgpa.toDoubleOrNull()?.coerceIn(0.0, 10.0) ?: 8.0,
                            selectedMentorId,
                            selectedMentorName
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_add_student_btn")
            ) {
                Text("Save Student")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddMentorDialog(
    defaultDepartment: Department,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Department, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var empId by remember { mutableStateOf("FAC-${defaultDepartment.code}-101") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register ${defaultDepartment.code} Mentor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Faculty Name") },
                    leadingIcon = { Icon(Icons.Filled.School, contentDescription = null) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Faculty Email") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = empId,
                    onValueChange = { empId = it },
                    label = { Text("Employee ID") },
                    leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length >= 2 && email.trim().length >= 3 && empId.trim().length >= 2) {
                        onSubmit(name.trim(), email.trim(), defaultDepartment, empId.trim())
                    }
                }
            ) {
                Text("Register")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditStudentMetricsDialog(
    student: UserProfile,
    onDismiss: () -> Unit,
    onSave: (Double, Double, StudentStatus) -> Unit
) {
    var attendance by remember { mutableStateOf("%.1f".format(student.attendancePercent)) }
    var cgpa by remember { mutableStateOf("%.2f".format(student.cgpa)) }
    var status by remember { mutableStateOf(student.parsedStatus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${student.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = attendance,
                    onValueChange = { attendance = it },
                    label = { Text("Attendance % (0 - 100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = cgpa,
                    onValueChange = { cgpa = it },
                    label = { Text("CGPA (0 - 10)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Text("Academic Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        attendance.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: student.attendancePercent,
                        cgpa.toDoubleOrNull()?.coerceIn(0.0, 10.0) ?: student.cgpa,
                        status
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AssignMentorDialog(
    student: UserProfile,
    mentors: List<MentorDirectoryEntry>,
    hodProfile: UserProfile,
    onDismiss: () -> Unit,
    onSelect: (String, String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Mentor for ${student.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(hodProfile.userId, hodProfile.fullName) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${hodProfile.fullName} (HOD / Self)", style = MaterialTheme.typography.titleSmall)
                        Text("Visible immediately in Mentor Portal", style = MaterialTheme.typography.bodySmall)
                    }
                }
                mentors.forEach { mentor ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mentor.mentorUid, mentor.displayName) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(mentor.displayName, style = MaterialTheme.typography.titleSmall)
                            Text("${mentor.employeeId} • ${mentor.email}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
