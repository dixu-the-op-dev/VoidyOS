package com.example.system.ai

import android.content.Context
import com.example.core.model.FolaxChatMessage
import kotlinx.coroutines.flow.StateFlow

/**
 * Legacy compatibility alias for JarvisAiService.
 * Directs all queries through J.A.R.V.I.S.
 */
class FolaxAiService(context: Context) {
    private val delegate = JarvisAiService(context)

    val isThinking: StateFlow<Boolean> = delegate.isThinking

    suspend fun sendMessage(userText: String, onResponseChunk: (String) -> Unit): FolaxChatMessage {
        return delegate.sendMessage(userText, onResponseChunk)
    }
}
