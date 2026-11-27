package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CampusAiRepository
import com.example.data.ErpRepository
import com.example.firebase.friendlyFirestoreErrorMessage
import com.example.model.AcademicRecord
import com.example.model.BOOTSTRAP_HOD_EMAIL
import com.example.model.Department
import com.example.model.DurationType
import com.example.model.LeaveRequest
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.MentorDirectoryEntry
import com.example.model.RecordType
import com.example.model.StudentStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CampusErpViewModel(
    private val repository: ErpRepository,
    private val aiRepository: CampusAiRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String
) : ViewModel() {

    val isBootstrapHodAdmin: Boolean =
        currentUserEmail.equals(BOOTSTRAP_HOD_EMAIL, ignoreCase = true)

    private val _selectedRolePreview = MutableStateFlow<UserRole?>(null)
    val selectedRolePreview: StateFlow<UserRole?> = _selectedRolePreview.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isActionBusy = MutableStateFlow(false)
    val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

    private val _aiPulseState = MutableStateFlow<UiState<String>?>(null)
    val aiPulseState: StateFlow<UiState<String>?> = _aiPulseState.asStateFlow()

    // Two-tier Flow error unwrapping helper (re-throws pure CancellationException)
    private fun <T> Flow<T>.toUiStateFlow(
        tag: String,
        fallbackError: String
    ): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(tag, fallbackError, rootError)
            emit(UiState.Error(friendlyFirestoreErrorMessage(rootError, fallbackError)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiStateFlow(TAG, "Failed to load user profile")

    // Effective active portal role: locked to real profile role; verified HOD Admin may preview all 3 portals
    val activePortalRole: StateFlow<UserRole> = combine(
        profileState,
        selectedRolePreview
    ) { profState, preview ->
        val realRole = (profState as? UiState.Success)?.data?.parsedRole
            ?: if (isBootstrapHodAdmin) UserRole.HOD else UserRole.STUDENT
        if ((realRole == UserRole.HOD || isBootstrapHodAdmin) && preview != null) {
            preview
        } else {
            realRole
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = if (isBootstrapHodAdmin) UserRole.HOD else UserRole.STUDENT
    )

    // Scoped students list: Mentor sees ONLY assigned students; HOD sees ONLY department students
    val managedStudentsState: StateFlow<UiState<List<UserProfile>>> = activePortalRole
        .flatMapLatest { role ->
            when (role) {
                UserRole.MENTOR -> repository.observeAssignedStudents(currentUserId)
                UserRole.HOD -> repository.observeDepartmentStudents(currentUserId)
                UserRole.STUDENT -> flowOf(emptyList())
            }
        }
        .toUiStateFlow(TAG, "Failed to load students")

    val departmentMentorsState: StateFlow<UiState<List<MentorDirectoryEntry>>> = activePortalRole
        .flatMapLatest { role ->
            if (role == UserRole.HOD) repository.observeDepartmentMentors(currentUserId)
            else flowOf(emptyList())
        }
        .toUiStateFlow(TAG, "Failed to load department mentors")

    val recordsState: StateFlow<UiState<List<AcademicRecord>>> = activePortalRole
        .flatMapLatest { role ->
            when (role) {
                UserRole.STUDENT -> repository.observeStudentRecords(currentUserId)
                UserRole.MENTOR -> repository.observeMentorRecords(currentUserId)
                UserRole.HOD -> repository.observeDepartmentRecords(currentUserId)
            }
        }
        .toUiStateFlow(TAG, "Failed to load academic records")

    val leavesState: StateFlow<UiState<List<LeaveRequest>>> = activePortalRole
        .flatMapLatest { role ->
            when (role) {
                UserRole.STUDENT -> repository.observeStudentLeaves(currentUserId)
                UserRole.MENTOR -> repository.observeMentorLeaves(currentUserId)
                UserRole.HOD -> repository.observeDepartmentLeaves(currentUserId)
            }
        }
        .toUiStateFlow(TAG, "Failed to load leave requests")

    fun switchPortalPreview(role: UserRole) {
        val realRole = (profileState.value as? UiState.Success)?.data?.parsedRole
        if (isBootstrapHodAdmin || realRole == UserRole.HOD) {
            _selectedRolePreview.value = role
            _aiPulseState.value = null
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun completeOnboarding(
        fullName: String,
        department: Department,
        rollNumber: String,
        semester: Int
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.createInitialProfile(
                fullName = fullName,
                email = currentUserEmail,
                department = department,
                rollNumber = rollNumber,
                semester = semester,
                isBootstrapHod = isBootstrapHodAdmin
            )
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = if (isBootstrapHodAdmin) {
                    "HOD Admin profile created for ${department.code}."
                } else {
                    "Welcome to CampusERP! Your student profile is live."
                }
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not create profile.")
            }
        }
    }

    fun updateProfile(
        fullName: String,
        department: Department,
        rollNumber: String,
        semester: Int
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.updateOwnProfile(fullName, department, rollNumber, semester)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Profile updated."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not update profile.")
            }
        }
    }

    fun addDepartmentStudent(
        fullName: String,
        email: String,
        department: Department,
        rollNumber: String,
        semester: Int,
        attendancePercent: Double,
        cgpa: Double,
        assignedMentorId: String,
        assignedMentorName: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.onboardDepartmentStudent(
                fullName = fullName,
                email = email,
                department = department,
                rollNumber = rollNumber,
                semester = semester,
                attendancePercent = attendancePercent,
                cgpa = cgpa,
                assignedMentorId = assignedMentorId,
                assignedMentorName = assignedMentorName
            )
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Student $fullName added to ${department.code}."
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not add student.")
            }
        }
    }

    fun registerDepartmentMentor(
        displayName: String,
        email: String,
        department: Department,
        employeeId: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.registerMentor(displayName, email, department, employeeId)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Mentor $displayName registered in ${department.code}."
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not register mentor.")
            }
        }
    }

    fun assignMentor(studentId: String, mentorId: String, mentorName: String) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.assignMentorToStudent(studentId, mentorId, mentorName)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Assigned mentor: $mentorName."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not assign mentor.")
            }
        }
    }

    fun updateStudentStats(
        studentId: String,
        attendancePercent: Double,
        cgpa: Double,
        status: StudentStatus,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.updateStudentMetrics(studentId, attendancePercent, cgpa, status)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Student statistics updated."
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not update statistics.")
            }
        }
    }

    fun submitAcademicRecord(
        recordType: RecordType,
        title: String,
        issuer: String,
        semesterOrYear: String,
        gradeOrScore: String,
        fileName: String,
        fileMimeType: String,
        fileSizeKb: Long,
        localFileUri: String?,
        onComplete: () -> Unit = {}
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.addAcademicRecord(
                profile = profile,
                recordType = recordType,
                title = title,
                issuer = issuer,
                semesterOrYear = semesterOrYear,
                gradeOrScore = gradeOrScore,
                fileName = fileName,
                fileMimeType = fileMimeType,
                fileSizeKb = fileSizeKb,
                localFileUri = localFileUri
            )
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "${recordType.label} saved to your academic vault."
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Failed to save document.")
            }
        }
    }

    fun reviewAcademicRecord(recordId: String, approve: Boolean) {
        val reviewer = (profileState.value as? UiState.Success)?.data?.fullName
            ?.ifBlank { currentUserDisplayName } ?: "Faculty"
        viewModelScope.launch {
            _isActionBusy.value = true
            val nextStatus = if (approve) VerificationStatus.VERIFIED else VerificationStatus.REJECTED
            val result = repository.verifyAcademicRecord(recordId, nextStatus, reviewer)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = if (approve) "Record verified." else "Record rejected."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Verification failed.")
            }
        }
    }

    fun deleteRecord(recordId: String) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.deleteAcademicRecord(recordId)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Record removed."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not delete record.")
            }
        }
    }

    fun submitLeaveApplication(
        leaveType: LeaveType,
        durationType: DurationType,
        startDate: String,
        endDate: String,
        totalDays: Int,
        reason: String,
        attachmentName: String,
        onComplete: () -> Unit = {}
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.applyForLeave(
                profile = profile,
                leaveType = leaveType,
                durationType = durationType,
                startDate = startDate,
                endDate = endDate,
                totalDays = totalDays,
                reason = reason,
                attachmentName = attachmentName
            )
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Leave application submitted for Mentor & HOD review."
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not submit leave.")
            }
        }
    }

    fun mentorReviewLeave(leaveId: String, approved: Boolean, remark: String, onComplete: () -> Unit = {}) {
        val mentorName = (profileState.value as? UiState.Success)?.data?.fullName
            ?.ifBlank { "Mentor" } ?: "Mentor"
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.submitMentorLeaveDecision(leaveId, approved, remark, mentorName)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = if (approved) {
                    "Forwarded to HOD for final approval."
                } else {
                    "Leave request rejected by Mentor."
                }
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Mentor review failed.")
            }
        }
    }

    fun hodReviewLeave(leave: LeaveRequest, approved: Boolean, remark: String, onComplete: () -> Unit = {}) {
        val hodName = (profileState.value as? UiState.Success)?.data?.fullName
            ?.ifBlank { "HOD" } ?: "HOD"
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.submitHodLeaveDecision(leave, approved, remark, hodName)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = if (approved) {
                    "Leave finally approved by HOD."
                } else {
                    "Leave rejected by HOD."
                }
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "HOD approval failed.")
            }
        }
    }

    fun withdrawLeave(leaveId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.withdrawLeaveRequest(leaveId)
            _isActionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Leave request withdrawn."
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreErrorMessage(err, "Could not withdraw leave.")
            }
        }
    }

    // Low-latency Gemini 3.1 Flash-Lite instant helpers
    fun polishLeaveReasonWithAi(
        rawReason: String,
        leaveType: LeaveType,
        days: Int,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (rawReason.trim().length < 4) {
            onError("Enter a brief reason first so AI can polish it.")
            return
        }
        viewModelScope.launch {
            try {
                val polished = aiRepository.polishLeaveReason(rawReason.trim(), leaveType.label, days)
                onResult(polished)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI polish timed out", e)
                onError("AI timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI polish failed", e)
                onError(e.localizedMessage ?: "AI polishing failed.")
            }
        }
    }

    fun generateAiDepartmentPulse() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val students = (managedStudentsState.value as? UiState.Success)?.data.orEmpty()
        val leaves = (leavesState.value as? UiState.Success)?.data.orEmpty()
        val records = (recordsState.value as? UiState.Success)?.data.orEmpty()
        val role = activePortalRole.value

        val studentOnly = students.filter { it.parsedRole == UserRole.STUDENT }
        val avgAttendance = if (studentOnly.isNotEmpty()) {
            studentOnly.map { it.attendancePercent }.average()
        } else profile.attendancePercent
        val avgCgpa = if (studentOnly.isNotEmpty()) {
            studentOnly.map { it.cgpa }.average()
        } else profile.cgpa
        val lowAttendanceCount = studentOnly.count { it.attendancePercent < 75.0 }
        val pendingLeaves = leaves.count {
            it.parsedStatus == LeaveStatus.PENDING_MENTOR || it.parsedStatus == LeaveStatus.MENTOR_APPROVED
        }
        val pendingRecords = records.count { it.parsedStatus == VerificationStatus.PENDING }

        viewModelScope.launch {
            _aiPulseState.value = UiState.Loading
            try {
                val summary = aiRepository.generateDepartmentPulse(
                    roleLabel = role.label,
                    departmentName = profile.parsedDepartment.fullName,
                    studentCount = studentOnly.size,
                    avgAttendance = avgAttendance,
                    avgCgpa = avgCgpa,
                    pendingLeaves = pendingLeaves,
                    pendingRecords = pendingRecords,
                    lowAttendanceCount = lowAttendanceCount
                )
                _aiPulseState.value = UiState.Success(summary)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI pulse timed out", e)
                _aiPulseState.value = UiState.Error("AI summary timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI pulse failed", e)
                _aiPulseState.value = UiState.Error(e.localizedMessage ?: "Could not generate AI pulse.")
            }
        }
    }

    private companion object {
        const val TAG = "CampusErpVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
