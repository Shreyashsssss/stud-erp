package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAP_HOD_EMAIL = "shreyashnannaware236@gmail.com"

enum class UserRole(val label: String) {
    STUDENT("Student"),
    MENTOR("Mentor"),
    HOD("HOD Admin");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

enum class Department(val code: String, val fullName: String) {
    CSE("CSE", "Computer Science & Eng."),
    ECE("ECE", "Electronics & Comm."),
    MECH("MECH", "Mechanical Engineering"),
    CIVIL("CIVIL", "Civil Engineering"),
    IT("IT", "Information Technology");

    companion object {
        fun fromRaw(raw: String?): Department =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CSE
    }
}

enum class StudentStatus(val label: String) {
    ACTIVE("Active"),
    ON_LEAVE("On Leave"),
    PROBATION("Attention");

    companion object {
        fun fromRaw(raw: String?): StudentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class RecordType(val label: String) {
    MARKSHEET("Mark Sheet"),
    CERTIFICATE("Certificate"),
    TRANSCRIPT("Transcript"),
    ID_CARD("ID Card");

    companion object {
        fun fromRaw(raw: String?): RecordType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CERTIFICATE
    }
}

enum class VerificationStatus(val label: String) {
    PENDING("Pending Review"),
    VERIFIED("Verified"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class LeaveType(val label: String) {
    CASUAL("Casual"),
    MEDICAL("Medical"),
    DUTY("On Duty"),
    EMERGENCY("Emergency");

    companion object {
        fun fromRaw(raw: String?): LeaveType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASUAL
    }
}

enum class DurationType(val label: String) {
    FULL_DAY("Full Day Application"),
    HALF_DAY("Half Day Application"),
    MULTI_DAY("Multi-Day Application");

    companion object {
        fun fromRaw(raw: String?): DurationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FULL_DAY
    }
}

enum class LeaveStatus(val label: String) {
    PENDING_MENTOR("Mentor Review"),
    MENTOR_APPROVED("HOD Review"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): LeaveStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_MENTOR
    }
}

enum class ApprovalDecision(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): ApprovalDecision =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val role: String = UserRole.STUDENT.name,
    val department: String = Department.CSE.name,
    val rollNumber: String = "",
    val semester: Long = 1L,
    val attendancePercent: Double = 92.0,
    val cgpa: Double = 8.4,
    val availableLeaves: Long = 20L,
    val usedLeaves: Long = 0L,
    val assignedMentorId: String = "",
    val assignedMentorName: String = "",
    val hodUid: String = "",
    val status: String = StudentStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
    val parsedDepartment: Department get() = Department.fromRaw(department)
    val parsedStatus: StudentStatus get() = StudentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AcademicRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val department: String = Department.CSE.name,
    val mentorId: String = "",
    val hodUid: String = "",
    val recordType: String = RecordType.CERTIFICATE.name,
    val title: String = "",
    val issuer: String = "",
    val semesterOrYear: String = "",
    val gradeOrScore: String = "",
    val fileName: String = "",
    val fileMimeType: String = "",
    val fileSizeKb: Long = 0L,
    val localFileUri: String? = null,
    val verificationStatus: String = VerificationStatus.PENDING.name,
    val verifiedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: RecordType get() = RecordType.fromRaw(recordType)
    val parsedStatus: VerificationStatus get() = VerificationStatus.fromRaw(verificationStatus)
    val parsedDepartment: Department get() = Department.fromRaw(department)
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val rollNumber: String = "",
    val department: String = Department.CSE.name,
    val mentorId: String = "",
    val mentorName: String = "",
    val hodUid: String = "",
    val leaveType: String = LeaveType.CASUAL.name,
    val durationType: String = DurationType.FULL_DAY.name,
    val startDate: String = "",
    val endDate: String = "",
    val totalDays: Long = 1L,
    val reason: String = "",
    val attachmentName: String = "",
    val status: String = LeaveStatus.PENDING_MENTOR.name,
    val mentorDecision: String = ApprovalDecision.PENDING.name,
    val mentorRemark: String = "",
    val mentorActionBy: String = "",
    val hodDecision: String = ApprovalDecision.PENDING.name,
    val hodRemark: String = "",
    val hodActionBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedLeaveType: LeaveType get() = LeaveType.fromRaw(leaveType)
    val parsedDurationType: DurationType get() = DurationType.fromRaw(durationType)
    val parsedStatus: LeaveStatus get() = LeaveStatus.fromRaw(status)
    val parsedMentorDecision: ApprovalDecision get() = ApprovalDecision.fromRaw(mentorDecision)
    val parsedHodDecision: ApprovalDecision get() = ApprovalDecision.fromRaw(hodDecision)
    val parsedDepartment: Department get() = Department.fromRaw(department)
}

@Keep
@IgnoreExtraProperties
data class MentorDirectoryEntry(
    @DocumentId val id: String = "",
    val mentorUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val department: String = Department.CSE.name,
    val employeeId: String = "",
    val hodUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val sender: String = "USER",
    val text: String = "",
    val modelName: String = "gemini-3.1-flash-lite",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val fromUser: Boolean get() = sender.equals("USER", ignoreCase = true)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
