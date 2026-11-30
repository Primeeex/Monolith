package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StrictnessMode
import com.example.system.StudyVaultRuntimeBus
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.random.Random

internal data class MathEquation(
    val prompt: String,
    val answer: Int
)

internal fun generateMathEquation(stage: Int): MathEquation {
    return when (stage) {
        0 -> {
            val a = Random.nextInt(14, 38)
            val b = Random.nextInt(17, 46)
            MathEquation("$a + $b = ?", a + b)
        }
        1 -> {
            val a = Random.nextInt(7, 15)
            val b = Random.nextInt(6, 13)
            val c = Random.nextInt(9, 24)
            MathEquation("($a × $b) + $c = ?", (a * b) + c)
        }
        else -> {
            val a = Random.nextInt(12, 23)
            val b = Random.nextInt(5, 11)
            val c = Random.nextInt(11, 29)
            MathEquation("($a × $b) - $c = ?", (a * b) - c)
        }
    }
}

@Composable
fun UnlockChallengeDialog(
    strictnessMode: StrictnessMode,
    onVerifyPartnerPin: (String) -> Boolean,
    onEmergencyUnlock: () -> Unit,
    onDismiss: () -> Unit
) {
    when (strictnessMode) {
        StrictnessMode.PARTNER_PIN -> PartnerPinUnlockDialog(
            onVerifyPin = onVerifyPartnerPin,
            onDismiss = onDismiss
        )

        StrictnessMode.FRICTION_GUARD -> FrictionMathGauntletDialog(
            onUnlockGranted = onEmergencyUnlock,
            onDismiss = onDismiss
        )

        StrictnessMode.IRONCLAD -> Unit
    }
}

@Composable
private fun PartnerPinUnlockDialog(
    onVerifyPin: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Partner PIN Required",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Enter the secret 4-digit PIN set before this session started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        pinInput = raw.filter { it.isDigit() }.take(6)
                        errorMessage = null
                    },
                    label = { Text("Secret PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("partner_pin_unlock_input")
                )
                errorMessage?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ok = onVerifyPin(pinInput)
                    if (ok) {
                        onDismiss()
                    } else {
                        errorMessage = "Incorrect PIN. Stay locked in."
                        pinInput = ""
                    }
                },
                enabled = pinInput.length >= 4,
                modifier = Modifier.testTag("confirm_partner_pin_unlock_button")
            ) {
                Text("Verify & Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay Locked")
            }
        }
    )
}

@Composable
private fun FrictionMathGauntletDialog(
    onUnlockGranted: () -> Unit,
    onDismiss: () -> Unit
) {
    var stage by remember { mutableIntStateOf(0) } // 0, 1, 2 = math; 3 = 5s hold
    var equation by remember { mutableStateOf(generateMathEquation(0)) }
    var answerInput by remember { mutableStateOf("") }
    var cooldownSeconds by remember {
        mutableIntStateOf(StudyVaultRuntimeBus.getFrictionCooldownRemainingSeconds())
    }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds = StudyVaultRuntimeBus.getFrictionCooldownRemainingSeconds()
        }
    }

    LaunchedEffect(isHolding, stage) {
        if (stage == 3 && isHolding) {
            val steps = 50
            for (i in 1..steps) {
                if (!isHolding) break
                delay(100L)
                holdProgress = i / steps.toFloat()
            }
            if (isHolding && holdProgress >= 1f) {
                onUnlockGranted()
                onDismiss()
            }
        } else {
            holdProgress = 0f
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (stage < 3) "Friction Guard (${stage + 1}/3)" else "Final 5-Second Hold",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (stage < 3) {
                    Text(
                        text = "Impulse check: solve 3 mental math problems without mistakes to break the seal early.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = equation.prompt,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    val submitCurrentAnswer = {
                        if (cooldownSeconds == 0 && answerInput.isNotBlank()) {
                            val parsed = answerInput.trim().toIntOrNull()
                            if (parsed == equation.answer) {
                                val nextStage = stage + 1
                                stage = nextStage
                                answerInput = ""
                                feedback = null
                                if (nextStage < 3) {
                                    equation = generateMathEquation(nextStage)
                                }
                            } else {
                                val penalty = StudyVaultRuntimeBus.recordFrictionWrongAnswer()
                                cooldownSeconds = penalty
                                stage = 0
                                answerInput = ""
                                equation = generateMathEquation(0)
                                feedback = "Wrong answer — streak reset to 1/3 (${penalty}s persistent cooldown)."
                            }
                        }
                    }

                    OutlinedTextField(
                        value = answerInput,
                        onValueChange = { raw ->
                            val cleaned = buildString {
                                raw.forEachIndexed { idx, c ->
                                    if (c.isDigit() || (c == '-' && idx == 0 && isEmpty())) {
                                        append(c)
                                    }
                                }
                            }.take(6)
                            answerInput = cleaned
                            feedback = null
                        },
                        enabled = cooldownSeconds == 0,
                        label = {
                            Text(
                                if (cooldownSeconds > 0) "Cooldown: ${cooldownSeconds}s" else "Answer"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitCurrentAnswer() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friction_math_input")
                    )

                    feedback?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Text(
                        text = "Press and hold the seal breaker continuously for 5 full seconds to exit early.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { holdProgress },
                        color = MaterialTheme.colorScheme.error,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isHolding = true
                                        tryAwaitRelease()
                                        isHolding = false
                                    }
                                )
                            }
                            .testTag("hold_to_unlock_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isHolding) {
                                    "HOLDING... ${(holdProgress * 100).toInt()}%"
                                } else {
                                    "PRESS & HOLD 5 SECONDS"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (stage < 3) {
                Button(
                    onClick = {
                        val parsed = answerInput.trim().toIntOrNull()
                        if (parsed == equation.answer) {
                            val nextStage = stage + 1
                            stage = nextStage
                            answerInput = ""
                            feedback = null
                            if (nextStage < 3) {
                                equation = generateMathEquation(nextStage)
                            }
                        } else {
                            val penalty = StudyVaultRuntimeBus.recordFrictionWrongAnswer()
                            cooldownSeconds = penalty
                            stage = 0
                            answerInput = ""
                            equation = generateMathEquation(0)
                            feedback = "Wrong answer — streak reset to 1/3 (${penalty}s persistent cooldown)."
                        }
                    },
                    enabled = cooldownSeconds == 0 && answerInput.isNotBlank() && answerInput != "-",
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("friction_math_submit_button")
                ) {
                    Text("Check")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Return to Study")
            }
        }
    )
}
