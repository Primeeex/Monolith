package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomThemeConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.buildCustomColorScheme
import java.util.Locale

private enum class ThemeColorRole(val label: String, val tag: String) {
    PRIMARY("Primary", "primary"),
    SECONDARY("Secondary", "secondary"),
    CANVAS("Canvas", "canvas")
}

private data class CuratedThemePalette(
    val id: String,
    val name: String,
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val canvasArgb: Int
)

private val CuratedCustomPalettes = listOf(
    CuratedThemePalette(
        id = "sakura_dusk",
        name = "Sakura Dusk",
        primaryArgb = 0xFFFF7EB6.toInt(),
        secondaryArgb = 0xFF9F8CFF.toInt(),
        canvasArgb = 0xFF120B14.toInt()
    ),
    CuratedThemePalette(
        id = "cyber_violet",
        name = "Cyber Violet",
        primaryArgb = 0xFFA855F7.toInt(),
        secondaryArgb = 0xFF22D3EE.toInt(),
        canvasArgb = 0xFF0C0A18.toInt()
    ),
    CuratedThemePalette(
        id = "solar_ember",
        name = "Solar Ember",
        primaryArgb = 0xFFFF6B4A.toInt(),
        secondaryArgb = 0xFFFFB84D.toInt(),
        canvasArgb = 0xFF140C0A.toInt()
    ),
    CuratedThemePalette(
        id = "nordic_mint",
        name = "Nordic Mint",
        primaryArgb = 0xFF2DD4BF.toInt(),
        secondaryArgb = 0xFF60A5FA.toInt(),
        canvasArgb = 0xFF071215.toInt()
    ),
    CuratedThemePalette(
        id = "matcha_zen",
        name = "Matcha Zen",
        primaryArgb = 0xFFA3E635.toInt(),
        secondaryArgb = 0xFFFACC15.toInt(),
        canvasArgb = 0xFF0D130B.toInt()
    ),
    CuratedThemePalette(
        id = "obsidian_gold",
        name = "Obsidian Gold",
        primaryArgb = 0xFFF0A830.toInt(),
        secondaryArgb = 0xFF38C69A.toInt(),
        canvasArgb = 0xFF0B0E11.toInt()
    )
)

