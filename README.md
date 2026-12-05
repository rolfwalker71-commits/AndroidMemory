# Memory für Android

Memory und Schiebepuzzle für Android-Handys und -Tablets (Kotlin, Jetpack Compose). Die App startet mit der
Spielauswahl. Ein angefangenes Memory und ein angefangenes Puzzle werden gespeichert und lassen sich später
fortsetzen oder neu beginnen.

## Schiebepuzzle

- **Brettgrössen** 3 × 3, 4 × 4, 5 × 5 und 6 × 6.
- **Motiv**: Zahlen oder ein eigenes Foto/Bild aus der Mediathek (quadratisch zugeschnitten), auf Wunsch mit Nummern als Hilfe.
- Teile antippen oder zur Lücke wischen, auch ganze Reihen auf einmal. «Vorlage ansehen» zeigt das fertige Bild.
- Zugzähler, Spielzeit und Bestwerte je Grösse (Zahlen und Bild getrennt). Jede gemischte Stellung ist lösbar.

## Memory

Allein, abwechselnd an einem Gerät, gegen den Computer, mit mehreren Geräten in der Nähe oder online.
Spiele in der Nähe und online werden nicht gespeichert.

**Online spielen** läuft über einen eigenen [GameHub-Server](https://github.com/rolfwalker71-commits/gameserver):
Eine Person eröffnet einen Raum und teilt den 6-stelligen Code. Bei kurzen Verbindungsabbrüchen wird der Platz
2 Minuten reserviert (Gastgeber 10 Minuten), danach übernimmt der Computer. Fotokarten werden über den Server
an die Mitspieler weitergereicht, aber nicht gespeichert.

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

Adresse des Spielservers: `wss://gamehub.rolfwalker.ch/ws`, für Tests z. B. `-PhubUrl=ws://10.0.2.2:5467/ws`
(Emulator → lokaler Server). Ist auf dem Server `APP_KEY` gesetzt, gehört `hubKey=…` in `keystore.properties`.

Java 21 und das Android-SDK (`local.properties`, `sdk.dir`) genügen, Android Studio ist nicht nötig.

```bash
./gradlew assembleDebug            # Debug-APK
./gradlew testDebugUnitTest        # Unit-Tests (Regeln, Computergegner, Netzwerk-Codec, Schiebepuzzle)
sh scripts/build-apk.sh            # signierte Release-APK → Memory.apk, icon.png
sh scripts/release.sh 2026120402 "Was ist neu"   # bauen, committen, taggen, pushen, GitHub-Release
python3 scripts/make_icon.py       # App-Icon neu erzeugen (braucht Pillow)
```

Die Release-Signierung braucht `memory-release.jks` und `keystore.properties` (nicht im Repo). Updates lassen sich nur mit
demselben Schlüssel installieren.
