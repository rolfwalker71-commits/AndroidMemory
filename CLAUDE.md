# CLAUDE.md

Memory und Schiebepuzzle für Android (Kotlin, Jetpack Compose, minSdk 28, compileSdk 37.1, targetSdk 36), Paket `ch.rolfwalker.memory`, eine App ohne weitere Module.
Repo: `rolfwalker71-commits/AndroidMemory`.

## Befehle

```bash
./gradlew testDebugUnitTest assembleDebug      # Tests + Debug-APK
sh scripts/build-apk.sh [versionCode]           # signierte Release-APK → Memory.apk + icon.png im Repo-Root
sh scripts/release.sh <versionCode> "Notizen"   # bauen, committen, taggen (v<Version>-<Build>), pushen, GitHub-Release (APK + icon.png)
python3 scripts/make_icon.py                    # Icon (art/icon-1024.png, Launcher-Ressourcen) neu zeichnen
```

Java 21 (Temurin), SDK unter `~/Library/Android/sdk`. Emulatoren (AVDs aus anderen Projekten): `spielebox_phone`, `spielebox_tablet`.
Der Debug-Build ist im Emulator sehr langsam; Taps gehen leicht verloren. Für Tests Release-APK nehmen oder lange warten.

## Architektur

- `game/`: reine Logik. `Model` (GameState ist `@Serializable`, wird komplett ans Netz gesendet), `Engine` (flip/advance, nur Funktionen), `Ai` (`AiBrain` mit Gedächtnis je Schwierigkeit),
  `GameController` (Zeitablauf, Computerzüge, läuft nur auf dem Gerät, das das Spiel besitzt), `Decks` (Emoji-Sets, nur Unicode ≤ 11), `Sessions` (`LocalSession`, `HostSession`, `ClientSession` hinter `PlaySession`).
- Schiebepuzzle: `game/Puzzle.kt` (reine Logik, Lösbarkeit), `ui/PuzzleSetupScreen.kt`, `ui/PuzzleScreen.kt` (`PuzzleGame` hält Stand und Spielzeit), `data/PuzzleStore.kt` (Bilder 1440 px in `filesDir/puzzle`).
- `data/SavedGames.kt`: je ein angefangenes lokales Memory und Puzzle (JSON in SharedPreferences); Netzspiele werden nicht gespeichert. Jeder Neustart beginnt bei der Spielauswahl (`AppModel.showStart`).
- `net/`: `GameLink` (gemeinsame Schnittstelle), `HubLink` (Online über GameHub, Repo `rolfwalker71-commits/gameserver`, lokal unter `DEVELOPMENT/Web/gameserver`; Protokoll dort in `docs/PROTOCOL.md`, Endpunkt `p<peerId>`, Wiedereinstieg per Token), `NearbyLink` (Nearby Connections, P2P_STAR, SERVICE_ID `ch.rolfwalker.memory.game`), `NetMessage` (Hello/Welcome/Lobby/Photo/State/Flip/Closed/Rejected, JSON mit Diskriminator `t`).
  Der Gastgeber ist massgebend: Clients senden nur `Flip(index)`, der Gastgeber sendet nach jeder Änderung den ganzen `State`. Fotos gehen vor dem `State` in 16-KB-Stücken (Base64) an die Clients.
- `data/`: `Prefs` (SharedPreferences, Compose-State), `PhotoStore` (eigene Fotos als quadratische JPEGs in `filesDir/photos`, empfangene in `cacheDir/net-photos`).
- `ui/`: `App.kt` (`AppModel` = Navigation + aktive Sitzung, ohne navigation-compose), `GameScreen` (Brett, Kartenflip, `bestGrid`), Setup/Fotos/Netz/Einstellungen, `Theme.kt` (Farben, Bausteine).
- `update/Updater.kt`: Update über `releases/latest` des Repos (APK-Asset mit höherem versionCode, PackageInstaller).

## Konventionen

- Version in `app/build.gradle.kts`: `versionName` von Hand, `versionCode` als `yyyymmddNN`, muss bei jedem Release steigen.
- Signierung: `memory-release.jks` + `keystore.properties` liegen lokal und sind in `.gitignore`. Den Schlüssel sichern, sonst lassen sich installierte Apps nicht mehr aktualisieren.
- Verteilung: GitHub-Release mit `AndroidMemory-<Version>-<Build>.apk` und `icon.png`; zusätzlich liegen `Memory.apk` und `icon.png` im Repo-Root auf `main`.
- UI-Sprache Deutsch (Schweizer Schreibweise, kein «ß»). Code-Kommentare und Commit-Messages Englisch.
- Online wurde mit zwei Emulatoren getestet: gegen einen lokalen Server (`-PhubUrl=ws://10.0.2.2:5467/ws`) und mit der Release-APK über `gamehub.rolfwalker.ch`; noch nicht auf echten Geräten im Mobilnetz.
- Nearby wurde zwischen zwei Emulatoren getestet (Suche, Beitritt, Züge, Fotoübertragung), noch nicht auf echten Geräten.
