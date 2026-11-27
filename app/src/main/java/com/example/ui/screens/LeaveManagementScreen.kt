package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.ApprovalDecision
import com.example.model.DurationType
import com.example.model.LeaveRequest
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.CampusHeaderGradient
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LeaveStatusBadge
import com.example.ui.components.MetricStatTile
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.leaveBannerColor
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LeaveFilter(val label: String) {
    ALL("All"),
    REVIEW("Review"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveManagementScreen(
    profile: UserProfile,
    activeRole: UserRole,
    leavesState: UiState<List<LeaveRequest>>,
    isBusy: Boolean,
    onApplyLeave: (LeaveType, DurationType, String, String, Int, String, String, () -> Unit) -> Unit,
    onMentorDecision: (String, Boolean, String, () -> Unit) -> Unit,
    onHodDecision: (LeaveRequest, Boolean, String, () -> Unit) -> Unit,
    onWithdrawLeave: (String, () -> Unit) -> Unit,
    onPolishReason: (String, LeaveType, Int, (String) -> Unit, (String) -> Unit) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(LeaveFilter.ALL) }
    var selectedLeave by remember { mutableStateOf<LeaveRequest?>(null) }
    var showApplySheet by remember { mutableStateOf(false) }

    val allLeaves = (leavesState as? UiState.Success)?.data.orEmpty()
    val filteredLeaves = remember(allLeaves, selectedFilter) {
        when (selectedFilter) {
            LeaveFilter.ALL -> allLeaves
            LeaveFilter.REVIEW -> allLeaves.filter {
                it.parsedStatus == LeaveStatus.PENDING_MENTOR || it.parsedStatus == LeaveStatus.MENTOR_APPROVED
            }
            LeaveFilter.APPROVED -> allLeaves.filter { it.parsedStatus == LeaveStatus.APPROVED }
            LeaveFilter.REJECTED -> allLeaves.filter { it.parsedStatus == LeaveStatus.REJECTED }
        }
    }

    val pendingCount = allLeaves.count {
        it.parsedStatus == LeaveStatus.PENDING_MENTOR || it.parsedStatus == LeaveStatus.MENTOR_APPROVED
    }
    val approvedCount = allLeaves.count { it.parsedStatus == LeaveStatus.APPROVED }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Deep Navy Header (Screenshot 1 inspired)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CampusHeaderGradient())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when (activeRole) {
                                UserRole.STUDENT -> "My Leave"
                                UserRole.MENTOR -> "Mentor Leave Queue"
                                UserRole.HOD -> "HOD Leave Approval"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = when (activeRole) {
                                UserRole.STUDENT -> "Mentor review -> HOD final approval"
                                UserRole.MENTOR -> "Review assigned students' applications"
                                UserRole.HOD -> "${profile.parsedDepartment.code} Department final sign-off"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = if (activeRole == UserRole.STUDENT) 88.dp else 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Dual Stat Cards (Screenshot 1: Available / Leave Used)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (activeRole == UserRole.STUDENT) {
                            MetricStatTile(
                                label = "Available",
                                value = "${profile.availableLeaves}",
                                dotColor = EmeraldSuccess,
                                icon = Icons.Filled.EventAvailable,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatTile(
                                label = "Leave Used",
                                value = "${profile.usedLeaves}",
                                dotColor = SkyInfo,
                                icon = Icons.Filled.EventBusy,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            MetricStatTile(
                                label = "In Review",
                                value = "$pendingCount",
                                dotColor = AmberAccent,
                                icon = Icons.Filled.HourglassTop,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatTile(
                                label = "Approved",
                                value = "$approvedCount",
                                dotColor = EmeraldSuccess,
                                icon = Icons.Filled.CheckCircle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Segmented Status Filter Pills (All / Review / Approved / Rejected)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LeaveFilter.entries.forEach { filter ->
                            val selected = filter == selectedFilter
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .testTag("leave_filter_${filter.name.lowercase()}")
                                    .clickable { selectedFilter = filter },
                                color = if (selected) NavyPrimary else MaterialTheme.colorScheme.surface,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                shape = RoundedCornerShape(50)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                when (leavesState) {
                    is UiState.Loading -> item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> item {
                        EmptyStateCard(
                            icon = Icons.Filled.EventBusy,
                            title = "Could not load leaves",
                            message = leavesState.message
                        )
                    }
                    is UiState.Success -> {
                        if (filteredLeaves.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.EventAvailable,
                                    title = "No leave applications here",
                                    message = if (activeRole == UserRole.STUDENT) {
                                        "Tap \"Apply Leave\" below to submit a leave request for Mentor & HOD review."
                                    } else {
                                        "No leave requests match this filter right now."
                                    }
                                )
                            }
                        } else {
                            items(filteredLeaves, key = { it.id }) { leave ->
                                LeaveApplicationCard(
                                    leave = leave,
                                    showStudentHeader = activeRole != UserRole.STUDENT,
                                    onClick = { selectedLeave = leave }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-width Navy "Apply Leave" Button (Screenshot 1 bottom CTA)
        if (activeRole == UserRole.STUDENT) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = { showApplySheet = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("apply_leave_cta_button")
                ) {
                    Text(
                        text = "Apply Leave",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        }
    }

    // Screenshot 1 Right-Panel Inspired Leave Status Detail Dialog
    selectedLeave?.let { current ->
        val freshLeave = allLeaves.firstOrNull { it.id == current.id } ?: current
        LeaveDetailModal(
            leave = freshLeave,
            activeRole = activeRole,
            isBusy = isBusy,
            onDismiss = { selectedLeave = null },
            onMentorDecision = { approved, remark ->
                onMentorDecision(freshLeave.id, approved, remark) {
                    selectedLeave = null
                }
            },
            onHodDecision = { approved, remark ->
                onHodDecision(freshLeave, approved, remark) {
                    selectedLeave = null
                }
            },
            onWithdraw = {
                onWithdrawLeave(freshLeave.id) {
                    selectedLeave = null
                }
            }
        )
    }

    if (showApplySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showApplySheet = false },
            sheetState = sheetState
        ) {
            ApplyLeaveSheetContent(
                isBusy = isBusy,
                onPolishReason = onPolishReason,
                onSubmit = { type, duration, start, end, days, reason, attachment ->
                    onApplyLeave(type, duration, start, end, days, reason, attachment) {
                        showApplySheet = false
                    }
                },
                onCancel = { showApplySheet = false }
            )
        }
    }
}

@Composable
private fun LeaveApplicationCard(
    leave: LeaveRequest,
    showStudentHeader: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leave_card_${leave.id}")
            .clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (showStudentHeader) {
                        Text(
                            text = "${leave.studentName} • ${leave.rollNumber.ifBlank { leave.department }}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = leave.parsedDurationType.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (leave.startDate == leave.endDate) leave.startDate else "${leave.startDate} to ${leave.endDate}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${leave.parsedLeaveType.label} • ${leave.totalDays} day(s)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AmberAccent
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LeaveStatusBadge(status = leave.parsedStatus)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "View leave details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val footerText = when (leave.parsedStatus) {
                    LeaveStatus.PENDING_MENTOR -> "Stage 1/2: Awaiting Mentor review"
                    LeaveStatus.MENTOR_APPROVED -> "Stage 2/2: Mentor OK (${leave.mentorActionBy.ifBlank { "Mentor" }}) -> HOD"
                    LeaveStatus.APPROVED -> "Approved by HOD ${leave.hodActionBy.ifBlank { "" }}"
                    LeaveStatus.REJECTED -> "Rejected by ${leave.hodActionBy.ifBlank { leave.mentorActionBy.ifBlank { "Faculty" } }}"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (leave.parsedStatus == LeaveStatus.APPROVED) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.Schedule
                        },
                        contentDescription = null,
                        tint = leaveBannerColor(leave.parsedStatus),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = footerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaveDetailModal(
    leave: LeaveRequest,
    activeRole: UserRole,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onMentorDecision: (Boolean, String) -> Unit,
    onHodDecision: (Boolean, String) -> Unit,
    onWithdraw: () -> Unit
) {
    var remark by remember { mutableStateOf("") }
    val bannerColor = leaveBannerColor(leave.parsedStatus)
    val canMentorAct = activeRole == UserRole.MENTOR && leave.parsedStatus == LeaveStatus.PENDING_MENTOR
    val canHodAct = activeRole == UserRole.HOD &&
        (leave.parsedStatus == LeaveStatus.PENDING_MENTOR || leave.parsedStatus == LeaveStatus.MENTOR_APPROVED)
    val canStudentWithdraw = activeRole == UserRole.STUDENT && leave.parsedStatus == LeaveStatus.PENDING_MENTOR

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Leave Status",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                // Prominent Status Pill Banner (matching Screenshot 1 right panel!)
                Surface(
                    color = bannerColor,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = leave.parsedStatus.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                // Leave Period & Type
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Leave Period:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(leave.parsedDurationType.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "${leave.startDate} to ${leave.endDate} (${leave.totalDays} day(s))",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Leave Type: ${leave.parsedLeaveType.label}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AmberAccent
                    )
                }

                HorizontalDivider()

                // Reason
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Reason:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = leave.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (leave.attachmentName.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = leave.attachmentName,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Two-Stage Approval Timeline
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Approval Chain", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        ApprovalStepRow(
                            stage = "1. Mentor",
                            decision = leave.parsedMentorDecision,
                            actor = leave.mentorActionBy,
                            remark = leave.mentorRemark
                        )
                        ApprovalStepRow(
                            stage = "2. HOD Final",
                            decision = leave.parsedHodDecision,
                            actor = leave.hodActionBy,
                            remark = leave.hodRemark
                        )
                    }
                }

                // Student Info Card (matching Screenshot 1 bottom card!)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonogramAvatar(name = leave.studentName, size = 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(leave.studentName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${leave.studentEmail} • ${leave.department}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (canMentorAct || canHodAct) {
                    OutlinedTextField(
                        value = remark,
                        onValueChange = { remark = it },
                        label = { Text("Faculty Remark (optional)") },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("leave_review_remark_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (canMentorAct) onMentorDecision(false, remark)
                                else onHodDecision(false, remark)
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("leave_reject_button")
                        ) {
                            Text("Reject")
                        }
                        Button(
                            onClick = {
                                if (canMentorAct) onMentorDecision(true, remark)
                                else onHodDecision(true, remark)
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("leave_approve_button")
                        ) {
                            Text(if (canMentorAct) "Recommend" else "Approve")
                        }
                    }
                }

                if (canStudentWithdraw) {
                    TextButton(
                        onClick = onWithdraw,
                        enabled = !isBusy,
                        colors = ButtonDefaults.textButtonColors(contentColor = CoralError),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Withdraw Application")
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("leave_modal_done_button")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun ApprovalStepRow(
    stage: String,
    decision: ApprovalDecision,
    actor: String,
    remark: String
) {
    val color = when (decision) {
        ApprovalDecision.APPROVED -> EmeraldSuccess
        ApprovalDecision.REJECTED -> CoralError
        ApprovalDecision.PENDING -> AmberAccent
    }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stage, style = MaterialTheme.typography.labelMedium)
            Text(
                text = if (actor.isNotBlank()) "${decision.label} ($actor)" else decision.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
        if (remark.isNotBlank()) {
            Text(
                text = "\"$remark\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ApplyLeaveSheetContent(
    isBusy: Boolean,
    onPolishReason: (String, LeaveType, Int, (String) -> Unit, (String) -> Unit) -> Unit,
    onSubmit: (LeaveType, DurationType, String, String, Int, String, String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var leaveType by remember { mutableStateOf(LeaveType.CASUAL) }
    var durationType by remember { mutableStateOf(DurationType.FULL_DAY) }
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today) }
    var totalDays by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var isPolishing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Zero-permission SAF document picker (Play Policy compliant!)
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            var resolved = "attachment.pdf"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) resolved = cursor.getString(idx) ?: resolved
                    }
                }
            attachmentName = resolved
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "New Leave Application",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Sent to your assigned Mentor first, then forwarded to your Department HOD.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("Leave Type", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LeaveType.entries.forEach { t ->
                FilterChip(
                    selected = leaveType == t,
                    onClick = { leaveType = t },
                    label = { Text(t.label) }
                )
            }
        }

        Text("Duration", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DurationType.entries.forEach { d ->
                FilterChip(
                    selected = durationType == d,
                    onClick = {
                        durationType = d
                        if (d != DurationType.MULTI_DAY) totalDays = "1"
                    },
                    label = { Text(d.label.removeSuffix(" Application")) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = startDate,
                onValueChange = { startDate = it },
                label = { Text("Start Date") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = endDate,
                onValueChange = { endDate = it },
                label = { Text("End Date") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = totalDays,
                onValueChange = { totalDays = it.filter { c -> c.isDigit() } },
                label = { Text("Days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.width(78.dp)
            )
        }

        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it; errorMsg = null },
            label = { Text("Reason for Leave") },
            placeholder = { Text("e.g., High fever and doctor advised 2 days rest…") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("leave_reason_input")
        )

        // Low-Latency Gemini 3.1 Flash-Lite Reason Polisher + Supporting File Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    errorMsg = null
                    isPolishing = true
                    onPolishReason(
                        reason,
                        leaveType,
                        totalDays.toIntOrNull()?.coerceIn(1, 30) ?: 1,
                        { polished ->
                            isPolishing = false
                            reason = polished
                        },
                        { err ->
                            isPolishing = false
                            errorMsg = err
                        }
                    )
                },
                enabled = !isPolishing,
                modifier = Modifier.testTag("ai_polish_reason_btn")
            ) {
                if (isPolishing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Polish with AI")
            }

            OutlinedButton(
                onClick = { filePicker.launch(arrayOf("application/pdf", "image/*")) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (attachmentName.isBlank()) "Attach Proof" else attachmentName.take(14))
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    if (reason.trim().length < 5) {
                        errorMsg = "Please provide at least 5 characters explaining your leave."
                    } else {
                        onSubmit(
                            leaveType,
                            durationType,
                            startDate.trim(),
                            endDate.trim(),
                            totalDays.toIntOrNull()?.coerceIn(1, 30) ?: 1,
                            reason.trim(),
                            attachmentName.trim()
                        )
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp)
                    .testTag("submit_leave_application_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Submit Leave")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
