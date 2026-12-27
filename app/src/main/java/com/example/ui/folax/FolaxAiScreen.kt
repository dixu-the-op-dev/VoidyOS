package com.example.ui.folax

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ui.jarvis.JarvisAiScreen

/**
 * Replaced Folax with J.A.R.V.I.S.
 * Forwards directly to JarvisAiScreen.
 */
@Composable
fun FolaxAiScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {}
) {
    JarvisAiScreen(
        modifier = modifier,
        onClose = onClose
    )
}
