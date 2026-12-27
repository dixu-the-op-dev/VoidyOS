package com.xos20.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

sealed interface AppWidgetBindOutcome {
    data class Bound(val appWidgetId: Int, val info: AppWidgetProviderInfo?) : AppWidgetBindOutcome
    data class NeedsPermission(
        val appWidgetId: Int,
        val provider: ComponentName,
        val bindIntent: Intent
    ) : AppWidgetBindOutcome
    data object Unavailable : AppWidgetBindOutcome
}

/**
 * Android System AppWidgetHost integration for hosting third-party Android widgets on Home.
 */
object XosAppWidgetHost {
    const val HOST_ID = 0x564F4944 // "VOID"
    const val TYPE_PREFIX = "sys_appwidget_"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var hostInstance: AppWidgetHost? = null

    @Synchronized
    fun getHost(ctx: Context): AppWidgetHost {
        val appCtx = ctx.applicationContext ?: ctx
        appContext = appCtx
        return hostInstance ?: AppWidgetHost(appCtx, HOST_ID).also { hostInstance = it }
    }

    fun startListening(ctx: Context) {
        runCatching { getHost(ctx).startListening() }
    }

    fun stopListening(ctx: Context) {
        runCatching { getHost(ctx).stopListening() }
    }

    fun formatType(appWidgetId: Int): String = "$TYPE_PREFIX$appWidgetId"

    fun isHostedType(type: String): Boolean = parseWidgetId(type) != null

    fun parseWidgetId(type: String): Int? {
        if (!type.startsWith(TYPE_PREFIX)) return null
        return type.removePrefix(TYPE_PREFIX).toIntOrNull()?.takeIf { it > 0 }
    }

    fun deleteWidgetId(ctx: Context?, appWidgetId: Int) {
        if (appWidgetId <= 0) return
        val host = if (ctx != null) getHost(ctx) else hostInstance
        runCatching { host?.deleteAppWidgetId(appWidgetId) }
    }

    fun onWidgetRemoved(itemData: String, ctx: Context? = appContext) {
        val id = parseWidgetId(itemData) ?: return
        deleteWidgetId(ctx, id)
    }

    fun loadInstalledProviders(ctx: Context): List<AppWidgetProviderInfo> {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return emptyList()
        val pm = ctx.packageManager
        return runCatching {
            mgr.installedProviders.sortedBy { info ->
                runCatching { info.loadLabel(pm) }.getOrNull()?.lowercase() ?: info.provider.className
            }
        }.getOrDefault(emptyList())
    }

    fun tryAllocateAndBind(ctx: Context, provider: ComponentName): AppWidgetBindOutcome {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return AppWidgetBindOutcome.Unavailable
        val host = getHost(ctx)
        val appWidgetId = runCatching { host.allocateAppWidgetId() }.getOrNull() ?: return AppWidgetBindOutcome.Unavailable
        val bound = runCatching { mgr.bindAppWidgetIdIfAllowed(appWidgetId, provider) }.getOrDefault(false)
        if (bound) {
            val info = runCatching { mgr.getAppWidgetInfo(appWidgetId) }.getOrNull()
            return AppWidgetBindOutcome.Bound(appWidgetId, info)
        }
        val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        }
        return AppWidgetBindOutcome.NeedsPermission(appWidgetId, provider, bindIntent)
    }

    fun buildConfigureIntent(info: AppWidgetProviderInfo?, appWidgetId: Int): Intent? {
        val cfgComponent = info?.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = cfgComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun recommendedCellSpan(ctx: Context, info: AppWidgetProviderInfo): Pair<Int, Int> {
        val dpW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
            info.targetCellWidth.coerceIn(1, 4)
        } else {
            ((info.minWidth + 30) / 70).coerceIn(1, 4)
        }
        val dpH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight.coerceIn(1, 4)
        } else {
            ((info.minHeight + 30) / 70).coerceIn(1, 4)
        }
        return dpW to dpH
    }
}

@Composable
fun HostedAndroidAppWidgetView(
    appWidgetId: Int,
    widthDp: Dp,
    heightDp: Dp,
    material: WidgetMaterial = WidgetMaterial.SOLID,
    modifier: Modifier = Modifier,
    onRequestRebind: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    val mgr = remember(ctx) { AppWidgetManager.getInstance(ctx) }
    val info = remember(ctx, appWidgetId) {
        runCatching { mgr?.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }
    val shape = RoundedCornerShape(22.dp)

    if (info == null || mgr == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .widgetMaterialSurface(material, 22.dp)
                .clickable(enabled = onRequestRebind != null) { onRequestRebind?.invoke() }
                .padding(12.dp)
                .testTag("hosted_appwidget_missing_$appWidgetId"),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Widgets,
                contentDescription = "Android Widget",
                tint = Color(0xFFB89BFF),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "System Widget #$appWidgetId",
                color = rememberWidgetInk(material),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Tap to re-select in Widget Gallery",
                color = rememberWidgetInk(material).copy(alpha = 0.65f),
                fontSize = 10.sp,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val minW = widthDp.value.toInt().coerceAtLeast(60)
    val minH = heightDp.value.toInt().coerceAtLeast(48)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(Color.Transparent)
            .testTag("hosted_appwidget_$appWidgetId")
    ) {
        key(appWidgetId, minW, minH) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewCtx ->
                    val host = XosAppWidgetHost.getHost(viewCtx)
                    val hostView: AppWidgetHostView = host.createView(viewCtx.applicationContext, appWidgetId, info)
                    hostView.setAppWidget(appWidgetId, info)
                    val opts = Bundle().apply {
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
                    }
                    runCatching { hostView.updateAppWidgetOptions(opts) }
                    hostView
                },
                update = { hostView ->
                    val opts = Bundle().apply {
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
                    }
                    runCatching { hostView.updateAppWidgetOptions(opts) }
                }
            )
        }
    }
}
