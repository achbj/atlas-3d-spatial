package com.achbj.atlas3d.content

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.achbj.atlas3d.ai.FrontierAiTutor
import com.achbj.atlas3d.engine.AtlasAssemblyEngine
import com.achbj.atlas3d.model.AssemblyPartSpec
import com.achbj.atlas3d.model.AtlasCatalog
import com.achbj.atlas3d.model.AtlasModule
import com.achbj.atlas3d.model.AtlasUiState
import com.achbj.atlas3d.model.QuizFeedbackState
import com.achbj.atlas3d.model.TutorLessonResponse
import com.achbj.atlas3d.ui.AtlasAiTutorPanel
import com.achbj.atlas3d.ui.AtlasExplorerPanel
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.GroundShadowComponent
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ParticleComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.particle.ParticleBlendingMode
import com.pico.spatial.core.ecs.particle.ParticleColorGradient
import com.pico.spatial.core.ecs.particle.ParticleColorMode
import com.pico.spatial.core.ecs.particle.ParticleColorType
import com.pico.spatial.core.ecs.particle.ParticleColorVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleEmissionLocation
import com.pico.spatial.core.ecs.particle.ParticleEmissionSpace
import com.pico.spatial.core.ecs.particle.ParticleEmitterShape
import com.pico.spatial.core.ecs.particle.ParticleEmitterShapeType
import com.pico.spatial.core.ecs.particle.ParticleFloatVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleMaterialType
import com.pico.spatial.core.ecs.particle.ParticleVaryingPropertyType
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Int3
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LocalAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialSoundEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "AtlasStage"
private const val CENTER_X = 0f
private const val CENTER_Y = 1.38f
private const val CENTER_Z = -1.86f

class AtlasAnimDriverComponent(val controller: AtlasSceneController? = null) : Component() {
    override fun clone(): Component = AtlasAnimDriverComponent(controller)
}

/**
 * Native PICO Spatial SDK ECS System smoothly interpolating exploded disassembly,
 * rotating jet fan/compressor/turbine & EV magnet rotors, beating the 3D human heart,
 * and gliding the glowing selection gimbal halo every compositor frame.
 */
class AtlasAnimationSystem : System() {
    override fun update(context: SceneUpdateContext) {
        context.scene
            .queryEntity(EntityQueryCondition.hasComponent(AtlasAnimDriverComponent::class.java))
            .forEach { entity ->
                entity.components[AtlasAnimDriverComponent::class.java]?.controller?.tickFrame(context.deltaTime)
            }
    }
}

class AtlasSceneController {
    var root: Entity? = null
    var assemblyRoot: Entity? = null
    var plinthEntity: Entity? = null
    var haloEntity: Entity? = null
    var primaryFlowEmitter: Entity? = null
    var secondaryFlowEmitter: Entity? = null
    var particleTexture: TextureResource? = null

    val partEntities = java.util.concurrent.ConcurrentHashMap<String, Pair<AssemblyPartSpec, Entity>>()
    private val loadJobs = mutableMapOf<String, Job>()

    @Volatile
    var latestState: AtlasUiState = AtlasUiState()

    @Volatile
    private var switchingModule: Boolean = false

    private var smoothExplodePct: Float = 0f
    private var smoothYawDeg: Float = 30f
    private var simTimeSec: Float = 0f

    fun initialize(scope: CoroutineScope, sceneRoot: Entity, initialState: AtlasUiState) {
        root = sceneRoot
        latestState = initialState
        smoothExplodePct = initialState.explodePct.toFloat()
        smoothYawDeg = initialState.yawDeg

        val asm = Entity().apply {
            setName("atlas_assembly_root")
            applyTransform(this, CENTER_X, CENTER_Y, CENTER_Z, yawDeg = initialState.yawDeg)
            components.set(AtlasAnimDriverComponent(this@AtlasSceneController))
        }
        sceneRoot.addChild(asm)
        assemblyRoot = asm

        try {
            particleTexture = TextureResource("textures/particle_glow.png")
        } catch (e: Exception) {
            Log.w(TAG, "Optional particle glow unavailable: ${e.message}")
        }

        // Studio floating holographic compass plinth right below the 3D assembly
        loadSingle(scope, sceneRoot, "holo_plinth", AtlasCatalog.PLINTH_ASSET) { ent ->
            applyTransform(ent, CENTER_X, 0.78f, CENTER_Z)
            plinthEntity = ent
        }
        // Glowing selection gimbal ring inside assemblyRoot
        loadSingle(scope, asm, "select_halo", AtlasCatalog.HALO_ASSET) { ent ->
            applyTransform(ent, 0f, 0f, 0f)
            haloEntity = ent
        }

        createFlowParticles(asm)
        loadModuleParts(scope, initialState.module)
    }

