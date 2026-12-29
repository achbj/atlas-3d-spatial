package com.achbj.atlas3d.ai

import android.util.Log
import com.achbj.atlas3d.BuildConfig
import com.achbj.atlas3d.model.AssemblyPartSpec
import com.achbj.atlas3d.model.AtlasCatalog
import com.achbj.atlas3d.model.AtlasModule
import com.achbj.atlas3d.model.SpatialQuizQuestion
import com.achbj.atlas3d.model.StudyLevel
import com.achbj.atlas3d.model.TutorBackend
import com.achbj.atlas3d.model.TutorLessonResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "AtlasAiTutor"

/**
 * Dual-Frontier Live AI Spatial Tutor & 3D Quiz Generator:
 *   1. Gemini 3.5 Flash-Lite / 3.1 Flash-Lite (Live Cloud via GEMINI_API_KEY)
 *   2. NVIDIA Nemotron-3.5 Super VL 120B / Nemotron-3 Nano Omni 30B (Live NVIDIA NIM via NVIDIA_API_KEY)
 *
 * Tailors explanations, clinical/engineering failure modes, and interactive "Tap the 3D Part"
 * mastery quizzes dynamically to the active 3D assembly, tapped component, and student level.
 */
object FrontierAiTutor {

    private val GEMINI_CASCADE = listOf(
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite",
        "gemini-3.1-flash-lite" to "Gemini 3.1 Flash-Lite",
        "gemini-3.5-flash" to "Gemini 3.5 Flash",
    )

    private val NVIDIA_NIM_CASCADE = listOf(
        "nvidia/nemotron-3.5-super-vl-120b-a12b" to "NVIDIA Nemotron-3.5 Super",
        "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning" to "NVIDIA Nemotron-3 Omni",
        "nvidia/nemotron-3.5-lightning-30b-a3b" to "NVIDIA Nemotron-3.5",
    )

    fun activeBadge(backend: TutorBackend): String = when (backend) {
        TutorBackend.GEMINI_LIVE ->
            if (BuildConfig.GEMINI_API_KEY.isNotBlank()) "Gemini 3.5 Flash-Lite (Live)" else "Offline Atlas Guide"
        TutorBackend.NVIDIA_NIM ->
            if (BuildConfig.NVIDIA_API_KEY.isNotBlank()) "NVIDIA Nemotron NIM (Live)" else "Offline Atlas Guide"
    }

    fun offlinePartLesson(module: AtlasModule, part: AssemblyPartSpec, level: StudyLevel): TutorLessonResponse =
        TutorLessonResponse(
            sourceLabel = activeBadge(TutorBackend.GEMINI_LIVE),
            partId = part.id,
            headline = part.name,
            explanation = part.summary,
            failureScenario = part.failureMode,
            inspectionTip = "Drag the Explode slider or toggle X-Ray Shell to inspect ${part.shortLabel} in 3D space.",
            keyFacts = listOf(
                "Subsystem" to part.roleTag,
                "Operating Spec" to part.keyMetric,
                "Level" to level.label,
            ),
            isLiveAi = false,
        )

    suspend fun explainPartLive(
        module: AtlasModule,
        part: AssemblyPartSpec,
        level: StudyLevel,
        backend: TutorBackend,
        focusFailureMode: Boolean = false,
    ): TutorLessonResponse = withContext(Dispatchers.IO) {
        val fallback = offlinePartLesson(module, part, level).copy(sourceLabel = "Offline Atlas Reference")
        val focusClause = if (focusFailureMode) {
            "Focus deeply on a real-world engineering failure mode or clinical pathology involving this exact part and how engineers/doctors diagnose it."
        } else {
            "Explain how this component interacts physically with its neighboring components inside the 3D assembly."
        }

        val prompt = """
You are an interactive 3D Spatial AI Tutor inside Atlas 3D on PICO OS 6 Mixed Reality.
Assembly: ${module.title} (${module.domain})
Selected 3D Component: ${part.name} (id=${part.id}, role=${part.roleTag}, spec=${part.keyMetric})
Student Level: ${level.label}
Task: $focusClause

Return ONLY strict valid JSON:
{
  "headline": "Crisp <=6 word title",
  "explanation": "2 clear, vivid sentences tailored to ${level.label} level referencing real physics/biology",
  "failureScenario": "1 sharp sentence describing a real-world failure or pathology",
  "inspectionTip": "1 short 3D spatial tip telling the user what to look at on this floating 3D part",
  "fact1Label": "Short label",
  "fact1Value": "Short value",
  "fact2Label": "Short label",
  "fact2Value": "Short value"
}
        """.trimIndent()

        val rawPair = invokeBackendJson(backend, prompt)
        if (rawPair != null) {
            val (raw, provider) = rawPair
            parseLessonJson(raw, part, provider)?.let { parsed ->
                Log.i(TAG, "Live $provider explained ${module.id}/${part.id} (${level.label}): ${parsed.headline}")
                return@withContext parsed
            }
        }
        fallback
    }

