package com.xos20.launcher.jarvis

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

sealed interface JarvisMarkdownBlock {
    data class TextBlock(val text: String) : JarvisMarkdownBlock
    data class CodeBlock(val language: String, val code: String) : JarvisMarkdownBlock
}

fun splitMarkdownBlocks(raw: String): List<JarvisMarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val blocks = mutableListOf<JarvisMarkdownBlock>()
    val fence = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
    var cursor = 0
    fence.findAll(raw).forEach { match ->
        if (match.range.first > cursor) {
            val preceding = raw.substring(cursor, match.range.first).trim()
            if (preceding.isNotEmpty()) blocks.add(JarvisMarkdownBlock.TextBlock(preceding))
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        blocks.add(JarvisMarkdownBlock.CodeBlock(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) blocks.add(JarvisMarkdownBlock.TextBlock(tail))
    }
    return blocks
}

fun highlightSyntax(code: String): AnnotatedString {
    return buildAnnotatedString {
        val tokenRegex = Regex(
            "(</?[a-zA-Z0-9-]+>?)|(\"[^\"]*\"|'[^']*')|(\\b(?:fun|val|var|class|object|if|else|return|const|let|function|import|from|export|def|for|while|true|false|null|document|window|async|await)\\b)|(\\b\\d+(?:\\.\\d+)?\\b)|(//[^\\n]*|/\\*[\\s\\S]*?\\*/)"
        )
        var lastIndex = 0
        tokenRegex.findAll(code).forEach { m ->
            if (m.range.first > lastIndex) {
                withStyle(SpanStyle(color = Color(0xFFE2E8F0))) {
                    append(code.substring(lastIndex, m.range.first))
                }
            }
            val color = when {
                m.groupValues[1].isNotEmpty() -> Color(0xFF7DD3FC) // HTML tags
                m.groupValues[2].isNotEmpty() -> Color(0xFFA7F3D0) // Strings
                m.groupValues[3].isNotEmpty() -> Color(0xFFC084FC) // Keywords
                m.groupValues[4].isNotEmpty() -> Color(0xFFFBBF24) // Numbers
                m.groupValues[5].isNotEmpty() -> Color(0xFF64748B) // Comments
                else -> Color(0xFFE2E8F0)
            }
            withStyle(SpanStyle(color = color)) {
                append(m.value)
            }
            lastIndex = m.range.last + 1
        }
        if (lastIndex < code.length) {
            withStyle(SpanStyle(color = Color(0xFFE2E8F0))) {
                append(code.substring(lastIndex))
            }
        }
    }
}

@Composable
fun JarvisMarkdownMessage(
    markdown: String,
    codeWebViewEnabled: Boolean,
    isStreaming: Boolean = false,
    onRunPreview: (code: String, language: String) -> Unit
) {
    val context = LocalContext.current
    val blocks = remember(markdown) { splitMarkdownBlocks(markdown) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEachIndexed { idx, block ->
            val isLastTextBlock = isStreaming && idx == blocks.lastIndex && block is JarvisMarkdownBlock.TextBlock
            when (block) {
                is JarvisMarkdownBlock.TextBlock -> {
                    val textColor = JarvisColors.TextPrimary
                    val formatted = formatInlineMarkdown(block.text)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatted,
                            color = textColor,
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLastTextBlock) {
                            Spacer(Modifier.size(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(width = 7.dp, height = 16.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(JarvisColors.GlowBlue.copy(alpha = 0.85f))
                            )
                        }
                    }
                }

                is JarvisMarkdownBlock.CodeBlock -> {
                    val isRunnableWeb = codeWebViewEnabled && block.language.lowercase() in setOf(
                        "html", "htm", "svg", "css", "js", "javascript"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0D1018))
                            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF171C2B))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = block.language.uppercase(),
                                color = JarvisColors.AccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF23293C))
                                        .clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Code", block.code))
                                            Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text("Copy", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                                if (isRunnableWeb) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(JarvisColors.AccentViolet)
                                            .clickable { onRunPreview(block.code, block.language) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("Run Preview", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        ) {
                            Text(
                                text = highlightSyntax(block.code),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        val pattern = Regex("(\\*\\*[^*]+\\*\\*)|(`[^`]+`)|(\\*[^*]+\\*)")
        var idx = 0
        pattern.findAll(text).forEach { m ->
            if (m.range.first > idx) append(text.substring(idx, m.range.first))
            when {
                m.groupValues[1].isNotEmpty() -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                        append(m.groupValues[1].removeSurrounding("**"))
                    }
                }
                m.groupValues[2].isNotEmpty() -> {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = Color(0xFF23293B),
                            color = JarvisColors.AccentCyan
                        )
                    ) {
                        append(" ${m.groupValues[2].removeSurrounding("`")} ")
                    }
                }
                m.groupValues[3].isNotEmpty() -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(m.groupValues[3].removeSurrounding("*"))
                    }
                }
            }
            idx = m.range.last + 1
        }
        if (idx < text.length) append(text.substring(idx))
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun JarvisCodeStudioScreen(
    initialCode: String,
    initialLanguage: String,
    initialFilename: String,
    webViewRunnerEnabled: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Split Code+Preview / Code, 1 = Live Preview Full
    var code by remember(initialCode) { mutableStateOf(initialCode.ifBlank { DEFAULT_HTML_PREVIEW }) }
    var activeRunHtml by remember(initialCode) { mutableStateOf(wrapRunnableHtml(initialCode.ifBlank { DEFAULT_HTML_PREVIEW }, initialLanguage)) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.BgOled)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header matching screenshot 1795292917695_25cbd5fa.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("code_studio_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
            }
            Text(
                text = "Code & Preview Studio",
                color = JarvisColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("code_studio_settings")) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = JarvisColors.TextPrimary)
            }
        }

        // Segmented Toggle: Code | Live Preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(JarvisColors.SurfaceDark)
                .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(10.dp))
        ) {
            listOf("Code", "Live Preview").forEachIndexed { idx, label ->
                val sel = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (sel) Color(0xFF7B7EF8) else Color.Transparent)
                        .clickable {
                            selectedTab = idx
                            if (idx == 1) {
                                activeRunHtml = wrapRunnableHtml(code, initialLanguage)
                                reloadNonce++
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (sel) Color.White else JarvisColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (selectedTab == 0) {
            // Code Editor Card with Line Numbers + Live Mini Preview Card below
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.54f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(JarvisColors.SurfaceDark)
                        .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Description, null, tint = JarvisColors.TextSecondary, modifier = Modifier.size(16.dp))
                            Text(initialFilename, color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, Color(0xFF7B7EF8), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText(initialFilename, code))
                                        Toast.makeText(context, "Copied $initialFilename", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text("Copy", color = Color(0xFF9EA1FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF7B7EF8))
                                    .clickable {
                                        activeRunHtml = wrapRunnableHtml(code, initialLanguage)
                                        reloadNonce++
                                    }
                                    .padding(horizontal = 14.dp, vertical = 5.dp)
                                    .testTag("code_studio_run")
                            ) {
                                Text("Run", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Line Numbers + Editable Code
                    val lines = remember(code) { code.lines().size.coerceAtLeast(1) }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF0E121C))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.width(28.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            for (i in 1..lines) {
                                Text(
                                    text = i.toString(),
                                    color = JarvisColors.TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = code,
                            onValueChange = { code = it },
                            textStyle = TextStyle(
                                color = Color(0xFFE2E8F0),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 18.sp
                            ),
                            cursorBrush = SolidColor(JarvisColors.AccentCyan),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Inline Live Sandbox Preview Card
                SandboxedPreviewCard(
                    html = activeRunHtml,
                    reloadNonce = reloadNonce,
                    enabled = webViewRunnerEnabled,
                    onRefresh = {
                        activeRunHtml = wrapRunnableHtml(code, initialLanguage)
                        reloadNonce++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.46f)
                )
            }
        } else {
            SandboxedPreviewCard(
                html = activeRunHtml,
                reloadNonce = reloadNonce,
                enabled = webViewRunnerEnabled,
                onRefresh = {
                    activeRunHtml = wrapRunnableHtml(code, initialLanguage)
                    reloadNonce++
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedPreviewCard(
    html: String,
    reloadNonce: Int,
    enabled: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(JarvisColors.SurfaceDark)
            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Code, null, tint = JarvisColors.AccentCyan, modifier = Modifier.size(18.dp))
                Text("Sandboxed Live Preview", color = JarvisColors.TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = JarvisColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!enabled) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Code WebView Runner plugin is disabled in Settings & Plugins.",
                    color = JarvisColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.parseColor("#0B0E17"))
                        settings.javaScriptEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.domStorageEnabled = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                        }
                        loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        tag = "$reloadNonce|${html.hashCode()}"
                    }
                },
                update = { wv ->
                    val signature = "$reloadNonce|${html.hashCode()}"
                    if (wv.tag != signature) {
                        wv.tag = signature
                        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
            )
        }
    }
}

private fun wrapRunnableHtml(raw: String, lang: String): String {
    val trimmed = raw.trim()
    val wrappedBody = when (lang.lowercase()) {
        "js", "javascript" -> "<pre id='out'></pre><script>$trimmed</script>"
        "css" -> "<style>$trimmed</style><div class='preview'>CSS Preview Active</div>"
        else -> trimmed
    }
    return if (wrappedBody.contains("<html", ignoreCase = true)) {
        wrappedBody
    } else {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <style>
            html, body { margin: 0; padding: 10px; background: #0B0E17; color: #F3F6FC; font-family: system-ui, -apple-system, sans-serif; }
          </style>
        </head>
        <body>$wrappedBody</body>
        </html>
        """.trimIndent()
    }
}