    fun loadModuleParts(scope: CoroutineScope, module: AtlasModule) {
        loadJobs.remove("module_loader")?.cancel()
        switchingModule = true
        val oldEntities = partEntities.values.map { it.second }.toList()
        partEntities.clear()
        oldEntities.forEach { ent -> ent.destroy(true) }

        val asm = assemblyRoot ?: run {
            switchingModule = false
            return
        }
        val specs = AtlasCatalog.partsFor(module)
        configureParticlesForModule(module)

        loadJobs["module_loader"] = scope.launch {
            try {
                for (spec in specs) {
                    var loaded: Entity? = null
                    try {
                        val ent = Entity.loadSuspend(spec.usdzAsset)
                        loaded = ent
                        ent.setName(spec.id)
                        ent.components.set(InteractableComponent())
                        ent.components.set(HoverEffectComponent())
                        ent.enableShadowsRecursive()
                        val pose = AtlasAssemblyEngine.computePartPose(spec, latestState, simTimeSec)
                        applyPartTransform(ent, pose.x, pose.y, pose.z, pose.rollDeg, pose.scale)
                        asm.addChild(ent)
                        partEntities[spec.id] = spec to ent
                        loaded = null
                    } catch (c: CancellationException) {
                        throw c
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed loading part ${spec.id}", e)
                    } finally {
                        loaded?.destroy(true)
                    }
                }
                Log.i(TAG, "Loaded Atlas 3D module ${module.title}: ${partEntities.size} interactive PBR parts")
            } finally {
                switchingModule = false
            }
        }
    }

