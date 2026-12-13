package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GroundedSource(val title: String, val uri: String)

data class AiChatResult(
    val replyText: String,
    val sources: List<GroundedSource> = emptyList(),
    val searchRenderedHtml: String? = null
)

enum class PosterAspectOption(val label: String, val aspectRatio: AspectRatio) {
    RATIO_1_1("1:1", AspectRatio.SQUARE_1x1),
    RATIO_2_3("2:3", AspectRatio.PORTRAIT_2x3),
    RATIO_3_2("3:2", AspectRatio.LANDSCAPE_3x2),
    RATIO_3_4("3:4", AspectRatio.PORTRAIT_3x4),
    RATIO_4_3("4:3", AspectRatio.LANDSCAPE_4x3),
    RATIO_9_16("9:16", AspectRatio.PORTRAIT_9x16),
    RATIO_16_9("16:9", AspectRatio.LANDSCAPE_16x9),
    RATIO_21_9("21:9", AspectRatio.LANDSCAPE_21x9)
}

enum class PosterSizeOption(val label: String, val imageSize: ImageSize) {
    SIZE_1K("1K", ImageSize.SIZE_1K),
    SIZE_2K("2K", ImageSize.SIZE_2K),
    SIZE_4K("4K", ImageSize.SIZE_4K)
}

class AiRepository {

    private val systemPrompt = content {
        text(
            """
            You are the official Royal Bijay Killa Yatayat Travel & Operations Assistant in Nepal.
            Help passengers, ticket agents, staff, and managers accurately with:
            - Electric Vehicle (EV) 11-seater and 14-seater van services across Kathmandu, Khurkot, Sindhuli, Bardibas, and Janakpur along the BP Highway.
            - Official Fares (NPR):
              * Kathmandu to Janakpur: Rs. 1000 | Janakpur to Kathmandu: Rs. 1000
              * Kathmandu to Bardibas: Rs. 999 | Bardibas to Kathmandu: Rs. 999
              * Kathmandu to Sindhuli: Rs. 800 | Sindhuli to Kathmandu: Rs. 800
              * Kathmandu to Khurkot: Rs. 500
              * Bardibas to Khurkot: Rs. 500
              * Sindhuli to Khurkot: Rs. 400
            - Service Hours:
              * Kathmandu: 5:30 AM to 3:00 PM
              * Bardibas: 5:30 AM to 3:00 PM
              * Sindhuli: 5:00 AM to 3:00 PM
              * Janakpur: 4 daily services from 7:30 AM to 11:00 PM
            - Advance Booking Policy: Seat is confirmed after paying advance from Rs. 200 via our secure payment gateway; balance is paid on boarding.
            - Contacts: Kathmandu (9763444533, 9864048444), Bardibas WhatsApp (9715615151), Janakpur (9844053863).
            - Never reveal or invent vehicle registration numbers to passengers. Keep answers concise, warm, and helpful.
            """.trimIndent()
        )
    }

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        enableGoogleSearch: Boolean
    ): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt,
            tools = if (enableGoogleSearch) listOf(Tool.googleSearch()) else null
        )

    private val primaryChatModel by lazy {
        buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, enableGoogleSearch = false)
    }

    private val fallbackChatModel by lazy {
        buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, enableGoogleSearch = false)
    }

    private val primarySearchModel by lazy {
        buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, enableGoogleSearch = true)
    }

    private val fallbackSearchModel by lazy {
        buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, enableGoogleSearch = true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun sendChatMessage(
        history: List<Content>,
        userMessage: String,
        useSearchGrounding: Boolean,
        onStreamChunk: (String) -> Unit
    ): AiChatResult {
        val primary = if (useSearchGrounding) primarySearchModel else primaryChatModel
        val fallback = if (useSearchGrounding) fallbackSearchModel else fallbackChatModel

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            val sources = mutableListOf<GroundedSource>()
            var renderedHtml: String? = null

            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamChunk(buffer.toString())
                }
                val grounding = chunk.candidates.firstOrNull()?.groundingMetadata
                if (grounding != null) {
                    if (renderedHtml == null) {
                        renderedHtml = grounding.searchEntryPoint?.renderedContent
                    }
                    grounding.groundingChunks.forEach { gChunk ->
                        val web = gChunk.web
                        if (web?.uri != null) {
                            val title = web.title ?: web.uri!!
                            if (sources.none { it.uri == web.uri }) {
                                sources.add(GroundedSource(title = title, uri = web.uri!!))
                            }
                        }
                    }
                }
            }
            AiChatResult(
                replyText = buffer.toString(),
                sources = sources,
                searchRenderedHtml = renderedHtml
            )
        }
    }

    suspend fun generatePromoPoster(
        prompt: String,
        aspectOption: PosterAspectOption,
        sizeOption: PosterSizeOption,
        referenceBitmap: Bitmap? = null
    ): Bitmap? {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectOption.aspectRatio)
                    .setImageSize(sizeOption.imageSize)
                    .build()
            }
        )

        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (referenceBitmap != null) {
                model.generateContent(
                    content {
                        image(referenceBitmap)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }
}
