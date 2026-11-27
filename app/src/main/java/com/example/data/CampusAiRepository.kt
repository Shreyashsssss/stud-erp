package com.example.data

import com.example.model.ChatMessage
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout

enum class AiModelMode(val modelId: String, val label: String, val subtitle: String) {
    FAST(
        modelId = "gemini-3.1-flash-lite",
        label = "Fast Lite",
        subtitle = "Ultra-low latency (gemini-3.1-flash-lite)"
    ),
    DEEP(
        modelId = "gemini-3.8-flash",
        label = "Deep Pro",
        subtitle = "Detailed reasoning (gemini-3.8-flash)"
    )
}

class CampusAiRepository {

    private fun buildSystemPrompt(profile: UserProfile?, activeRole: UserRole): String {
        val name = profile?.fullName?.ifBlank { "Campus Member" } ?: "Campus Member"
        val dept = profile?.parsedDepartment?.fullName ?: "Engineering"
        return """
            You are the CampusERP Academic & Operations Assistant built into a college ERP Android app.
            Active User: $name | Role: ${activeRole.label} | Department: $dept.
            
            Your specialized responsibilities:
            1. For Students: Help draft concise, formal leave applications (casual/medical/on-duty), track attendance thresholds (75% policy), and prepare checklists for certificates & semester mark sheets.
            2. For Mentors: Help evaluate mentee attendance/CGPA risks, draft constructive leave approval or rejection remarks, and verify student credentials.
            3. For HOD Admins: Summarize department-wide statistics, highlight at-risk students, suggest mentor load balancing, and explain how to scale the college ERP (Firebase/Firestore or PostgreSQL + Redis, role-based access control, email OTP/SSO auth, and mobile + web shared backend for 1,000+ concurrent users).
            
            Keep answers crisp, structured, actionable, and easy to scan on mobile screens.
        """.trimIndent()
    }

    // Lazily instantiated models per Firebase AI Logic best practices
    private val fastPolishModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelMode.FAST.modelId,
            systemInstruction = content {
                text(
                    "You are an academic leave-letter editor. Rewrite the student's rough leave reason into a polite, concise, clear 2-3 sentence formal reason suitable for Mentor and HOD review. Output ONLY the polished reason text with no greeting or signature."
                )
            }
        )
    }

    private val fastPulseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelMode.FAST.modelId,
            systemInstruction = content {
                text(
                    "You are a college ERP analytics advisor. Produce a crisp 3-bullet executive pulse summary (max 90 words total) highlighting key status, risks, and one immediate action for the Mentor or HOD."
                )
            }
        )
    }

    fun streamChatReply(
        history: List<ChatMessage>,
        userPrompt: String,
        profile: UserProfile?,
        activeRole: UserRole,
        mode: AiModelMode
    ): Flow<String> {
        val model = Firebase.ai.generativeModel(
            modelName = mode.modelId,
            systemInstruction = content {
                text(buildSystemPrompt(profile, activeRole))
            }
        )

        val chatHistory = history.takeLast(16).map { msg ->
            content(role = if (msg.fromUser) "user" else "model") {
                text(msg.text)
            }
        }
        val chat = model.startChat(history = chatHistory)
        return chat.sendMessageStream(userPrompt).map { chunk -> chunk.text.orEmpty() }
    }

    suspend fun polishLeaveReason(
        rawReason: String,
        leaveType: String,
        days: Int
    ): String = withTimeout(30_000L) {
        val prompt = "Leave Type: $leaveType | Duration: $days day(s) | Rough Reason: $rawReason"
        val response = fastPolishModel.generateContent(prompt)
        response.text?.trim()?.take(480)
            ?: throw IllegalStateException("AI returned an empty response.")
    }

    suspend fun generateDepartmentPulse(
        roleLabel: String,
        departmentName: String,
        studentCount: Int,
        avgAttendance: Double,
        avgCgpa: Double,
        pendingLeaves: Int,
        pendingRecords: Int,
        lowAttendanceCount: Int
    ): String = withTimeout(30_000L) {
        val prompt = """
            Role: $roleLabel | Department: $departmentName
            Students: $studentCount | Avg Attendance: ${"%.1f".format(avgAttendance)}% | Avg CGPA: ${"%.2f".format(avgCgpa)}
            Pending Leave Requests: $pendingLeaves | Pending Document Verifications: $pendingRecords | Students Below 75% Attendance: $lowAttendanceCount
        """.trimIndent()
        val response = fastPulseModel.generateContent(prompt)
        response.text?.trim()
            ?: throw IllegalStateException("AI returned an empty summary.")
    }
}
