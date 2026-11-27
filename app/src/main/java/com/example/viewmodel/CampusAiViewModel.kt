package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiModelMode
import com.example.data.CampusAiRepository
import com.example.data.ErpRepository
import com.example.firebase.friendlyFirestoreErrorMessage
import com.example.model.ChatMessage
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Thinking : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

class CampusAiViewModel(
    private val erpRepository: ErpRepository,
    private val aiRepository: CampusAiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedMode = MutableStateFlow(AiModelMode.FAST)
    val selectedMode: StateFlow<AiModelMode> = _selectedMode.asStateFlow()

    private val _streamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val streamState: StateFlow<AiStreamState> = _streamState.asStateFlow()

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = erpRepository
        .observeChatMessages(currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing chat messages", rootError)
            emit(UiState.Error(friendlyFirestoreErrorMessage(rootError, "Failed to load chat history")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun setModelMode(mode: AiModelMode) {
        _selectedMode.value = mode
    }

    fun dismissError() {
        if (_streamState.value is AiStreamState.Error) {
            _streamState.value = AiStreamState.Idle
        }
    }

    fun sendMessage(
        prompt: String,
        profile: UserProfile?,
        activeRole: UserRole
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return
        if (_streamState.value is AiStreamState.Thinking || _streamState.value is AiStreamState.Streaming) {
            return
        }

        val currentHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val mode = _selectedMode.value

        viewModelScope.launch {
            _streamState.value = AiStreamState.Thinking
            // Persist user turn to Firestore immediately
            val saveUserResult = erpRepository.saveChatMessage(
                sender = "USER",
                text = cleanPrompt,
                modelName = mode.modelId
            )
            if (saveUserResult.isFailure) {
                Log.w(TAG, "User message persistence failed", saveUserResult.exceptionOrNull())
            }

            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    aiRepository.streamChatReply(
                        history = currentHistory,
                        userPrompt = cleanPrompt,
                        profile = profile,
                        activeRole = activeRole,
                        mode = mode
                    ).collect { chunk ->
                        if (chunk.isNotEmpty()) {
                            accumulated.append(chunk)
                            _streamState.value = AiStreamState.Streaming(accumulated.toString())
                        }
                    }
                }
                val finalReply = accumulated.toString().trim()
                if (finalReply.isNotEmpty()) {
                    erpRepository.saveChatMessage(
                        sender = "MODEL",
                        text = finalReply,
                        modelName = mode.modelId
                    )
                    _streamState.value = AiStreamState.Idle
                } else {
                    _streamState.value = AiStreamState.Error("Gemini returned an empty response. Please retry.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat timed out", e)
                _streamState.value = AiStreamState.Error("Response timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat failed", e)
                _streamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "AI assistant error. Please check your connection and try again."
                )
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            erpRepository.clearChatHistory()
            _streamState.value = AiStreamState.Idle
        }
    }

    private companion object {
        const val TAG = "CampusAiVM"
    }
}
