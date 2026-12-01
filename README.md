# Memory für Android

Memory-Spiel für Android-Handys und -Tablets (Kotlin, Jetpack Compose): allein, abwechselnd an einem Gerät,
gegen den Computer oder mit mehreren Geräten in der Nähe.

## Funktionen

- **Spielmodi**: 1–6 Spieler an einem Gerät (Mensch oder Computer gemischt), Solo-Modus mit Zugzähler.
- **Computergegner** in drei Stärken (Leicht, Mittel, Schwer). Sie haben ein unvollkommenes Gedächtnis, wie ein Mensch.
- **Spiel in der Nähe**: mehrere Geräte spielen gemeinsam über Bluetooth und WLAN (Google Nearby Connections, kein Internet nötig).
  Ein Gerät ist Gastgeber, bis zu 5 weitere treten bei, dazu sind Computergegner möglich. Verlässt jemand das Spiel, übernimmt der Computer.
- **Kartenmotive**: 11 selbst erzeugte Themen-Sets (Tiere, Früchte, Fahrzeuge, Essen, Sport, Natur, Weltraum, Unterwasser, Musik, Gesichter, Flaggen)
  mit 12 bis 48 Karten (6–24 Paare).
- **Eigene Fotos**: Fotos aus der Mediathek werden zu Kartenpaaren (Android-Fotoauswahl, es braucht keine Berechtigung).
  Im Netzwerkspiel werden die Fotos des Gastgebers automatisch an die Mitspieler übertragen.
- **Tablets**: Das Spielfeld passt sich der Grösse an, bei breiten Bildschirmen steht die Punktetafel seitlich; Setup und Lobby sind zweispaltig.
- **App-Update** aus den GitHub-Releases (Einstellungen).

## Installation

APK aus dem [neuesten Release](https://github.com/rolfwalker71-commits/AndroidMemory/releases/latest) laden und öffnen
(einmalig «Apps aus dieser Quelle installieren» erlauben). Android 9 oder neuer.

## Bauen

Java 21 und das Android-SDK (`local.properties`, `sdk.dir`) genügen, Android Studio ist nicht nötig.

```bash
./gradlew assembleDebug            # Debug-APK
./gradlew testDebugUnitTest        # Unit-Tests (Regeln, Computergegner, Netzwerk-Codec)
sh scripts/build-apk.sh            # signierte Release-APK → Memory.apk, icon.png
sh scripts/release.sh 2026120102 "Was ist neu"   # bauen, committen, taggen, pushen, GitHub-Release
python3 scripts/make_icon.py       # App-Icon neu erzeugen (braucht Pillow)
```

Die Release-Signierung braucht `memory-release.jks` und `keystore.properties` (nicht im Repo). Updates lassen sich nur mit
demselben Schlüssel installieren.
