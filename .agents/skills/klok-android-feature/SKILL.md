---
name: klok-android-feature
description: Implement new Jetpack Compose screens, ViewModel state flows, SQLite schema changes, and JUnit tests in the KLOK CHAT API Android project.
---

# Skill: KLOK CHAT Android Feature Development

## When to Use
Use this skill when adding or modifying UI screens, navigation routes, ViewModel logic, or SQLite persistence inside `android/app/src/main/java/com/klokchat/api/`.

## Workflow
1. **Domain Models (`domain/model/Models.kt`):** Define immutable data classes or enums first.
2. **Local Persistence (`data/local/LocalDatabase.kt`):**
   - If adding tables or columns, increment `DB_VERSION` and handle migration cleanly in `onUpgrade`.
   - Keep `request_analytics` free of prompts, replies, and API keys.
   - Ensure `wipeAllUserData()` resets any newly added user tables.
3. **UI Components & Chrome (`ui/components/AppChrome.kt`):**
   - Wrap screen bodies in `WatermarkedCanvas(watermarkOpacity = ...)`.
   - Use `FloatingSubpageTopBar` for subpages and `KlokBottomNavBar` for top-level tabs (`Chat`, `Models`, `Analytics`, `Settings`).
4. **Navigation (`MainActivity.kt`):** Register new routes inside `NavHost` and call `chatViewModel.refreshWorkspace()` when returning from screens that mutate providers, models, or wiped state.
5. **Testing (`app/src/test/java/com/klokchat/api/ApiGuardsTest.kt`):** Add unit tests for all new validation, formatting, or analytics aggregation logic and run `cd android && ./gradlew testDebugUnitTest`.