@Composable
fun CustomThemePickerCard(
    customTheme: CustomThemeConfig,
    onUpdateCustomTheme: (CustomThemeConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedRole by remember { mutableStateOf(ThemeColorRole.PRIMARY) }

    val activeRoleArgb = when (selectedRole) {
        ThemeColorRole.PRIMARY -> customTheme.primaryColorArgb
        ThemeColorRole.SECONDARY -> customTheme.secondaryColorArgb
        ThemeColorRole.CANVAS -> customTheme.canvasColorArgb
    }

    val initialHsv = remember(activeRoleArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(activeRoleArgb, it) }
    }
    var hue by remember(selectedRole) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(selectedRole) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(selectedRole) { mutableFloatStateOf(initialHsv[2]) }
    var hexDraft by remember(selectedRole, activeRoleArgb) {
        mutableStateOf(formatArgbHex(activeRoleArgb))
    }

    // Keep HSV synced when user taps a curated palette preset
    LaunchedEffect(activeRoleArgb) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(activeRoleArgb, hsv)
        val currentComputed = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
        if ((currentComputed and 0xFFFFFF) != (activeRoleArgb and 0xFFFFFF)) {
            hue = hsv[0]
            sat = hsv[1]
            value = hsv[2]
        }
    }

    fun emitRoleColor(newArgb: Int) {
        val opaqueArgb = newArgb or (0xFF shl 24)
        val updated = when (selectedRole) {
            ThemeColorRole.PRIMARY -> customTheme.copy(enabled = true, primaryColorArgb = opaqueArgb)
            ThemeColorRole.SECONDARY -> customTheme.copy(enabled = true, secondaryColorArgb = opaqueArgb)
            ThemeColorRole.CANVAS -> customTheme.copy(enabled = true, canvasColorArgb = opaqueArgb)
        }
        onUpdateCustomTheme(updated)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (customTheme.enabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("custom_theme_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Master Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Custom Theme Studio",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (customTheme.enabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = if (customTheme.enabled) "CUSTOM" else "AMBIENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (customTheme.enabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (customTheme.enabled) {
                                "Overrides ambient sound palettes across app & lock overlay"
                            } else {
                                "Using ambient soundscape themes — enable to design your own"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = customTheme.enabled,
                    onCheckedChange = { enabled ->
                        onUpdateCustomTheme(customTheme.copy(enabled = enabled))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("switch_custom_theme")
                )
            }

            // Quick-Start Curated Palettes (always visible for 1-tap theme customization)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "QUICK-START CUSTOM PALETTES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CuratedCustomPalettes, key = { it.id }) { palette ->
                        val isActive = customTheme.enabled &&
                            (customTheme.primaryColorArgb and 0xFFFFFF) == (palette.primaryArgb and 0xFFFFFF) &&
                            (customTheme.secondaryColorArgb and 0xFFFFFF) == (palette.secondaryArgb and 0xFFFFFF) &&
                            (customTheme.canvasColorArgb and 0xFFFFFF) == (palette.canvasArgb and 0xFFFFFF)

                        Surface(
                            onClick = {
                                onUpdateCustomTheme(
                                    CustomThemeConfig(
                                        enabled = true,
                                        primaryColorArgb = palette.primaryArgb,
                                        secondaryColorArgb = palette.secondaryArgb,
                                        canvasColorArgb = palette.canvasArgb
                                    )
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier.testTag("custom_palette_${palette.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(palette.canvasArgb))
                                        .border(1.5.dp, Color(palette.primaryArgb), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(palette.secondaryArgb))
                                    )
                                }
                                Text(
                                    text = palette.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected palette",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expandable Full HSV Color Picker Studio
            AnimatedVisibility(
                visible = customTheme.enabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Live Mini-Vault Preview Strip
                    ThemePreviewBanner(config = customTheme)

                    // 3 Color Role Selector Chips (Primary / Secondary / Canvas)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeColorRole.entries.forEach { role ->
                            val roleArgb = when (role) {
                                ThemeColorRole.PRIMARY -> customTheme.primaryColorArgb
                                ThemeColorRole.SECONDARY -> customTheme.secondaryColorArgb
                                ThemeColorRole.CANVAS -> customTheme.canvasColorArgb
                            }
                            val selected = selectedRole == role
                            Surface(
                                onClick = { selectedRole = role },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.background
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("color_role_${role.tag}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(roleArgb))
                                            .border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                    )
                                    Text(
                                        text = role.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = formatArgbHex(roleArgb),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 2D Saturation × Brightness Spectrum Pad
                    SaturationValueSpectrumPad(
                        hue = hue,
                        saturation = sat,
                        value = value,
                        onSaturationValueChange = { newSat, newVal ->
                            sat = newSat
                            value = newVal
                            val argb = AndroidColor.HSVToColor(floatArrayOf(hue, newSat, newVal))
                            hexDraft = formatArgbHex(argb)
                            emitRoleColor(argb)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .testTag("color_picker_sv_pad")
                    )

                    // 360° Hue Spectrum Bar
                    HueSpectrumBar(
                        hue = hue,
                        onHueChange = { newHue ->
                            hue = newHue
                            val argb = AndroidColor.HSVToColor(floatArrayOf(newHue, sat, value))
                            hexDraft = formatArgbHex(argb)
                            emitRoleColor(argb)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("color_picker_hue_bar")
                    )

                    // Hex Code Direct Input + Live Swatch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(activeRoleArgb))
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        )
                        OutlinedTextField(
                            value = hexDraft,
                            onValueChange = { raw ->
                                val filtered = raw.uppercase(Locale.US)
                                    .filter { it in "0123456789ABCDEF#" }
                                    .take(7)
                                hexDraft = if (filtered.startsWith("#")) filtered else "#$filtered".take(7)
                                parseHexArgb(hexDraft)?.let { parsed ->
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(parsed, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    value = hsv[2]
                                    emitRoleColor(parsed)
                                }
                            },
                            label = { Text("${selectedRole.label} Hex") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                parseHexArgb(hexDraft)?.let { emitRoleColor(it) }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("color_picker_hex_input")
                        )
                    }

                    // Return to Dynamic Environment Presets Button
                    OutlinedButton(
                        onClick = {
                            onUpdateCustomTheme(customTheme.copy(enabled = false))
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_to_ambient_themes_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Use Ambient Soundscape Themes",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewBanner(config: CustomThemeConfig) {
    val previewScheme = remember(config) { buildCustomColorScheme(config) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = previewScheme.background,
        border = BorderStroke(1.dp, previewScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_theme_live_preview")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 4.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = previewScheme.outline,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = previewScheme.primary,
                            startAngle = -90f,
                            sweepAngle = 260f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "25m",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = previewScheme.onBackground
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "LIVE VAULT PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewScheme.primary
                    )
                    Text(
                        text = "Applies to app, lock & overlay",
                        style = MaterialTheme.typography.bodySmall,
                        color = previewScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = previewScheme.secondaryContainer,
                border = BorderStroke(1.dp, previewScheme.secondary.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = previewScheme.secondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SaturationValueSpectrumPad(
    hue: Float,
    saturation: Float,
    value: Float,
    onSaturationValueChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val pureHueColor = remember(hue) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    }
    val selectedColor = remember(hue, saturation, value) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
    }
    val borderColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .pointerInput(hue) {
                detectTapGestures { offset ->
                    val s = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val v = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                    onSaturationValueChange(s, v)
                }
            }
            .pointerInput(hue) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val pos = change.position
                    val s = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val v = (1f - (pos.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                    onSaturationValueChange(s, v)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Horizontal white -> pure hue gradient (Saturation)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor)
                )
            )
            // Vertical transparent -> black gradient (Value / Brightness)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )

            // Reticle showing active (saturation, value) point
            val cx = (saturation.coerceIn(0f, 1f)) * size.width
            val cy = (1f - value.coerceIn(0f, 1f)) * size.height
            val center = Offset(cx, cy)

            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 12.dp.toPx(),
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = selectedColor,
                radius = 9.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 10.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun HueSpectrumBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val spectrumColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }
    val thumbColor = remember(hue) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onHueChange(fraction * 360f)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onHueChange(fraction * 360f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackHeight = 16.dp.toPx()
            val trackTop = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                brush = Brush.horizontalGradient(colors = spectrumColors),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            val thumbX = ((hue.coerceIn(0f, 360f) / 360f) * size.width)
                .coerceIn(12.dp.toPx(), (size.width - 12.dp.toPx()).coerceAtLeast(12.dp.toPx()))
            val center = Offset(thumbX, size.height / 2f)

            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 13.dp.toPx(),
                center = center
            )
            drawCircle(
                color = thumbColor,
                radius = 10.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 11.dp.toPx(),
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

private fun formatArgbHex(argb: Int): String {
    return String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
}

private fun parseHexArgb(raw: String): Int? {
    val clean = raw.removePrefix("#").trim()
    if (clean.length != 6) return null
    return runCatching {
        val rgb = clean.toInt(16)
        rgb or (0xFF shl 24)
    }.getOrNull()
}
