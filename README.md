# Atlas 3D — Interactive Spatial AI Learning & Exploded-3D Studio

**Built for PICO OS 6 (Native PICO Spatial SDK 6.3.4 · Android / Kotlin · Mixed Reality)**  
*Everyday spatial computing for students, engineers, clinicians, and curious minds — dissect, animate, quiz, and learn complex 3D systems in your living room with live dual-frontier AI tutoring.*

[![Demo Reel (1080p MP4)](docs/screenshots/jet_exploded_gemini.png)](docs/demo/atlas_3d_demo_1080p.mp4)

> **Watch the 41s 1080p Mixed-Reality Showcase Reel:** [`docs/demo/atlas_3d_demo_1080p.mp4`](docs/demo/atlas_3d_demo_1080p.mp4)  
> **Live Dual-AI Verification Receipt (`14/14` Gates Passed):** [`docs/verification_receipt_dual_ai.json`](docs/verification_receipt_dual_ai.json)

---

## Why Atlas 3D?

Textbooks flatten 3D engineering, anatomy, and deep-learning systems into static 2D diagrams. **Atlas 3D** turns any room into an interactive spatial workbench with **25 bespoke PBR OpenUSD (`.usdz`) sub-assemblies**, real-time **exploded-view disassembly**, **X-Ray outer-shell cutaway**, **GPU flow particles**, **gamified "Tap the 3D Part" Spatial Mastery Quizzes**, and a **live Dual-Frontier AI Tutor** powered by **both Google Gemini 3.5 Flash-Lite and NVIDIA Nemotron-3.5 Super 120B (NIM)** — switchable in one tap.

---

## Verified Mixed-Reality Gallery (PICO Emulator 6.3.1 · 1920×1080)

| Jet Turbofan — Assembled & Spinning | Jet Engine — 100% Exploded + Live Gemini 3.5 |
| :---: | :---: |
| ![Jet Engine Assembled](docs/screenshots/jet_assembled.png) | ![Jet Engine Exploded + Live Gemini 3.5](docs/screenshots/jet_exploded_gemini.png) |

| Human Heart — 50% Split + X-Ray Valves + Live NVIDIA NIM | Interactive 3D Cardiology Quiz (`SCORE 1/1` · Live Gemini 3.5) |
| :---: | :---: |
| ![Human Heart X-Ray + Live NVIDIA NIM](docs/screenshots/heart_xray_nvidia_nim.png) | ![Human Heart 3D Spatial Quiz](docs/screenshots/heart_3d_quiz.png) |

| Brushless EV Electric Motor — 100% Exploded Cutaway | Frontier AI Transformer — 3D Attention & Softmax Architecture |
| :---: | :---: |
| ![EV Electric Motor Exploded](docs/screenshots/ev_motor_exploded.png) | ![AI Transformer 3D Architecture](docs/screenshots/transformer_3d_ai.png) |

---

## Four Universal Spatial Learning Modules (25 Bespoke OpenUSD PBR Assets)

All 25 PBR `.usdz` sub-assemblies (`8,892` total triangles, `1.49 MB` combined) are procedurally generated with clean engineering dimensions via [`tools/generate_assets.py`](tools/generate_assets.py) using OpenUSD:

1. **High-Bypass Jet Turbofan Engine (`7` parts — Aerospace Engineering):**
   - Cutaway metallic nacelle cowling (X-Ray toggleable), 14-blade swept titanium front fan rotor, multi-stage axial compressor, glowing annular plasma combustor, single-crystal superalloy turbine, convergent exhaust nozzle, coaxial titanium drive shaft.
   - Live counter-rotating axial spin kinematics + dual GPU airflow particles (cold cyan intake → hot amber exhaust).
2. **Human Cardiovascular Heart (`6` parts — Cardiology & Anatomy):**
   - Muscular Left Ventricle, Anterior Right Ventricle (X-Ray cutaway reveals interior valves), Left & Right Atria, curved Aortic Arch with carotid/subclavian branches, Pulmonary Artery & Superior Vena Cava, golden Mitral & Aortic Valve Rings.
   - Physiological **74 BPM "Lub-Dub" systolic/diastolic contraction wave** + dual arterial (scarlet) / venous (royal blue) GPU flow particles.
3. **Brushless 3-Phase EV Electric Motor (`5` parts — Clean-Tech Electromagnetics):**
   - CNC-finned aluminum stator housing (X-Ray cutaway), 12 radial copper 3-phase windings, alternating North/South Neodymium permanent-magnet rotor, chrome drive shaft & bearings, Hall-Effect FOC encoder end-bell.
   - Live synchronous rotor spin + radial electromagnetic flux torus particles.
4. **Frontier AI Transformer (`5` parts — Deep Learning Architecture):**
   - Token & Positional Embeddings slab, Multi-Head `Q·K·V` Self-Attention tensor core, SwiGLU Feed-Forward MLP layer, golden Residual Skip & RMSNorm highway column, Output Logits & Softmax probability head.
   - Rising token-to-logit GPU particle stream.
5. **Studio Stage Rig (`2` shared parts):**
   - Holographic compass plinth (`holo_plinth.usdz`) + dynamic animated selection gimbal ring (`select_halo.usdz`) that tracks any tapped 3D component smoothly in space.

---

## Live Dual-Frontier AI Tutor & Interactive 3D Mastery Quiz

`Atlas 3D` integrates **two independent live frontier AI backends** in [`FrontierAiTutor.kt`](app/src/main/java/com/achbj/atlas3d/ai/FrontierAiTutor.kt) with clean offline graceful fallback when API keys are omitted:

