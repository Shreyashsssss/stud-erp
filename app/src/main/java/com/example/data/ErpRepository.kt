package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AcademicRecord
import com.example.model.ApprovalDecision
import com.example.model.ChatMessage
import com.example.model.Department
import com.example.model.DurationType
import com.example.model.LeaveRequest
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.MentorDirectoryEntry
import com.example.model.RecordType
import com.example.model.StudentStatus
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ErpRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreStreamError(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- Real-time Observation Flows ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logFirestoreStreamError(userId, OperationType.GET, path)
        )
    }

    fun observeAssignedStudents(mentorUid: String): Flow<List<UserProfile>> = flow {
        require(mentorUid.isNotBlank()) { "Mentor UID must not be blank" }
        emitAll(
            db.collection("users")
                .whereEqualTo("assignedMentorId", mentorUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreStreamError(mentorUid, OperationType.LIST, "users")
        )
    }

    fun observeDepartmentStudents(hodUid: String): Flow<List<UserProfile>> = flow {
        require(hodUid.isNotBlank()) { "HOD UID must not be blank" }
        emitAll(
            db.collection("users")
                .whereEqualTo("hodUid", hodUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreStreamError(hodUid, OperationType.LIST, "users")
        )
    }

    fun observeDepartmentMentors(hodUid: String): Flow<List<MentorDirectoryEntry>> = flow {
        require(hodUid.isNotBlank()) { "HOD UID must not be blank" }
        emitAll(
            db.collection("mentors")
                .whereEqualTo("hodUid", hodUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MentorDirectoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreStreamError(hodUid, OperationType.LIST, "mentors")
        )
    }

    fun observeStudentRecords(studentId: String): Flow<List<AcademicRecord>> = flow {
        require(studentId.isNotBlank()) { "Student ID must not be blank" }
        emitAll(
            db.collection("academic_records")
                .whereEqualTo("studentId", studentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AcademicRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(studentId, OperationType.LIST, "academic_records")
        )
    }

    fun observeMentorRecords(mentorId: String): Flow<List<AcademicRecord>> = flow {
        require(mentorId.isNotBlank()) { "Mentor ID must not be blank" }
        emitAll(
            db.collection("academic_records")
                .whereEqualTo("mentorId", mentorId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AcademicRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(mentorId, OperationType.LIST, "academic_records")
        )
    }

    fun observeDepartmentRecords(hodUid: String): Flow<List<AcademicRecord>> = flow {
        require(hodUid.isNotBlank()) { "HOD UID must not be blank" }
        emitAll(
            db.collection("academic_records")
                .whereEqualTo("hodUid", hodUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AcademicRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(hodUid, OperationType.LIST, "academic_records")
        )
    }

    fun observeStudentLeaves(studentId: String): Flow<List<LeaveRequest>> = flow {
        require(studentId.isNotBlank()) { "Student ID must not be blank" }
        emitAll(
            db.collection("leave_requests")
                .whereEqualTo("studentId", studentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(studentId, OperationType.LIST, "leave_requests")
        )
    }

    fun observeMentorLeaves(mentorId: String): Flow<List<LeaveRequest>> = flow {
        require(mentorId.isNotBlank()) { "Mentor ID must not be blank" }
        emitAll(
            db.collection("leave_requests")
                .whereEqualTo("mentorId", mentorId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(mentorId, OperationType.LIST, "leave_requests")
        )
    }

    fun observeDepartmentLeaves(hodUid: String): Flow<List<LeaveRequest>> = flow {
        require(hodUid.isNotBlank()) { "HOD UID must not be blank" }
        emitAll(
            db.collection("leave_requests")
                .whereEqualTo("hodUid", hodUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(hodUid, OperationType.LIST, "leave_requests")
        )
    }

    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/chat_messages"
        emitAll(
            db.collection("users").document(userId).collection("chat_messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(userId, OperationType.LIST, path)
        )
    }

    // --- Crash-Safe Result<T> Write Operations ---

    suspend fun createInitialProfile(
        fullName: String,
        email: String,
        department: Department,
        rollNumber: String,
        semester: Int,
        isBootstrapHod: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid"
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanEmail = email.trim().take(120)
            val cleanRoll = rollNumber.trim().take(30)
            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            require(cleanEmail.length >= 3) { "Valid email is required." }

            val role = if (isBootstrapHod) UserRole.HOD.name else UserRole.STUDENT.name
            val clampedSem = if (isBootstrapHod) 0 else semester.coerceIn(1, 12)
            val payload = mapOf(
                "userId" to uid,
                "fullName" to cleanName,
                "email" to cleanEmail,
                "role" to role,
                "department" to department.name,
                "rollNumber" to cleanRoll,
                "semester" to clampedSem,
                "attendancePercent" to 92.5,
                "cgpa" to 8.6,
                "availableLeaves" to 20,
                "usedLeaves" to 0,
                "assignedMentorId" to if (isBootstrapHod) uid else "",
                "assignedMentorName" to if (isBootstrapHod) cleanName else "",
                "hodUid" to if (isBootstrapHod) uid else "",
                "status" to StudentStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(
        fullName: String,
        department: Department,
        rollNumber: String,
        semester: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid"
        return try {
            val cleanName = fullName.trim().take(80)
            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to cleanName,
                    "department" to department.name,
                    "rollNumber" to rollNumber.trim().take(30),
                    "semester" to semester.coerceIn(0, 12),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun registerMentor(
        displayName: String,
        email: String,
        department: Department,
        employeeId: String
    ): Result<String> {
        val hodUid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val mentorId = "mentor_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val mentorPath = "mentors/$mentorId"
        return try {
            val cleanName = displayName.trim().take(80)
            val cleanEmail = email.trim().take(120)
            val cleanEmp = employeeId.trim().take(30)
            require(cleanName.length >= 2) { "Mentor name must be at least 2 characters." }
            require(cleanEmail.length >= 3) { "Valid mentor email required." }
            require(cleanEmp.length >= 2) { "Employee ID must be at least 2 characters." }

            val entryPayload = mapOf(
                "mentorUid" to mentorId,
                "displayName" to cleanName,
                "email" to cleanEmail,
                "department" to department.name,
                "employeeId" to cleanEmp,
                "hodUid" to hodUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("mentors").document(mentorId).set(entryPayload).await()
            Result.success(mentorId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, mentorPath)
            Result.failure(e)
        }
    }

    suspend fun onboardDepartmentStudent(
        fullName: String,
        email: String,
        department: Department,
        rollNumber: String,
        semester: Int,
        attendancePercent: Double,
        cgpa: Double,
        assignedMentorId: String,
        assignedMentorName: String
    ): Result<String> {
        val hodUid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val studentDocId = "stu_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "users/$studentDocId"
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanEmail = email.trim().take(120)
            require(cleanName.length >= 2) { "Student name must be at least 2 characters." }
            require(cleanEmail.length >= 3) { "Student email is required." }

            val payload = mapOf(
                "userId" to studentDocId,
                "fullName" to cleanName,
                "email" to cleanEmail,
                "role" to UserRole.STUDENT.name,
                "department" to department.name,
                "rollNumber" to rollNumber.trim().take(30),
                "semester" to semester.coerceIn(1, 12),
                "attendancePercent" to attendancePercent.coerceIn(0.0, 100.0),
                "cgpa" to cgpa.coerceIn(0.0, 10.0),
                "availableLeaves" to 20,
                "usedLeaves" to 0,
                "assignedMentorId" to assignedMentorId.trim().take(128),
                "assignedMentorName" to assignedMentorName.trim().take(80),
                "hodUid" to hodUid,
                "status" to StudentStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(studentDocId).set(payload).await()
            Result.success(studentDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignMentorToStudent(
        studentId: String,
        mentorId: String,
        mentorName: String
    ): Result<Unit> {
        val path = "users/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank()) { "Student ID is required." }
            db.collection("users").document(studentId).update(
                mapOf(
                    "assignedMentorId" to mentorId.trim().take(128),
                    "assignedMentorName" to mentorName.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentMetrics(
        studentId: String,
        attendancePercent: Double,
        cgpa: Double,
        status: StudentStatus
    ): Result<Unit> {
        val path = "users/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank()) { "Student ID is required." }
            db.collection("users").document(studentId).update(
                mapOf(
                    "attendancePercent" to attendancePercent.coerceIn(0.0, 100.0),
                    "cgpa" to cgpa.coerceIn(0.0, 10.0),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Academic Records (Certificates & Mark Sheets) ---

    suspend fun addAcademicRecord(
        profile: UserProfile,
        recordType: RecordType,
        title: String,
        issuer: String,
        semesterOrYear: String,
        gradeOrScore: String,
        fileName: String,
        fileMimeType: String,
        fileSizeKb: Long,
        localFileUri: String?
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("academic_records").document()
        return try {
            val cleanTitle = title.trim().take(120)
            val cleanIssuer = issuer.trim().take(100)
            val cleanSem = semesterOrYear.trim().take(30)
            val cleanFile = fileName.trim().take(140)
            require(cleanTitle.length >= 2) { "Document title must be at least 2 characters." }
            require(cleanIssuer.length >= 2) { "Issuer must be at least 2 characters." }
            require(cleanSem.isNotEmpty()) { "Semester or year is required." }
            require(cleanFile.isNotEmpty()) { "Please attach a document or photo." }

            val rawPayload: Map<String, Any?> = mapOf(
                "studentId" to uid,
                "studentName" to profile.fullName.ifBlank { "Student" }.take(80),
                "department" to profile.parsedDepartment.name,
                "mentorId" to profile.assignedMentorId.take(128),
                "hodUid" to profile.hodUid.take(128),
                "recordType" to recordType.name,
                "title" to cleanTitle,
                "issuer" to cleanIssuer,
                "semesterOrYear" to cleanSem,
                "gradeOrScore" to gradeOrScore.trim().take(40),
                "fileName" to cleanFile,
                "fileMimeType" to fileMimeType.trim().take(80),
                "fileSizeKb" to fileSizeKb.coerceIn(0L, 102400L),
                "localFileUri" to localFileUri?.trim()?.take(500)?.ifBlank { null },
                "verificationStatus" to VerificationStatus.PENDING.name,
                "verifiedByName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Filter nulls to stay strictly aligned with firestore.rules optional field checks
            val sanitized = rawPayload.filterValues { it != null }
            docRef.set(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun verifyAcademicRecord(
        recordId: String,
        newStatus: VerificationStatus,
        verifierName: String
    ): Result<Unit> {
        val path = "academic_records/$recordId"
        return try {
            requireUserId()
            require(recordId.isNotBlank()) { "Record ID is required." }
            require(newStatus == VerificationStatus.VERIFIED || newStatus == VerificationStatus.REJECTED) {
                "Invalid verification status."
            }
            db.collection("academic_records").document(recordId).update(
                mapOf(
                    "verificationStatus" to newStatus.name,
                    "verifiedByName" to verifierName.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAcademicRecord(recordId: String): Result<Unit> {
        val path = "academic_records/$recordId"
        return try {
            requireUserId()
            require(recordId.isNotBlank()) { "Record ID is required." }
            db.collection("academic_records").document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Two-Stage Leave Workflow (Student -> Mentor -> HOD) ---

    suspend fun applyForLeave(
        profile: UserProfile,
        leaveType: LeaveType,
        durationType: DurationType,
        startDate: String,
        endDate: String,
        totalDays: Int,
        reason: String,
        attachmentName: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("leave_requests").document()
        return try {
            val cleanReason = reason.trim().take(500)
            val cleanStart = startDate.trim().take(30)
            val cleanEnd = endDate.trim().take(30)
            require(cleanReason.length >= 5) { "Please provide a reason (at least 5 characters)." }
            require(cleanStart.length >= 4 && cleanEnd.length >= 4) { "Valid start and end dates are required." }
            val clampedDays = totalDays.coerceIn(1, 30)

            val payload = mapOf(
                "studentId" to uid,
                "studentName" to profile.fullName.ifBlank { "Student" }.take(80),
                "studentEmail" to profile.email.ifBlank { auth.currentUser?.email ?: "student@campus.edu" }.take(120),
                "rollNumber" to profile.rollNumber.take(30),
                "department" to profile.parsedDepartment.name,
                "mentorId" to profile.assignedMentorId.take(128),
                "mentorName" to profile.assignedMentorName.take(80),
                "hodUid" to profile.hodUid.take(128),
                "leaveType" to leaveType.name,
                "durationType" to durationType.name,
                "startDate" to cleanStart,
                "endDate" to cleanEnd,
                "totalDays" to clampedDays,
                "reason" to cleanReason,
                "attachmentName" to attachmentName.trim().take(140),
                "status" to LeaveStatus.PENDING_MENTOR.name,
                "mentorDecision" to ApprovalDecision.PENDING.name,
                "mentorRemark" to "",
                "mentorActionBy" to "",
                "hodDecision" to ApprovalDecision.PENDING.name,
                "hodRemark" to "",
                "hodActionBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitMentorLeaveDecision(
        leaveId: String,
        approved: Boolean,
        remark: String,
        mentorName: String
    ): Result<Unit> {
        val path = "leave_requests/$leaveId"
        return try {
            requireUserId()
            require(leaveId.isNotBlank()) { "Leave ID is required." }
            val nextStatus = if (approved) LeaveStatus.MENTOR_APPROVED.name else LeaveStatus.REJECTED.name
            val decision = if (approved) ApprovalDecision.APPROVED.name else ApprovalDecision.REJECTED.name
            db.collection("leave_requests").document(leaveId).update(
                mapOf(
                    "status" to nextStatus,
                    "mentorDecision" to decision,
                    "mentorRemark" to remark.trim().take(300),
                    "mentorActionBy" to mentorName.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitHodLeaveDecision(
        leave: LeaveRequest,
        approved: Boolean,
        remark: String,
        hodName: String
    ): Result<Unit> {
        val path = "leave_requests/${leave.id}"
        return try {
            requireUserId()
            require(leave.id.isNotBlank()) { "Leave ID is required." }
            val nextStatus = if (approved) LeaveStatus.APPROVED.name else LeaveStatus.REJECTED.name
            val decision = if (approved) ApprovalDecision.APPROVED.name else ApprovalDecision.REJECTED.name

            db.collection("leave_requests").document(leave.id).update(
                mapOf(
                    "status" to nextStatus,
                    "hodDecision" to decision,
                    "hodRemark" to remark.trim().take(300),
                    "hodActionBy" to hodName.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // When HOD approves a leave, sync the student's leave balance cleanly
            if (approved && leave.studentId.isNotBlank()) {
                val studentRef = db.collection("users").document(leave.studentId)
                val studentSnap = studentRef.get().await()
                if (studentSnap.exists()) {
                    val currentAvail = studentSnap.getLong("availableLeaves") ?: 20L
                    val currentUsed = studentSnap.getLong("usedLeaves") ?: 0L
                    val days = leave.totalDays.coerceIn(1L, 30L)
                    studentRef.update(
                        mapOf(
                            "availableLeaves" to (currentAvail - days).coerceAtLeast(0L),
                            "usedLeaves" to (currentUsed + days).coerceAtMost(60L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun withdrawLeaveRequest(leaveId: String): Result<Unit> {
        val path = "leave_requests/$leaveId"
        return try {
            requireUserId()
            require(leaveId.isNotBlank()) { "Leave ID is required." }
            db.collection("leave_requests").document(leaveId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Persisted AI Chat History (/users/{uid}/chat_messages) ---

    suspend fun saveChatMessage(
        sender: String,
        text: String,
        modelName: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("chat_messages").document()
        return try {
            val cleanText = text.trim().take(8000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val cleanSender = if (sender.equals("MODEL", ignoreCase = true)) "MODEL" else "USER"
            docRef.set(
                mapOf(
                    "sender" to cleanSender,
                    "text" to cleanText,
                    "modelName" to modelName.take(64),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/chat_messages"
        return try {
            val snap = db.collection("users").document(uid).collection("chat_messages").get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
