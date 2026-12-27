package com.xos20.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import kotlin.math.roundToInt

@Composable
fun AccessibilitySettingsScreen(
    ui: Ui,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val cfg = ui.cfg

    val glass = LiquidGlassManager.activeConfig
    val isLight = isGlassSurfaceLight(ui.isLightWallpaper, glass)
    val ink = adaptiveGlassInk(ui.isLightWallpaper, glass, cfg.textColorMode.v)
    val subInk = adaptiveGlassSubInk(ui.isLightWallpaper, glass, cfg.textColorMode.v)
    val accent = adaptiveGlassAccent(ui.isLightWallpaper, glass, cfg.textColorMode.v)
    val rowBg = adaptiveGlassRowBg(ui.isLightWallpaper, glass, cfg.textColorMode.v)

    @Composable
    fun toggleRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        tag: String,
        onToggle: (Boolean) -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(Glass.Default, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = subInk, fontSize = 12.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                modifier = Modifier.testTag(tag)
            )
        }
    }

    PanelSurface(scrim = if (glass.dark) 0.42f else 0.18f, lightFrosted = isLight && !glass.dark, preserveTextColorMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(rowBg)
                        .clickable { onBack() }
                        .testTag("a11y_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Accessibility & Ergonomics", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Motion, transparency, contrast & touch targets", color = subInk, fontSize = 12.sp)
                }
            }

            toggleRow(
                title = "Reduce Motion",
                subtitle = "Disable bouncy spring overshoot and morph scaling",
                checked = cfg.reduceMotion.v,
                tag = "a11y_reduce_motion_switch"
            ) { on ->
                cfg.reduceMotion.set(on)
                LiquidTransformEngine.reducedMotion = on
            }

            toggleRow(
                title = "Reduce Transparency",
                subtitle = "Switch translucent glass cards to clearer high-opacity fills",
                checked = cfg.reduceTransparency.v,
                tag = "a11y_reduce_transparency_switch"
            ) { on ->
                cfg.reduceTransparency.set(on)
                LiquidGlassManager.updateAccessibility(ctx, reduceTransparencyEnabled = on, increaseContrastEnabled = cfg.highContrast.v)
            }

            toggleRow(
                title = "High Contrast Rims & Ink",
                subtitle = "Boost border contrast and legibility across glass surfaces",
                checked = cfg.highContrast.v,
                tag = "a11y_high_contrast_switch"
            ) { on ->
                cfg.highContrast.set(on)
                LiquidGlassManager.updateAccessibility(ctx, reduceTransparencyEnabled = cfg.reduceTransparency.v, increaseContrastEnabled = on)
            }

            toggleRow(
                title = "Touch Target Boost",
                subtitle = "Expand interactive tap hit zones to 56dp+",
                checked = cfg.touchTargetBoost.v,
                tag = "a11y_touch_boost_switch"
            ) { on ->
                cfg.touchTargetBoost.set(on)
            }

            toggleRow(
                title = "One-Handed Reach Shift",
                subtitle = "Shift lower grids for easier single-hand thumb reach",
                checked = cfg.oneHandedMode.v,
                tag = "a11y_one_handed_switch"
            ) { on ->
                cfg.oneHandedMode.set(on)
            }

            val prefsVer by DynamicBarPrefs.version.collectAsState()
            val edgeSwipeOn = remember(prefsVer) { DynamicBarPrefs.globalEdgeSwipeEnabled(ctx) }
            val orbOn = remember(prefsVer) { DynamicBarPrefs.floatingJarvisOrbEnabled(ctx) }

            toggleRow(
                title = "Global Edge-Swipe Panels Over Apps",
                subtitle = "Swipe down top-left for Notifications or top-right for Control Center from any app",
                checked = edgeSwipeOn,
                tag = "a11y_global_edge_swipe_switch"
            ) { on ->
                DynamicBarPrefs.setGlobalEdgeSwipeEnabled(ctx, on)
                DynamicBarRouteLadder.syncOverlayService(ctx)
            }

            toggleRow(
                title = "Floating Jarvis Trigger Over Apps",
                subtitle = "Show an optional quick-launch Jarvis orb in top corner over other apps",
                checked = orbOn,
                tag = "a11y_floating_jarvis_orb_switch"
            ) { on ->
                DynamicBarPrefs.setFloatingJarvisOrbEnabled(ctx, on)
                DynamicBarRouteLadder.syncOverlayService(ctx)
            }

            // Label Font Size Stepper
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(Glass.Default, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AccessibilityNew, null, tint = accent, modifier = Modifier.size(18.dp))
                        Text("Label Font Size", color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("${(cfg.labelFontSizeSp.v * 10).roundToInt() / 10f} sp", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Compact" to 11f, "Standard" to 12.5f, "Large" to 14.5f, "XL" to 16f).forEach { (lbl, sz) ->
                        val sel = kotlin.math.abs(cfg.labelFontSizeSp.v - sz) < 0.4f
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) accent else rowBg)
                                .clickable { cfg.labelFontSizeSp.set(sz) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (sel) Color.White else ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Haptic Strength
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(Glass.Default, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Haptic Feedback Strength", color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Off" to 0, "Crisp" to 1, "Strong" to 2).forEach { (lbl, lvl) ->
                        val sel = cfg.hapticStrength.v == lvl
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) accent else rowBg)
                                .clickable { cfg.hapticStrength.set(lvl) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (sel) Color.White else ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