| Backend | Live Endpoint & Model Cascade | Verified Live E2E Output (`docs/verification_receipt_dual_ai.json`) |
| :--- | :--- | :--- |
| **Google Gemini 3.5** | `generativelanguage.googleapis.com` → `gemini-3.5-flash-lite` (retry on transient 503) → `gemini-3.1-flash-lite` → `gemini-3.5-flash` | **HTTP 200**: Live Jet Engine combustor deep-dive (`Combustor Thermal-Blade Interaction`) + Live University cardiology 3D Quiz (`target=heart_left_ventricle` → tapped → **`SCORE 1/1`**) |
| **NVIDIA Nemotron NIM** | `integrate.api.nvidia.com/v1/chat/completions` → `nvidia/nemotron-3.5-super-vl-120b-a12b` → `nvidia/nemotron-3-nano-omni-30b-a3b-reasoning` → `nvidia/nemotron-3.5-lightning-30b-a3b` | **HTTP 200 (`824 chars`)**: Live clinical failure-mode analysis on `heart_valves` (`Mitral Valve Regurgitation`) |

**Interactive Learning Modes:**
- **Study Depth Switcher:** `Student` / `University` / `Expert` dynamically tailors every live AI explanation and quiz prompt.
- **Ask AI Tutor (Deep Dive):** Explains physical/biological interactions with neighboring parts in the active 3D assembly.
- **Failure Lab:** Generates real-world engineering failure modes (e.g., compressor stall, Curie demagnetization) or clinical pathologies (e.g., mitral regurgitation, aortic dissection).
- **3D Spatial Quiz:** AI poses a real-world diagnostic scenario *without naming the answer* and challenges the user to locate and tap the responsible 3D component directly in Mixed Reality, tracking live Mastery % and Quiz Score.
- **Guided Spatial Tour:** Autonomous step-by-step exploded walkthrough of every subsystem.

---

## Native PICO Spatial SDK Architecture

- **100% Native PICO SpatialUI (`PicoTheme`):** Built strictly with `com.pico.spatial.ui.design.*` glass panels (`Material.Regular`) — **zero** Android Material / Material3 imports (enforced by automated verification Gate 1).
- **Native ECS Animation System (`AtlasAnimationSystem : System`):** Smoothly interpolates exploded disassembly vectors, gentle turntable rotation, axial rotor spin, Lub-Dub cardiac contraction, and selection halo tracking every compositor frame with thread-safe module transitions.
- **Spatial Gestures:** Direct 3D ray/hand tap (`detectSpatialTapGesture`) on any floating component + drag-to-orbit (`detectSpatialDragGesture`).
- **Custom 2-Layer 3D Spatial Launcher Icon:** Generated via [`tools/generate_icon_layers.py`](tools/generate_icon_layers.py) and integrated with `pico-cli project icon create` (`PASS` on all quality checks: `coverageDrift: 0.0`, `missingPixels: 0`).

---

## Build, Configure API Keys & Run

### 1. Prerequisites
- Android SDK (API 36), JDK 17, and PICO Spatial SDK 6.3.4 (`pico-cli` + `Pico_Space_6_3` emulator or PICO OS 6 headset).

### 2. Optional Live Frontier AI Keys (`local.properties`, gitignored)
Create or edit `local.properties` in the repo root (never committed):
```properties
GEMINI_API_KEY=your_google_ai_studio_key
NVIDIA_API_KEY=your_nvidia_build_nim_key
```
> Without keys, `Atlas 3D` runs seamlessly with its curated offline reference lessons and quizzes.

### 3. Build & Unit Tests
```bash
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

### 4. Full 14-Gate Automated E2E Verification (Emulator + Dual Live AI + 16:9 Capture)
```bash
python3 agent-harness/verify_atlas.py --skip-build
```

---

## Project Structure

```text
atlas-3d-spatial/
├── app/src/main/
│   ├── assets/
│   │   ├── models/                # 25 procedural PBR OpenUSD (.usdz) assemblies
│   │   └── textures/              # GPU particle_glow.png
│   └── java/com/achbj/atlas3d/
│       ├── Main.kt                # StageStyle.Mixed entry stage
│       ├── ai/FrontierAiTutor.kt  # Dual live Gemini 3.5 + NVIDIA Nemotron NIM tutor & 3D quiz
│       ├── content/HomeStage.kt   # Native SpatialView, ECS AtlasAnimationSystem & GPU particles
│       ├── engine/AtlasAssemblyEngine.kt # Explode kinematics, Lub-Dub heartbeat & quiz evaluator
│       ├── model/AtlasModels.kt   # 4 learning modules & 23 interactive component specs
│       └── ui/AtlasPanels.kt      # 100% SpatialUI (PicoTheme) Explorer & AI Tutor panels
├── app/src/test/                  # JUnit tests (AtlasEngineTest.kt)
├── tools/
│   ├── generate_assets.py         # Procedural OpenUSD (.usdz) generator for all 25 models
│   └── generate_icon_layers.py    # 2-layer 3D spatial launcher icon generator
├── agent-harness/verify_atlas.py  # 14-gate E2E verification & 16:9 capture harness
└── docs/
    ├── demo/atlas_3d_demo_1080p.mp4
    ├── screenshots/               # 6 verified 1920x1080 emulator captures
    └── verification_receipt_dual_ai.json
```

---

## License

Apache 2.0 — built by **Bijaya Acharya (`@achbj`, Universität Hildesheim)** for the **Build with AI — PICO Space Program**.