    private fun createFlowParticles(asm: Entity) {
        val glow = particleTexture
        val p1 = Entity().apply {
            setName("atlas_flow_primary")
            applyTransform(this, -0.58f, 0f, 0f)
            components[ParticleComponent::class.java] = ParticleComponent().apply {
                isEmitting = true
                isLoop = true
                isMainSimulationEnabled = true
                emitterShape = ParticleEmitterShape(
                    type = ParticleEmitterShapeType.BOX,
                    size = Vector3(0.05f, 0.36f, 0.36f),
                    emissionLocation = ParticleEmissionLocation.VOLUME,
                    vertexCount = Int3(1, 1, 1),
                    emissionSpace = ParticleEmissionSpace.LOCAL,
                    emissionDirection = Vector3(1f, 0f, 0f),
                    radialSpan = 360f,
                    torusInnerRadius = 0f,
                )
                birthRateFull = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, 34f, 34f)
                mainSimulation.apply {
                    startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(0.18f, 0.88f, 1.0f, 0.9f))
                    startSize = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.016f, 0.032f)
                    startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 1.1f, 2.0f)
                    lifetime = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, 0.42f, 0.42f)
                    emitSpreadingAngle = 8f
                    isMotionEnabled = true
                    isColorGradientEnabled = true
                    colorGradient = ParticleColorGradient(
                        colorType = ParticleColorType.LINEAR,
                        startColor = Color4(0.22f, 0.92f, 1.0f, 0.9f),
                        endColor = Color4(0.22f, 0.92f, 1.0f, 0.0f),
                    )
                    material.apply {
                        materialType = ParticleMaterialType.DEFAULT_UNLIT
                        blendingMode = ParticleBlendingMode.ADDITIVE
                        colorMode = ParticleColorMode.MULTIPLY
                        if (glow != null) baseColorMap = glow
                    }
                }
            }
        }
        asm.addChild(p1)
        primaryFlowEmitter = p1

        val p2 = Entity().apply {
            setName("atlas_flow_secondary")
            applyTransform(this, 0.56f, 0f, 0f)
            components[ParticleComponent::class.java] = ParticleComponent().apply {
                isEmitting = true
                isLoop = true
                isMainSimulationEnabled = true
                emitterShape = ParticleEmitterShape(
                    type = ParticleEmitterShapeType.SPHERE,
                    size = Vector3(0.12f, 0.12f, 0.12f),
                    emissionLocation = ParticleEmissionLocation.VOLUME,
                    vertexCount = Int3(1, 1, 1),
                    emissionSpace = ParticleEmissionSpace.LOCAL,
                    emissionDirection = Vector3(1f, 0f, 0f),
                    radialSpan = 360f,
                    torusInnerRadius = 0f,
                )
                birthRateFull = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, 44f, 44f)
                mainSimulation.apply {
                    startColor = ParticleColorVaryingProperty(
                        ParticleVaryingPropertyType.RANDOM,
                        Color4(1.0f, 0.42f, 0.08f, 1f),
                        Color4(1.0f, 0.80f, 0.18f, 1f),
                    )
                    startSize = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.020f, 0.042f)
                    startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 1.4f, 2.4f)
                    lifetime = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, 0.36f, 0.36f)
                    emitSpreadingAngle = 14f
                    isMotionEnabled = true
                    isColorGradientEnabled = true
                    colorGradient = ParticleColorGradient(
                        colorType = ParticleColorType.LINEAR,
                        startColor = Color4(1.0f, 0.65f, 0.15f, 1.0f),
                        endColor = Color4(1.0f, 0.25f, 0.05f, 0.0f),
                    )
                    material.apply {
                        materialType = ParticleMaterialType.DEFAULT_UNLIT
                        blendingMode = ParticleBlendingMode.ADDITIVE
                        colorMode = ParticleColorMode.MULTIPLY
                        if (glow != null) baseColorMap = glow
                    }
                }
            }
        }
        asm.addChild(p2)
        secondaryFlowEmitter = p2
    }

    private fun configureParticlesForModule(module: AtlasModule) {
        val p1 = primaryFlowEmitter
        val p2 = secondaryFlowEmitter
        val pc1 = p1?.components?.get(ParticleComponent::class.java)
        val pc2 = p2?.components?.get(ParticleComponent::class.java)
        if (p1 == null || p2 == null || pc1 == null || pc2 == null) return
        pc1.isEmitting = false
        pc2.isEmitting = false

        when (module) {
            AtlasModule.JET_TURBOFAN -> {
                applyTransform(p1, -0.62f, 0f, 0f)
                pc1.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.BOX, Vector3(0.05f, 0.38f, 0.38f), ParticleEmissionLocation.VOLUME, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(1f, 0f, 0f), 360f, 0f)
                pc1.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(0.18f, 0.88f, 1.0f, 0.9f))
                pc1.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 1.2f, 2.0f)

                applyTransform(p2, 0.56f, 0f, 0f)
                pc2.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.SPHERE, Vector3(0.12f, 0.12f, 0.12f), ParticleEmissionLocation.VOLUME, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(1f, 0f, 0f), 360f, 0f)
                pc2.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.RANDOM, Color4(1.0f, 0.40f, 0.08f, 1f), Color4(1.0f, 0.82f, 0.20f, 1f))
                pc2.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 1.4f, 2.4f)
            }
            AtlasModule.HUMAN_HEART -> {
                // Deoxygenated royal-blue venous particles entering Superior Vena Cava -> Right Atrium
                applyTransform(p1, -0.13f, 0.36f, 0.02f)
                pc1.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.SPHERE, Vector3(0.06f, 0.06f, 0.06f), ParticleEmissionLocation.VOLUME, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(0f, -1f, 0f), 360f, 0f)
                pc1.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(0.20f, 0.54f, 1.0f, 0.95f))
                pc1.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.5f, 0.9f)

                // Oxygenated scarlet arterial pulse surging up out of the Aortic Arch!
                applyTransform(p2, 0.01f, 0.32f, -0.01f)
                pc2.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.SPHERE, Vector3(0.07f, 0.07f, 0.07f), ParticleEmissionLocation.VOLUME, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(0f, 1f, 0f), 360f, 0f)
                pc2.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.RANDOM, Color4(1.0f, 0.16f, 0.22f, 1f), Color4(1.0f, 0.42f, 0.38f, 1f))
                pc2.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.55f, 1.0f)
            }
            AtlasModule.EV_MOTOR -> {
                // Cyan & gold electromagnetic flux shimmering radially around copper stator coils
                applyTransform(p1, 0f, 0f, 0f)
                pc1.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.TORUS, Vector3(0.22f, 0.22f, 0.22f), ParticleEmissionLocation.SURFACE, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(0f, 1f, 0f), 360f, 0.04f)
                pc1.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(0.16f, 0.92f, 1.0f, 0.9f))
                pc1.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.35f, 0.75f)

                applyTransform(p2, 0.36f, 0f, 0f)
                pc2.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.SPHERE, Vector3(0.08f, 0.08f, 0.08f), ParticleEmissionLocation.SURFACE, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(1f, 0f, 0f), 360f, 0f)
                pc2.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(0.98f, 0.76f, 0.24f, 0.9f))
                pc2.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.4f, 0.8f)
            }
            AtlasModule.TRANSFORMER_AI -> {
                // Rising token embeddings (cyan) -> glowing attention/softmax logits (violet-gold)!
                applyTransform(p1, 0f, -0.26f, 0f)
                pc1.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.BOX, Vector3(0.55f, 0.04f, 0.35f), ParticleEmissionLocation.VOLUME, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(0f, 1f, 0f), 360f, 0f)
                pc1.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(0.20f, 0.90f, 1.0f, 0.95f))
                pc1.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.65f, 1.25f)

                applyTransform(p2, 0f, 0.42f, 0f)
                pc2.emitterShape = ParticleEmitterShape(ParticleEmitterShapeType.BOX, Vector3(0.45f, 0.05f, 0.22f), ParticleEmissionLocation.VOLUME, Int3(1, 1, 1), ParticleEmissionSpace.LOCAL, Vector3(0f, 1f, 0f), 360f, 0f)
                pc2.mainSimulation.startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.RANDOM, Color4(0.76f, 0.44f, 1.0f, 1f), Color4(1.0f, 0.78f, 0.22f, 1f))
                pc2.mainSimulation.startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, 0.4f, 0.9f)
            }
        }
    }

    fun tickFrame(deltaTimeSec: Float) {
        val dt = if (deltaTimeSec.isFinite() && deltaTimeSec > 0.001f) deltaTimeSec.coerceAtMost(0.04f) else 1f / 60f
        simTimeSec += dt
        val st = latestState

        // Smooth interpolation of explode % and 3D turntable yaw
        val lerpK = (dt * 7.5f).coerceIn(0.05f, 0.45f)
        smoothExplodePct += (st.explodePct - smoothExplodePct) * lerpK
        val targetYaw = st.yawDeg + if (st.animationActive && !st.tourActive) (simTimeSec * 4.5f) else 0f
        smoothYawDeg += (targetYaw - smoothYawDeg) * lerpK

        assemblyRoot?.let { asm ->
            val bobY = if (st.animationActive) 0.012f * kotlin.math.sin(simTimeSec * 1.6f) else 0f
            val asmScale = 1.0f - (smoothExplodePct / 100f) * 0.14f
            applyTransform(asm, CENTER_X, CENTER_Y + bobY, CENTER_Z, yawDeg = smoothYawDeg)
            asm.components[TransformComponent::class.java]?.setScaleVector(Vector3(asmScale, asmScale, asmScale))
        }

        if (switchingModule) return
        val interpState = st.copy(explodePct = smoothExplodePct.toInt())
        partEntities.values.forEach { (spec, ent) ->
            val pose = AtlasAssemblyEngine.computePartPose(spec, interpState, simTimeSec)
            applyPartTransform(ent, pose.x, pose.y, pose.z, pose.rollDeg, pose.scale)
        }

        // Track selected part smoothly with the glowing gimbal ring
        val activeSpec = AtlasCatalog.findPart(st.module, st.selectedPartId)
        haloEntity?.let { halo ->
            val (hx, hy, hz) = AtlasAssemblyEngine.computeHaloLocalPos(activeSpec, interpState, simTimeSec)
            val pulse = 0.94f + 0.08f * kotlin.math.sin(simTimeSec * 4.5f)
            val tf = halo.components[TransformComponent::class.java] ?: TransformComponent().also { halo.components.set(it) }
            tf.setPosition(Vector3(hx, hy, hz))
            tf.setEulerAngles(EulerAngles(0f, (simTimeSec * 55f) % 360f, 0f))
            tf.setScaleVector(Vector3(pulse, pulse, pulse))
        }

        // Pause particles when animation is paused
        primaryFlowEmitter?.components?.get(ParticleComponent::class.java)?.isEmitting = st.animationActive
        secondaryFlowEmitter?.components?.get(ParticleComponent::class.java)?.isEmitting = st.animationActive
    }

    fun partIdForHit(hit: Entity?): String? {
        var cursor = hit
        while (cursor != null) {
            for ((id, pair) in partEntities) {
                if (cursor.id == pair.second.id) return id
            }
            cursor = cursor.getParent()
        }
        return null
    }

    private fun loadSingle(scope: CoroutineScope, parent: Entity, name: String, uri: String, onDone: (Entity) -> Unit) {
        loadJobs[name] = scope.launch {
            var loaded: Entity? = null
            try {
                val ent = Entity.loadSuspend(uri)
                loaded = ent
                ent.setName(name)
                ent.enableShadowsRecursive()
                parent.addChild(ent)
                loaded = null
                onDone(ent)
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                Log.e(TAG, "Failed loading $name", e)
            } finally {
                loaded?.destroy(true)
            }
        }
    }

    fun close() {
        loadJobs.values.forEach { it.cancel() }
        loadJobs.clear()
        partEntities.values.forEach { (_, e) -> e.destroy(true) }
        partEntities.clear()
        secondaryFlowEmitter?.destroy(true); secondaryFlowEmitter = null
        primaryFlowEmitter?.destroy(true); primaryFlowEmitter = null
        haloEntity?.destroy(true); haloEntity = null
        plinthEntity?.destroy(true); plinthEntity = null
        assemblyRoot?.destroy(true); assemblyRoot = null
        root?.destroy(true); root = null
    }
}

