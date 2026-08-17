# Project: FitLocket Stability & Crash Fix

## Architecture
Android application (Kotlin / MVVM / Coroutines / Firebase / BLE / Gemini AI API).

## Milestones
| # | Name | Scope | Dependencies | Status |
|---|------|-------|-------------|--------|
| 1 | M1: Meal Recommendation Fix | Investigate & fix "Gợi ý món ăn" crash | none | DONE |
| 2 | M2: Stability Audit & Fixes | Audit ViewModels, Coroutines, BLE, Firebase/AI, UI | M1 | IN_PROGRESS |
| 3 | M3: Build & Verification | Run `./gradlew assembleDebug` & E2E verification | M1, M2 | PLANNED |

## Interface Contracts
- Preserve public APIs and ViewModel state contracts.
- Ensure safe error state propagation to UI (StateFlow / LiveData / Result wrappers).

## Code Layout
- Standard Android MVVM layout (app/src/main/java/...).
