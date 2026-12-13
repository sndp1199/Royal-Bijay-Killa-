package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiRepository
import com.example.data.GroundedSource
import com.example.data.PosterAspectOption
import com.example.data.PosterSizeOption
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatBubble(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val sources: List<GroundedSource> = emptyList(),
    val searchRenderedHtml: String? = null
)

sealed interface PosterUiState {
    data object Idle : PosterUiState
    data object Loading : PosterUiState
    data class Success(val bitmap: Bitmap) : PosterUiState
    data class Error(val message: String) : PosterUiState
}

class AiViewModel(
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    private val conversationHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow(
        listOf(
            ChatBubble(
                id = "welcome",
                isUser = false,
                text = "Namaste! I am your Royal Bijay Killa Yatayat AI Assistant. Ask me about Kathmandu, Sindhuli, Bardibas, Khurkot & Janakpur EV departures, fares, Rs. 200 advance booking, or turn on Google Search for live BP Highway updates!"
            )
        )
    )
    val messages: StateFlow<List<ChatBubble>> = _messages.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _useSearchGrounding = MutableStateFlow(false)
    val useSearchGrounding: StateFlow<Boolean> = _useSearchGrounding.asStateFlow()

    private val _posterState = MutableStateFlow<PosterUiState>(PosterUiState.Idle)
    val posterState: StateFlow<PosterUiState> = _posterState.asStateFlow()

    fun toggleSearchGrounding(enabled: Boolean) {
        _useSearchGrounding.value = enabled
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun sendMessage(userInput: String) {
        val trimmed = userInput.trim()
        if (trimmed.isBlank() || _isChatLoading.value) return

        val userBubble = ChatBubble(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        _messages.value = _messages.value + userBubble
        _isChatLoading.value = true
        _streamingReply.value = ""
        _chatError.value = null

        viewModelScope.launch {
            try {
                val result = aiRepository.sendChatMessage(
                    history = conversationHistory.toList(),
                    userMessage = trimmed,
                    useSearchGrounding = _useSearchGrounding.value,
                    onStreamChunk = { partial ->
                        _streamingReply.value = partial
                    }
                )
                if (result.replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(trimmed) })
                    conversationHistory.add(content("model") { text(result.replyText) })
                    _messages.value = _messages.value + ChatBubble(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = result.replyText,
                        sources = result.sources,
                        searchRenderedHtml = result.searchRenderedHtml
                    )
                } else {
                    _chatError.value = "Gemini returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _chatError.value = "Request timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _chatError.value = e.localizedMessage ?: "Failed to connect to Gemini AI."
            } finally {
                _streamingReply.value = null
                _isChatLoading.value = false
            }
        }
    }

    fun generatePoster(
        prompt: String,
        aspectOption: PosterAspectOption,
        sizeOption: PosterSizeOption,
        referenceBitmap: Bitmap? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return

        viewModelScope.launch {
            _posterState.value = PosterUiState.Loading
            try {
                val bitmap = aiRepository.generatePromoPoster(
                    prompt = cleanPrompt,
                    aspectOption = aspectOption,
                    sizeOption = sizeOption,
                    referenceBitmap = referenceBitmap
                )
                if (bitmap != null) {
                    _posterState.value = PosterUiState.Success(bitmap)
                } else {
                    _posterState.value = PosterUiState.Error("No image was returned by Nano Banana.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _posterState.value = PosterUiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _posterState.value = PosterUiState.Error(
                    e.localizedMessage ?: "Image generation failed."
                )
            }
        }
    }

    companion object {
        private const val TAG = "AiViewModel"

        fun provideFactory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { AiViewModel(AiRepository()) }
        }
    }
}
