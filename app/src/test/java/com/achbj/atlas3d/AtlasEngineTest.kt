package com.achbj.atlas3d

import com.achbj.atlas3d.engine.AtlasAssemblyEngine
import com.achbj.atlas3d.model.AtlasCatalog
import com.achbj.atlas3d.model.AtlasModule
import com.achbj.atlas3d.model.AtlasUiState
import com.achbj.atlas3d.model.QuizFeedbackState
import com.achbj.atlas3d.model.SpatialQuizQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtlasEngineTest {

    @Test
    fun allFourModulesHaveDistinctExplodablePartsAndSafeEntityNames() {
        val totalParts = AtlasModule.entries.sumOf { mod ->
            val parts = AtlasCatalog.partsFor(mod)
            assertTrue("${mod.title} must have >= 5 parts", parts.size >= 5)
            assertTrue("Entity names must never contain hyphens", parts.none { it.id.contains('-') })
            parts.size
        }
        assertEquals(23, totalParts)
    }

    @Test
    fun explodedDisassemblySeparatesJetEngineSubsystemsAlongXAndHidesShellInXRay() {
        val fan = AtlasCatalog.findPart(AtlasModule.JET_TURBOFAN, "jet_fan_rotor")
        val nozzle = AtlasCatalog.findPart(AtlasModule.JET_TURBOFAN, "jet_nozzle")
        val cowling = AtlasCatalog.findPart(AtlasModule.JET_TURBOFAN, "jet_cowling")

        val assembled = AtlasUiState(module = AtlasModule.JET_TURBOFAN, explodePct = 0, xRayShell = false)
        val exploded = assembled.copy(explodePct = 100, xRayShell = true)

        val fanExp = AtlasAssemblyEngine.computePartPose(fan, exploded, 1.0f)
        val nozExp = AtlasAssemblyEngine.computePartPose(nozzle, exploded, 1.0f)
        val cowlExp = AtlasAssemblyEngine.computePartPose(cowling, exploded, 1.0f)

        assertTrue("Exploded fan (${fanExp.x}) must separate far left of nozzle (${nozExp.x})", nozExp.x - fanExp.x > 0.85f)
        assertTrue("X-Ray shell mode must hide outer cowling", cowlExp.hidden)
        assertFalse("Internal fan rotor must remain visible in X-Ray mode", fanExp.hidden)
    }

    @Test
    fun biomechanicalHeartbeatProducesSystolicPulseAboveRestingScale() {
        val bpm = 72f
        val period = 60f / bpm
        val restScale = AtlasAssemblyEngine.computeHeartbeatScale(0.0f, bpm, 1f)
        val peakScale = AtlasAssemblyEngine.computeHeartbeatScale(period * 0.24f, bpm, 1f)
        assertTrue("Systole peak ($peakScale) must exceed diastole rest ($restScale)", peakScale > restScale + 0.05f)
    }

    @Test
    fun spatial3DQuizEvaluatesPartTapAndTracksMasteryStreak() {
        val q = SpatialQuizQuestion(
            id = "q1",
            sourceLabel = "Gemini 3.5 Flash-Lite (Live)",
            question = "Which chamber pumps oxygenated blood to the entire body?",
            targetPartId = "heart_left_ventricle",
            hint = "Thickest muscular wall",
            explanation = "The left ventricle drives 120 mmHg systemic flow.",
            isLiveAi = true,
        )
        val asking = AtlasUiState(
            module = AtlasModule.HUMAN_HEART,
            activeQuiz = q,
            quizState = QuizFeedbackState.ASKING,
            exploredParts = emptySet(),
        )
        val wrong = AtlasAssemblyEngine.evaluateQuizAnswer(asking, "heart_atria")
        assertEquals(QuizFeedbackState.WRONG, wrong.quizState)
        assertEquals(0, wrong.quizStreak)

        val retry = wrong.copy(quizState = QuizFeedbackState.ASKING)
        val right = AtlasAssemblyEngine.evaluateQuizAnswer(retry, "heart_left_ventricle")
        assertEquals(QuizFeedbackState.CORRECT, right.quizState)
        assertEquals(1, right.quizCorrect)
        assertEquals(1, right.quizStreak)
        assertTrue("Explored mastery % should increase", AtlasAssemblyEngine.masteryProgressPct(right) >= 33)
    }
}
