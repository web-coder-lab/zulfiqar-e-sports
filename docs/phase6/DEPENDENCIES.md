# Host app dependencies

The app module should already have Compose enabled. Phase 6 uses:

- `androidx.compose.ui:ui`
- `androidx.compose.foundation:foundation`
- `androidx.compose.material3:material3`
- `androidx.activity:activity-compose` in the host screen for Activity Result document pickers

The export/rendering layer uses Android framework classes (`android.graphics.*`, `android.graphics.pdf.PdfDocument`, `android.content.ContentResolver`) and does not require an additional PDF or image library.

Keep the project's existing version catalog and dependency versions aligned; do not replace the app's root Gradle configuration with guessed versions.
