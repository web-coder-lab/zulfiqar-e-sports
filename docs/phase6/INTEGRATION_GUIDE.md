# Phase 6 integration guide

## Important source-context note

The Phase 1–5 ZIP files were not present in the active workspace when Phase 6 was authored. This package is therefore a self-contained Phase 6 feature module, **not** a merged Phase 1–6 Android project. Do not overwrite your existing app with this folder. Copy the feature files into the matching package path and adapt the entity-to-report mapper to the actual Phase 5 database models.

## Files to copy

Copy `src/main/java/com/zulfiqaresports/app/results/` into:

`android-app/app/src/main/java/com/zulfiqaresports/app/results/`

Copy the unit test into the app's matching `src/test/java/` folder.

## Dependencies

The host app needs Jetpack Compose Material 3, Compose Foundation, and Compose UI. The report renderer uses Android framework `Bitmap`, `Canvas`, `Paint`, and `PdfDocument` APIs. `PdfDocument` is available on the app's minimum Android API level 26.

No broad storage permission or FileProvider is required for these export methods. Use the Storage Access Framework document picker and pass its returned `Uri` to `ResultExportService`.

## Mapping from the existing database

Build a `ResultReport` from the finalized record and its 48 saved match-stat rows. Map only these fields:

- stable player ID
- player display name
- Free Fire UID
- kills
- damage
- survival time in seconds
- BOOYAH flag
- final score produced by Phase 5

The `ResultPlayer` export model intentionally has no mobile number, contribution amount, or payout field. Do not add those fields to public or admin export models.

Example mapper shape (rename fields to match the real Phase 5 entities):

```kotlin
val report = ResultReport(
    recordId = record.id,
    recordName = record.name,
    generatedAtEpochMillis = System.currentTimeMillis(),
    scoringRuleLabel = scoringSettings.description,
    players = finalizedRows.map { row ->
        ResultPlayer(
            playerId = row.playerId,
            displayName = row.playerName,
            uid = row.freeFireUid,
            kills = row.kills,
            damage = row.damage,
            survivalSeconds = row.survivalSeconds,
            booyah = row.booyah,
            score = row.finalScore
        )
    }
)
```

## Launching export pickers from Compose

The parent screen should register two Activity Result launchers. The PNG launcher should use `ActivityResultContracts.CreateDocument("image/png")`; the PDF launcher should use `ActivityResultContracts.CreateDocument("application/pdf")`. On a returned non-null `Uri`, call the matching `ResultExportService` method from `Dispatchers.IO`, not the UI thread.

Suggested filenames are available through `ResultExportService.suggestedPngName(report)` and `suggestedPdfName(report)`.

## Finalization rules

Both exports call `ResultReportValidator.validateFinalReport`. Export is rejected unless there are exactly 48 players, names and UIDs are present, UIDs are unique, and all statistics/scores are valid and non-negative. Fix the record data in the collector before generating the official report.

## Privacy and report audience

Both PUBLIC and ADMIN reports use the same restricted performance-only model. They may differ in their label, but neither includes phone numbers, contribution amounts, or payout/accounting details. Public result output must never expose a player's private contact data.

## Ranking

The report screen sorts by score, then kills, damage, and survival time. BOOYAH is displayed as a stat but is not a ranking factor. Exact ties share a rank, using competition ranking (1, 1, 3).
