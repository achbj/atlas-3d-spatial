package com.achbj.atlas3d.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.achbj.atlas3d.engine.AtlasAssemblyEngine
import com.achbj.atlas3d.model.AtlasCatalog
import com.achbj.atlas3d.model.AtlasModule
import com.achbj.atlas3d.model.AtlasUiState
import com.achbj.atlas3d.model.QuizFeedbackState
import com.achbj.atlas3d.model.StudyLevel
import com.achbj.atlas3d.model.TutorBackend
import com.achbj.atlas3d.model.TutorLessonResponse
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import kotlin.math.roundToInt

private val PanelShape = RoundedCornerShape(28.dp)
private val CardShape = RoundedCornerShape(16.dp)
private val ChipShape = RoundedCornerShape(12.dp)

@Composable
fun AtlasExplorerPanel(
    state: AtlasUiState,
    onSelectModule: (AtlasModule) -> Unit,
    onSetExplodePct: (Int) -> Unit,
    onToggleXRay: () -> Unit,
    onToggleAnimate: () -> Unit,
    onRotateYaw: (Float) -> Unit,
    onSelectPart: (String) -> Unit,
    onToggleTour: () -> Unit,
) {
    val parts = AtlasCatalog.partsFor(state.module)
    val masteryPct = AtlasAssemblyEngine.masteryProgressPct(state)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, PanelShape)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        // Header + Mastery Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "Atlas 3D",
                    style = PicoTheme.typography.titleLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${state.module.domain} · ${parts.size} Interactive Parts",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(PicoTheme.colorScheme.interaction)
                    .semantics(mergeDescendants = true) { contentDescription = "$masteryPct% Explored" }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "$masteryPct% Mastery",
                    style = PicoTheme.typography.labelMedium,
                    color = PicoTheme.colorScheme.labelPrimaryLight,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // 4 Everyday 3D Learning Assemblies (2x2 Grid)
        SectionTitle("Spatial Learning Models")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModuleButton(AtlasModule.JET_TURBOFAN, state.module == AtlasModule.JET_TURBOFAN, Modifier.weight(1f), onSelectModule)
            ModuleButton(AtlasModule.HUMAN_HEART, state.module == AtlasModule.HUMAN_HEART, Modifier.weight(1f), onSelectModule)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModuleButton(AtlasModule.EV_MOTOR, state.module == AtlasModule.EV_MOTOR, Modifier.weight(1f), onSelectModule)
            ModuleButton(AtlasModule.TRANSFORMER_AI, state.module == AtlasModule.TRANSFORMER_AI, Modifier.weight(1f), onSelectModule)
        }

        // Exploded View Dissection Controls
        SectionTitle("3D Dissection & Exploded View (${state.explodePct}%)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "Assemble", 50 to "Split 50%", 100 to "Explode").forEach { (pct, label) ->
                val active = state.explodePct == pct
                Button(
                    onClick = { onSetExplodePct(pct) },
                    size = ButtonDefaults.Regular,
                    colors = if (active) {
                        ButtonDefaults.buttonColors(
                            containerColor = PicoTheme.colorScheme.interaction,
                            contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Dissection $label $pct" },
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }

        // X-Ray Cutaway, Motion & Rotation Controls
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onToggleXRay,
                size = ButtonDefaults.Regular,
                colors = if (state.xRayShell) {
                    ButtonDefaults.buttonColors(
                        containerColor = PicoTheme.colorScheme.interaction,
                        contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .weight(1.1f)
                    .semantics { contentDescription = "Toggle X-Ray Shell" },
            ) { Text("X-Ray Shell", maxLines = 1) }
            Button(
                onClick = onToggleAnimate,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(0.95f)
                    .semantics { contentDescription = "Toggle Live Animation" },
            ) { Text(if (state.animationActive) "Live On" else "Paused", maxLines = 1) }
            Button(
                onClick = { onRotateYaw(45f) },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(0.95f)
                    .semantics { contentDescription = "Rotate 3D Assembly" },
            ) { Text("Rotate 45°", maxLines = 1) }
        }

        // Interactive 3D Component Picker (tap in 3D space OR tap here)
        SectionTitle("Inspect Components (Tap 3D or Select)")
        parts.chunked(2).forEach { rowParts ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowParts.forEach { part ->
                    val selected = part.id == state.selectedPartId
                    Button(
                        onClick = { onSelectPart(part.id) },
                        size = ButtonDefaults.Regular,
                        colors = if (selected) {
                            ButtonDefaults.buttonColors(
                                containerColor = PicoTheme.colorScheme.interaction,
                                contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "Part ${part.shortLabel} (${part.id})" },
                    ) {
                        Text(part.shortLabel, maxLines = 1)
                    }
                }
                if (rowParts.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        // Guided Spatial Tour CTA
        Button(
            onClick = onToggleTour,
            size = ButtonDefaults.Regular,
            colors = if (state.tourActive) {
                ButtonDefaults.buttonColors(
                    containerColor = PicoTheme.colorScheme.interaction,
                    contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                )
            } else {
                ButtonDefaults.buttonColors()
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Toggle AI Guided Spatial Tour" },
        ) {
            Text(
                text = if (state.tourActive) "Stop Guided Tour (Step ${state.tourStepIndex + 1})" else "Start 3D Guided Tour (${state.module.liveRateLabel}: ${state.simulationRate.roundToInt()} ${state.module.rateUnit})",
                maxLines = 1,
            )
        }
    }
}

@Composable
fun AtlasAiTutorPanel(
    state: AtlasUiState,
    lesson: TutorLessonResponse,
    providerBadge: String,
    onSelectBackend: (TutorBackend) -> Unit,
    onSelectLevel: (StudyLevel) -> Unit,
    onAskDeepDive: () -> Unit,
    onAskFailureMode: () -> Unit,
    onStartSpatialQuiz: () -> Unit,
) {
    val activePart = AtlasCatalog.findPart(state.module, state.selectedPartId)
    val quizPillColor = when (state.quizState) {
        QuizFeedbackState.CORRECT -> PicoTheme.colorScheme.interaction
        QuizFeedbackState.WRONG -> PicoTheme.colorScheme.error
        QuizFeedbackState.ASKING -> PicoTheme.colorScheme.alert
        QuizFeedbackState.IDLE -> PicoTheme.colorScheme.interaction
    }
    val quizPillText = when (state.quizState) {
        QuizFeedbackState.IDLE -> "TUTOR READY"
        QuizFeedbackState.ASKING -> "TAP 3D PART"
        QuizFeedbackState.CORRECT -> "SCORE ${state.quizCorrect}/${state.quizTotal}"
        QuizFeedbackState.WRONG -> "TRY AGAIN"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, PanelShape)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        // Header + Quiz Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "Spatial AI Tutor",
                    style = PicoTheme.typography.titleLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$providerBadge · ${state.level.label}",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    modifier = Modifier.semantics {
                        contentDescription = "TutorProvider $providerBadge Level ${state.level.label}"
                    },
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(quizPillColor)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
                Text(
                    text = quizPillText,
                    style = PicoTheme.typography.labelLarge,
                    color = PicoTheme.colorScheme.labelPrimaryLight,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // Switchable Live Frontier AI Engine (Gemini 3.5 <-> NVIDIA Nemotron NIM)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TutorBackend.entries.forEach { b ->
                val selected = b == state.backend
                Button(
                    onClick = { onSelectBackend(b) },
                    size = ButtonDefaults.Regular,
                    colors = if (selected) {
                        ButtonDefaults.buttonColors(
                            containerColor = PicoTheme.colorScheme.interaction,
                            contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Tutor Backend ${b.shortLabel}" },
                ) { Text(b.shortLabel, maxLines = 1) }
            }
        }

        // Study Depth Selector (Student / University / Expert)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudyLevel.entries.forEach { lvl ->
                val selected = lvl == state.level
                Button(
                    onClick = { onSelectLevel(lvl) },
                    size = ButtonDefaults.Regular,
                    colors = if (selected) {
                        ButtonDefaults.buttonColors(
                            containerColor = PicoTheme.colorScheme.interaction,
                            contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Study Level ${lvl.label}" },
                ) { Text(lvl.label, maxLines = 1) }
            }
        }

        // Selected Component Telemetry Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ChipShape)
                .background(PicoTheme.colorScheme.fillSecondary)
                .border(1.dp, PicoTheme.colorScheme.dividerLine, ChipShape)
                .semantics(mergeDescendants = true) {
                    contentDescription = "SelectedPart ${activePart.name} ${activePart.keyMetric}"
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = activePart.name,
                style = PicoTheme.typography.labelLarge,
                color = PicoTheme.colorScheme.interaction,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = activePart.keyMetric,
                style = PicoTheme.typography.labelMedium,
                color = PicoTheme.colorScheme.labelPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }

        // 3 Live AI Action Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onAskDeepDive,
                enabled = !state.isAiThinking,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PicoTheme.colorScheme.interaction,
                    contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                ),
                modifier = Modifier
                    .weight(1.1f)
                    .semantics { contentDescription = "Ask AI Tutor Deep Dive" },
            ) { Text(if (state.isAiThinking) "Thinking..." else "Ask AI Tutor", maxLines = 1) }
            Button(
                onClick = onAskFailureMode,
                enabled = !state.isAiThinking,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1.0f)
                    .semantics { contentDescription = "Analyze Failure Mode" },
            ) { Text("Failure Lab", maxLines = 1) }
            Button(
                onClick = onStartSpatialQuiz,
                enabled = !state.isAiThinking,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(0.9f)
                    .semantics { contentDescription = "Start Spatial 3D Quiz" },
            ) { Text("3D Quiz", maxLines = 1) }
        }

        // Active Spatial 3D Quiz Card (when active!)
        state.activeQuiz?.let { quiz ->
            val borderCol = when (state.quizState) {
                QuizFeedbackState.CORRECT -> PicoTheme.colorScheme.interaction
                QuizFeedbackState.WRONG -> PicoTheme.colorScheme.error
                else -> PicoTheme.colorScheme.alert
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(PicoTheme.colorScheme.fillSecondary)
                    .border(1.5.dp, borderCol, CardShape)
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "3D SPATIAL QUIZ (${quiz.sourceLabel})",
                    style = PicoTheme.typography.labelMedium,
                    color = borderCol,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = quiz.question,
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
                if (state.lastQuizFeedback.isNotBlank()) {
                    Text(
                        text = state.lastQuizFeedback,
                        style = PicoTheme.typography.bodySmall,
                        color = borderCol,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Live AI Lesson Content Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(PicoTheme.colorScheme.fillSecondary)
                .border(1.dp, PicoTheme.colorScheme.dividerLine, CardShape)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = lesson.headline,
                    style = PicoTheme.typography.titleSmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    text = if (lesson.isLiveAi) "LIVE AI" else "GUIDE",
                    style = PicoTheme.typography.bodyTiny,
                    color = PicoTheme.colorScheme.interaction,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = lesson.explanation,
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            Text(
                text = "Failure / Clinical Case: ${lesson.failureScenario}",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
            Text(
                text = "3D Tip: ${lesson.inspectionTip}",
                style = PicoTheme.typography.bodyTiny,
                color = PicoTheme.colorScheme.interaction,
            )
        }

        // Key Specs Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            lesson.keyFacts.take(2).forEach { (k, v) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CardShape)
                        .background(PicoTheme.colorScheme.fillSecondary)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(v, style = PicoTheme.typography.labelLarge, color = PicoTheme.colorScheme.labelPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(k, style = PicoTheme.typography.bodyTiny, color = PicoTheme.colorScheme.labelSecondary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ModuleButton(
    module: AtlasModule,
    selected: Boolean,
    modifier: Modifier,
    onSelect: (AtlasModule) -> Unit,
) {
    Button(
        onClick = { onSelect(module) },
        size = ButtonDefaults.Regular,
        colors = if (selected) {
            ButtonDefaults.buttonColors(
                containerColor = PicoTheme.colorScheme.interaction,
                contentColor = PicoTheme.colorScheme.labelPrimaryLight,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        modifier = modifier.semantics { contentDescription = "Module ${module.title}" },
    ) {
        Text(module.title, maxLines = 1)
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = PicoTheme.typography.labelLarge,
        color = PicoTheme.colorScheme.labelSecondary,
        fontWeight = FontWeight.SemiBold,
    )
}