private fun Entity.enableShadowsRecursive() {
    components.set(GroundShadowComponent(castsShadowEnabled = true, receivesShadowEnabled = true))
    getChildren().forEach { it.enableShadowsRecursive() }
}

private fun applyTransform(entity: Entity, x: Float, y: Float, z: Float, yawDeg: Float = 0f) {
    val tf = entity.components[TransformComponent::class.java]
        ?: TransformComponent().also { entity.components.set(it) }
    tf.setPosition(Vector3(x, y, z))
    tf.setEulerAngles(EulerAngles(0f, yawDeg, 0f))
}

private fun applyPartTransform(entity: Entity, x: Float, y: Float, z: Float, axialSpinXDeg: Float, scale: Float) {
    val tf = entity.components[TransformComponent::class.java]
        ?: TransformComponent().also { entity.components.set(it) }
    tf.setPosition(Vector3(x, y, z))
    tf.setEulerAngles(EulerAngles(axialSpinXDeg, 0f, 0f))
    tf.setScaleVector(Vector3(scale, scale, scale))
}

@Composable
fun HomeStage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioPlayer = LocalAudioEffectPlayer.current
    val controller = remember { AtlasSceneController() }

    var uiState by remember { mutableStateOf(AtlasUiState()) }
    var lesson by remember {
        mutableStateOf(
            FrontierAiTutor.offlinePartLesson(
                uiState.module,
                AtlasCatalog.findPart(uiState.module, uiState.selectedPartId),
                uiState.level,
            ),
        )
    }

    fun updateState(next: AtlasUiState) {
        uiState = next
        controller.latestState = next
    }

    fun handleSelectPart(partId: String) {
        if (uiState.quizState == QuizFeedbackState.ASKING && uiState.activeQuiz != null) {
            val evaluated = AtlasAssemblyEngine.evaluateQuizAnswer(uiState, partId)
            updateState(evaluated)
            audioPlayer.playSystem(
                if (evaluated.quizState == QuizFeedbackState.CORRECT) SpatialSoundEffect.StateSuccess else SpatialSoundEffect.StateOff,
            )
            val part = AtlasCatalog.findPart(evaluated.module, partId)
            lesson = FrontierAiTutor.offlinePartLesson(evaluated.module, part, evaluated.level)
            Log.i(TAG, "Spatial Quiz tap=$partId -> ${evaluated.quizState} (score=${evaluated.quizCorrect}/${evaluated.quizTotal})")
            return
        }
        val next = uiState.copy(
            selectedPartId = partId,
            exploredParts = uiState.exploredParts + partId,
        )
        updateState(next)
        val part = AtlasCatalog.findPart(next.module, partId)
        lesson = FrontierAiTutor.offlinePartLesson(next.module, part, next.level).copy(
            sourceLabel = FrontierAiTutor.activeBadge(next.backend),
        )
        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
        Log.i(TAG, "Selected 3D part: ${next.module.id}/$partId")
    }

    fun requestLiveTutor(focusFailure: Boolean) {
        if (uiState.isAiThinking) return
        val snapshot = uiState
        val part = AtlasCatalog.findPart(snapshot.module, snapshot.selectedPartId)
        updateState(snapshot.copy(isAiThinking = true))
        scope.launch {
            try {
                val res = FrontierAiTutor.explainPartLive(
                    module = snapshot.module,
                    part = part,
                    level = snapshot.level,
                    backend = snapshot.backend,
                    focusFailureMode = focusFailure,
                )
                lesson = res
                audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
            } finally {
                updateState(uiState.copy(isAiThinking = false))
            }
        }
    }

    fun requestLiveQuiz() {
        if (uiState.isAiThinking) return
        val snapshot = uiState
        updateState(snapshot.copy(isAiThinking = true, explodePct = maxOf(snapshot.explodePct, 50)))
        scope.launch {
            try {
                val q = FrontierAiTutor.generateSpatialQuizLive(
                    module = snapshot.module,
                    level = snapshot.level,
                    backend = snapshot.backend,
                    excludePartId = snapshot.activeQuiz?.targetPartId,
                )
                updateState(
                    uiState.copy(
                        isAiThinking = false,
                        activeQuiz = q,
                        quizState = QuizFeedbackState.ASKING,
                        lastQuizFeedback = "",
                    ),
                )
                audioPlayer.playSystem(SpatialSoundEffect.StateOn)
            } catch (_: Exception) {
                updateState(uiState.copy(isAiThinking = false))
            }
        }
    }

    // Autonomous Guided 3D Tour loop
    LaunchedEffect(uiState.tourActive, uiState.module) {
        if (!uiState.tourActive) return@LaunchedEffect
        val parts = AtlasCatalog.partsFor(uiState.module)
        var step = 0
        while (isActive && uiState.tourActive && parts.isNotEmpty()) {
            val part = parts[step % parts.size]
            updateState(
                uiState.copy(
                    explodePct = if (step == 0) 0 else 85,
                    selectedPartId = part.id,
                    exploredParts = uiState.exploredParts + part.id,
                    tourStepIndex = step % parts.size,
                ),
            )
            lesson = FrontierAiTutor.offlinePartLesson(uiState.module, part, uiState.level).copy(
                sourceLabel = FrontierAiTutor.activeBadge(uiState.backend),
            )
            step++
            delay(3200L)
        }
    }

    DisposableEffect(controller) {
        registerSystem<AtlasAnimationSystem>()
        onDispose {
            unregisterSystem<AtlasAnimationSystem>()
            controller.close()
        }
    }

    val leftPanelSize = panelSize(405.dp, Dp.Unspecified)
    val rightPanelSize = panelSize(420.dp, Dp.Unspecified)

    SpatialView(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(context, controller) {
                detectSpatialTapGesture(
                    context,
                    targetedToEntity = TargetEntity.any { controller.partIdForHit(it) != null },
                ) { event ->
                    val hitId = controller.partIdForHit(event.targetEntity) ?: return@detectSpatialTapGesture
                    handleSelectPart(hitId)
                }
            }
            .pointerInput(context, controller) {
                detectSpatialDragGesture(
                    context,
                    targetedToEntity = TargetEntity.any { controller.partIdForHit(it) != null },
                ) { event ->
                    updateState(uiState.copy(yawDeg = uiState.yawDeg + event.dragAmount.x * 0.25f))
                }
            },
        attachments = {
            AttachmentPanel(
                id = "atlas_explorer",
                size = leftPanelSize,
                alignment = AttachmentPanelComponent.Alignment.CENTER,
            ) {
                AtlasExplorerPanel(
                    state = uiState,
                    onSelectModule = { mod ->
                        val firstPart = AtlasCatalog.partsFor(mod).first()
                        val next = uiState.copy(
                            module = mod,
                            selectedPartId = firstPart.id,
                            explodePct = 0,
                            xRayShell = false,
                            simulationRate = mod.defaultRate,
                            tourActive = false,
                            activeQuiz = null,
                            quizState = QuizFeedbackState.IDLE,
                            lastQuizFeedback = "",
                            exploredParts = setOf(firstPart.id),
                        )
                        updateState(next)
                        controller.loadModuleParts(scope, mod)
                        lesson = FrontierAiTutor.offlinePartLesson(mod, firstPart, next.level).copy(
                            sourceLabel = FrontierAiTutor.activeBadge(next.backend),
                        )
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                        Log.i(TAG, "Switched Atlas 3D module to ${mod.title}")
                    },
                    onSetExplodePct = { pct ->
                        updateState(uiState.copy(explodePct = pct, tourActive = false))
                        audioPlayer.playSystem(SpatialSoundEffect.StateOn)
                        Log.i(TAG, "Set exploded disassembly to $pct%")
                    },
                    onToggleXRay = {
                        updateState(uiState.copy(xRayShell = !uiState.xRayShell))
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                        Log.i(TAG, "Toggled X-Ray outer shell=${uiState.xRayShell}")
                    },
                    onToggleAnimate = {
                        updateState(uiState.copy(animationActive = !uiState.animationActive))
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                    },
                    onRotateYaw = { delta ->
                        updateState(uiState.copy(yawDeg = (uiState.yawDeg + delta) % 360f))
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                    },
                    onSelectPart = ::handleSelectPart,
                    onToggleTour = {
                        updateState(uiState.copy(tourActive = !uiState.tourActive))
                        audioPlayer.playSystem(SpatialSoundEffect.StateOn)
                    },
                )
            }

            AttachmentPanel(
                id = "atlas_tutor",
                size = rightPanelSize,
                alignment = AttachmentPanelComponent.Alignment.CENTER,
            ) {
                AtlasAiTutorPanel(
                    state = uiState,
                    lesson = lesson,
                    providerBadge = if (lesson.isLiveAi) lesson.sourceLabel else FrontierAiTutor.activeBadge(uiState.backend),
                    onSelectBackend = { b ->
                        updateState(uiState.copy(backend = b))
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                        Log.i(TAG, "Switched AI Tutor backend to ${b.label}")
                    },
                    onSelectLevel = { lvl ->
                        updateState(uiState.copy(level = lvl))
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                    },
                    onAskDeepDive = { requestLiveTutor(focusFailure = false) },
                    onAskFailureMode = { requestLiveTutor(focusFailure = true) },
                    onStartSpatialQuiz = { requestLiveQuiz() },
                )
            }
        },
        initial = { content, attachments ->
            val rootEntity = Entity().apply { setName("atlas_3d_root") }
            content.addEntity(rootEntity)

            attachments.entity("atlas_explorer")?.let { panel ->
                panel.setName("panel_atlas_explorer")
                applyTransform(panel, x = -1.20f, y = 1.40f, z = -1.62f, yawDeg = 22f)
                rootEntity.addChild(panel)
            }
            attachments.entity("atlas_tutor")?.let { panel ->
                panel.setName("panel_atlas_tutor")
                applyTransform(panel, x = 1.20f, y = 1.40f, z = -1.62f, yawDeg = -22f)
                rootEntity.addChild(panel)
            }

            controller.initialize(scope, rootEntity, uiState)
        },
        update = { _, _ -> },
    )
}
