# ZULFIQAR E SPORTS

Free Fire tournament manager. Local database is the source of truth. Firebase is optional sync.

## What works now

- Player registration with unique Free Fire UID
- Search by name, phone, or UID
- 48-slot tournaments
- Contribution amounts with decimals
- Player replacement history
- Match results for kills, damage, and survival
- Configurable scoring weights, saved with each tournament
- Deterministic tie-break: score, kills, damage, survival, player id
- Lifetime leaderboard from finalized tournaments
- Independent prize records, kept separate from entry contributions
- Activity logs
- Backup to a user-selected `.zfq_database` folder
- Result posters as PNG
- Firebase connection screen and pending-change upload when configured

## Build

Open this folder in Android Studio, or:

```bash
./gradlew assembleDebug
```

Requirements: JDK 17, Android SDK 35.

## Firebase

1. Create a Firebase project.
2. Add an Android app with package `com.zulfiqaresports`.
3. Download `google-services.json` into `app/`.
4. Enable Authentication and Firestore.
5. Deploy `firebase/firestore.rules`.
6. Rebuild. The Connect Firebase screen then uploads pending local records.

Do not put a service-account private key in the app.

## Storage folder

Use Backup & Restore and select a folder. The app creates:

`.zfq_database/database players tournaments results leaderboard accounting logs images backups firebase exports app`

After reinstall, select the same folder again. Android does not guarantee that private app data survives uninstall.

## Scoring

Default: kills 50%, damage 30%, survival 20%. Values are normalized against the match maximum so different scales stay fair. Booyah does not decide the winner.

## Accounting note

Entry contributions are recorded separately from independently funded prizes. The app does not automatically pay pooled entry money as winnings.
