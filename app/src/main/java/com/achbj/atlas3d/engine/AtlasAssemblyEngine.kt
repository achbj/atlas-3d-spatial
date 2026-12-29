package com.achbj.atlas3d.engine

import com.achbj.atlas3d.model.AssemblyPartSpec
import com.achbj.atlas3d.model.AtlasCatalog
import com.achbj.atlas3d.model.AtlasModule
import com.achbj.atlas3d.model.AtlasUiState
import com.achbj.atlas3d.model.QuizFeedbackState
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class PartPose3D(
    val partId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val rollDeg: Float,
    val scale: Float,
    val hidden: Boolean,
)

/**
 * Pure deterministic kinematics, biomechanical heartbeat, exploded-view interpolation,
 * and spatial 3D mastery quiz state engine for Atlas 3D.
 */
object AtlasAssemblyEngine {

    /**
     * Smooth cubic ease-out explode factor from 0..100%.
     */
    fun easedExplode(explodePct: Int): Float {
        val t = (explodePct / 100f).coerceIn(0f, 1f)
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    /**
     * Biologically inspired double-peak Lub-Dub ventricular / atrial contraction scale.
     * Phase 1 (Ventricles) contracts sharply after Phase 2 (Atria) priming kick.
     */
    fun computeHeartbeatScale(timeSec: Float, bpm: Float, phaseType: Float): Float {
        if (phaseType <= 0.1f) return 1f
        val period = 60f / bpm.coerceIn(45f, 160f)
        val u = ((timeSec % period) + period) % period / period // 0..1 cardiac cycle
        return if (phaseType < 1.5f) {
            // Ventricular systole pulse at u ~ 0.24 + smaller elastic recoil at u ~ 0.44
            val p1 = exp(-((u - 0.24f) * (u - 0.24f)) / 0.0028f)
            val p2 = 0.35f * exp(-((u - 0.44f) * (u - 0.44f)) / 0.0045f)
            1.0f + 0.075f * (p1 + p2)
        } else {
            // Atrial kick slightly earlier at u ~ 0.11
            val pA = exp(-((u - 0.11f) * (u - 0.11f)) / 0.0022f)
            1.0f + 0.045f * pA
        }
    }

    /**
     * Computes exact local 3D transform (relative to assembly center) for every part at time `timeSec`.
     */
    fun computePartPose(
        part: AssemblyPartSpec,
        state: AtlasUiState,
        timeSec: Float,
    ): PartPose3D {
        val hidden = state.xRayShell && part.isOuterShell
        val k = easedExplode(state.explodePct)
        val isSelected = part.id == state.selectedPartId
        // Gentle selection pulse outward along Y so the tapped part visually stands out
        val selectLift = if (isSelected) 0.025f + 0.010f * sin(timeSec * 4.2f) else 0f

        val px = part.explodeOffset.first * k
        val py = part.explodeOffset.second * k + selectLift
        val pz = part.explodeOffset.third * k

        // Continuous axial spin for Jet Engine / EV Motor rotating stages
        val roll = if (state.animationActive && part.spinFactor != 0f) {
            val speedScale = (state.simulationRate / 75f).coerceIn(0.2f, 2.5f)
            (timeSec * 170f * part.spinFactor * speedScale) % 360f
        } else {
            0f
        }

        // Biomechanical heartbeat scaling for Human Heart OR subtle data pulse for Transformer AI
        val baseScale = when {
            hidden -> 0.001f
            state.animationActive && state.module == AtlasModule.HUMAN_HEART && part.heartbeatPhase > 0f ->
                computeHeartbeatScale(timeSec, state.simulationRate, part.heartbeatPhase)
            state.animationActive && state.module == AtlasModule.TRANSFORMER_AI -> {
                val wave = sin(timeSec * 3.2f - part.explodeOffset.second * 5f)
                1.0f + 0.022f * wave
            }
            else -> 1.0f
        }
        val finalScale = if (!hidden && isSelected) baseScale * 1.055f else baseScale

        return PartPose3D(
            partId = part.id,
            x = px,
            y = py,
            z = pz,
            rollDeg = roll,
            scale = finalScale,
            hidden = hidden,
        )
    }

    /**
     * Computes exact local position for the glowing selection halo ring tracking the selected part.
     */
    fun computeHaloLocalPos(part: AssemblyPartSpec, state: AtlasUiState, timeSec: Float): Triple<Float, Float, Float> {
        val pose = computePartPose(part, state, timeSec)
        return Triple(
            pose.x + part.haloOffset.first,
            pose.y + part.haloOffset.second,
            pose.z + part.haloOffset.third,
        )
    }

    /**
     * Evaluates a user's 3D part tap when a Spatial Mastery Quiz is active.
     */
    fun evaluateQuizAnswer(state: AtlasUiState, tappedPartId: String): AtlasUiState {
        val quiz = state.activeQuiz ?: return state
        if (state.quizState != QuizFeedbackState.ASKING) return state

        val tappedSpec = AtlasCatalog.findPart(state.module, tappedPartId)
        val correct = tappedPartId == quiz.targetPartId
        return if (correct) {
            state.copy(
                selectedPartId = tappedPartId,
                exploredParts = state.exploredParts + tappedPartId,
                quizState = QuizFeedbackState.CORRECT,
                quizCorrect = state.quizCorrect + 1,
                quizTotal = state.quizTotal + 1,
                quizStreak = state.quizStreak + 1,
                lastQuizFeedback = "Correct! ${tappedSpec.name}: ${quiz.explanation}",
            )
        } else {
            state.copy(
                selectedPartId = tappedPartId,
                exploredParts = state.exploredParts + tappedPartId,
                quizState = QuizFeedbackState.WRONG,
                quizTotal = state.quizTotal + 1,
                quizStreak = 0,
                lastQuizFeedback = "That's ${tappedSpec.shortLabel}. Hint: ${quiz.hint}",
            )
        }
    }

    fun masteryProgressPct(state: AtlasUiState): Int {
        val parts = AtlasCatalog.partsFor(state.module)
        if (parts.isEmpty()) return 0
        val explored = parts.count { it.id in state.exploredParts }
        return ((explored * 100f) / parts.size).toInt().coerceIn(0, 100)
    }
}
