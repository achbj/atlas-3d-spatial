# Atlas 3D — Project Agent Guidance

## Overview
**Atlas 3D** (`com.achbj.atlas3d`) is a native Android/Kotlin **PICO Spatial SDK 6.3.4** (`stage` template, `StageStyle.Mixed`) interactive 3D spatial learning & exploded-assembly studio with a live dual-backend Frontier AI Tutor (**Gemini 3.5 Flash-Lite** ↔ **NVIDIA Nemotron-3.5 Super VL / Nano Omni NIM**).

## Architecture & Key Files
- `tools/generate_assets.py`: OpenUSD `26.8` procedural PBR `.usdz` generator producing 25 multi-material models (`8,892` tris) across 4 everyday learning modules (7-part Jet Turbofan Engine, 6-part Beating Human Heart, 5-part Brushless EV Motor, 5-part Frontier AI Transformer) + holographic plinth, glowing selection halo, and runtime particle sprite.
- `app/src/main/java/com/achbj/atlas3d/model/AtlasModels.kt`: Full part catalog (`23` individually selectable subsystems with 3D explode offsets, X-ray shell flags, spin/heartbeat profiles, and operating specs).
- `app/src/main/java/com/achbj/atlas3d/engine/AtlasAssemblyEngine.kt`: Deterministic eased disassembly interpolation, double-peak Lub-Dub biomechanical heartbeat curve, turbine/rotor angular kinematics, and Spatial 3D Mastery Quiz scoring.
- `app/src/main/java/com/achbj/atlas3d/ai/FrontierAiTutor.kt`: Dual-backend live AI tutor calling both **Gemini 3.5 Flash-Lite** and **NVIDIA Nemotron NIM (`integrate.api.nvidia.com`)** for level-adapted deep-dives, real-world failure/clinical labs, and interactive 3D part-tap quizzes.
- `app/src/main/java/com/achbj/atlas3d/content/HomeStage.kt`: Native ECS `AtlasAnimationSystem : System()`, direct 3D tap-to-inspect & drag-to-rotate gestures, context-adaptive GPU `ParticleComponent` flow visualizers (airflow/jet exhaust, arterial/venous blood flow, electromagnetic flux, neural token streams), and twin SpatialUI glass panels.
- `app/src/main/java/com/achbj/atlas3d/ui/AtlasPanels.kt`: 100% SpatialUI (`PicoTheme`, `Button`, `Text`, `Material.Regular`) — zero Material/Material3 imports.

## Hard Constraints
- **SpatialUI only:** All 2D UI must use `com.pico.spatial.ui.design.*` inside `PicoTheme`. Never add `androidx.compose.material` or `material3`.
- **Entity naming safety:** Never use hyphens in `Entity.setName(...)`; use underscores only.
- **No committed secrets:** Pass `GEMINI_API_KEY` and `NVIDIA_API_KEY` via untracked `local.properties` or environment variables only.

## Build, Test & Verify
```bash
# Unit tests + Debug APK
./gradlew testDebugUnitTest assembleDebug --no-daemon

# Strict 14-gate E2E emulator verification (proves BOTH live Gemini & live NVIDIA NIM!)
python3 agent-harness/verify_atlas.py
```
