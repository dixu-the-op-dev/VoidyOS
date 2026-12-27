package com.example.system.island

import android.content.Context
import com.example.core.model.DynamicIslandState
import com.example.core.model.IslandType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DynamicIslandController(private val context: Context) {

    private val _islandState = MutableStateFlow(
        DynamicIslandState(
            type = IslandType.MEDIA,
            title = "Demon Slayer OST",
            subtitle = "Gurenge • LiSA",
            progress = 0.45f,
            isExpanded = false,
            leadingIconName = "music",
            trailingText = "02:14",
            isPlaying = true,
            isBubbleVisible = true,
            bubbleText = "60%",
            bubbleType = IslandType.CHARGING
        )
    )
    val islandState: StateFlow<DynamicIslandState> = _islandState.asStateFlow()

    fun setExpanded(expanded: Boolean) {
        _islandState.value = _islandState.value.copy(isExpanded = expanded)
    }

    fun togglePlay() {
        val current = _islandState.value
        _islandState.value = current.copy(isPlaying = !current.isPlaying)
    }

    fun toggleBubble() {
        val current = _islandState.value
        _islandState.value = current.copy(isBubbleVisible = !current.isBubbleVisible)
    }

    fun setActivity(type: IslandType, title: String, subtitle: String, progress: Float = 0f) {
        _islandState.value = _islandState.value.copy(
            type = type,
            title = title,
            subtitle = subtitle,
            progress = progress
        )
    }

    fun dismissCurrentActivity() {
        _islandState.value = _islandState.value.copy(
            isExpanded = false
        )
    }
}