    suspend fun generateSpatialQuizLive(
        module: AtlasModule,
        level: StudyLevel,
        backend: TutorBackend,
        excludePartId: String? = null,
    ): SpatialQuizQuestion = withContext(Dispatchers.IO) {
        val parts = AtlasCatalog.partsFor(module)
        val fallbackPart = parts.firstOrNull { it.id != excludePartId } ?: parts.first()
        val fallbackQuiz = SpatialQuizQuestion(
            id = "quiz_${System.currentTimeMillis()}",
            sourceLabel = "Atlas Reference Quiz",
            question = "Which 3D component handles '${fallbackPart.roleTag}' (${fallbackPart.keyMetric})? Tap it in 3D space!",
            targetPartId = fallbackPart.id,
            hint = fallbackPart.summary.take(90),
            explanation = fallbackPart.summary,
            isLiveAi = false,
        )

        val partsMenu = parts.joinToString("\n") { "  - id=\"${it.id}\" | ${it.name} (${it.roleTag}, ${it.keyMetric})" }
        val prompt = """
You are creating an interactive 3D Spatial Mastery Quiz inside Atlas 3D on PICO OS 6.
Assembly: ${module.title} (${module.domain}) | Level: ${level.label}
Available clickable 3D parts:
$partsMenu

Create ONE compelling real-world diagnostic or engineering challenge where the student must identify and TAP ONE exact part from the list above (avoid repeating id="$excludePartId" if possible). Do NOT put the part's exact name in the question!

Return ONLY strict valid JSON:
{
  "question": "1 crisp clinical/engineering scenario question asking the user to tap the responsible 3D part",
  "targetPartId": "exact_id_from_list_above",
  "hint": "1 short visual/functional clue without naming it directly",
  "explanation": "1 concise sentence confirming why this part is the answer"
}
        """.trimIndent()

        val rawPair = invokeBackendJson(backend, prompt)
        if (rawPair != null) {
            val (raw, provider) = rawPair
            parseQuizJson(raw, parts, provider)?.let { parsed ->
                Log.i(TAG, "Live $provider generated 3D quiz for ${module.id} -> target=${parsed.targetPartId}")
                return@withContext parsed
            }
        }
        fallbackQuiz
    }

    private fun invokeBackendJson(backend: TutorBackend, prompt: String): Pair<String, String>? =
        when (backend) {
            TutorBackend.GEMINI_LIVE -> {
                val key = BuildConfig.GEMINI_API_KEY.trim()
                if (key.isEmpty()) null else callGeminiCascade(key, prompt)
            }
            TutorBackend.NVIDIA_NIM -> {
                val key = BuildConfig.NVIDIA_API_KEY.trim()
                if (key.isEmpty()) null else callNvidiaNimCascade(key, prompt)
            }
        }

    private fun callGeminiCascade(apiKey: String, prompt: String): Pair<String, String>? {
        val payload = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("temperature", 0.4))
            .toString()
            .toByteArray(Charsets.UTF_8)

        for ((modelId, label) in GEMINI_CASCADE) {
            val attempts = if (modelId == "gemini-3.5-flash-lite") 2 else 1
            repeat(attempts) { attempt ->
                try {
                    val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 8000
                        readTimeout = 16000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                    }
                    conn.outputStream.use { it.write(payload) }
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
                        Log.w(TAG, "Gemini [$modelId] try ${attempt + 1} HTTP $code: ${err.take(150)}")
                        if (code == 503 && attempt + 1 < attempts) Thread.sleep(650L)
                        return@repeat
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val text = JSONObject(body)
                        .optJSONArray("candidates")?.optJSONObject(0)
                        ?.optJSONObject("content")?.optJSONArray("parts")
                        ?.optJSONObject(0)?.optString("text")
                    if (!text.isNullOrBlank()) {
                        Log.i(TAG, "Gemini [$modelId] HTTP 200 (${text.length} chars)")
                        return text to label
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Gemini [$modelId] exception: ${e.message}")
                }
            }
        }
        return null
    }

    private fun callNvidiaNimCascade(apiKey: String, prompt: String): Pair<String, String>? {
        for ((modelId, label) in NVIDIA_NIM_CASCADE) {
            try {
                val payload = JSONObject()
                    .put("model", modelId)
                    .put("temperature", 0.3)
                    .put("max_tokens", 1024)
                    .put("chat_template_kwargs", JSONObject().put("enable_thinking", false))
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                    .toString()
                    .toByteArray(Charsets.UTF_8)

                val conn = (URL("https://integrate.api.nvidia.com/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $apiKey")
                }
                conn.outputStream.use { it.write(payload) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
                    Log.w(TAG, "NVIDIA NIM [$modelId] HTTP $code: ${err.take(150)}")
                    continue
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val msg = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                val text = msg?.optString("content")?.takeIf { it.contains("{") }
                    ?: msg?.optString("reasoning_content")?.takeIf { it.contains("{") }
                if (!text.isNullOrBlank()) {
                    Log.i(TAG, "NVIDIA NIM [$modelId] HTTP 200 (${text.length} chars)")
                    return text to label
                }
            } catch (e: Exception) {
                Log.w(TAG, "NVIDIA NIM [$modelId] exception: ${e.message}")
            }
        }
        return null
    }

    private fun parseLessonJson(raw: String, part: AssemblyPartSpec, provider: String): TutorLessonResponse? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val obj = JSONObject(raw.substring(start, end + 1))
        val headline = obj.optString("headline").takeIf { it.isNotBlank() } ?: part.name
        val explanation = obj.optString("explanation").takeIf { it.isNotBlank() } ?: return null
        val failure = obj.optString("failureScenario").takeIf { it.isNotBlank() } ?: part.failureMode
        val tip = obj.optString("inspectionTip").takeIf { it.isNotBlank() } ?: "Inspect ${part.shortLabel} from all angles in exploded view."
        val f1l = obj.optString("fact1Label").ifBlank { "Role" }
        val f1v = obj.optString("fact1Value").ifBlank { part.roleTag }
        val f2l = obj.optString("fact2Label").ifBlank { "Spec" }
        val f2v = obj.optString("fact2Value").ifBlank { part.keyMetric }

        return TutorLessonResponse(
            sourceLabel = "$provider (Live)",
            partId = part.id,
            headline = headline,
            explanation = explanation,
            failureScenario = failure,
            inspectionTip = tip,
            keyFacts = listOf(f1l to f1v, f2l to f2v),
            isLiveAi = true,
        )
    }

    private fun parseQuizJson(raw: String, parts: List<AssemblyPartSpec>, provider: String): SpatialQuizQuestion? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val obj = JSONObject(raw.substring(start, end + 1))
        val targetId = obj.optString("targetPartId").trim()
        val matched = parts.firstOrNull { it.id.equals(targetId, ignoreCase = true) } ?: return null
        val q = obj.optString("question").takeIf { it.isNotBlank() } ?: return null
        val hint = obj.optString("hint").takeIf { it.isNotBlank() } ?: matched.roleTag
        val exp = obj.optString("explanation").takeIf { it.isNotBlank() } ?: matched.summary

        return SpatialQuizQuestion(
            id = "quiz_${System.currentTimeMillis()}",
            sourceLabel = "$provider (Live)",
            question = q,
            targetPartId = matched.id,
            hint = hint,
            explanation = exp,
            isLiveAi = true,
        )
    }
}
