# The Wheel (Glücksrad)

Android-App (Kotlin, Jetpack Compose, Material 3) für ein interaktives 8-Felder-Glücksrad mit frei anpassbaren Texten und drei visuellen Themen.

## Features
- **Drei visuelle Themen:** *Tarot Klassik*, *Tarot Nachtgold* und *Streichholzschachtel* — jeweils in drei sauber ausgerichteten Layern (Rahmen, frei drehbare Radscheibe und federnd gelagerter Zeiger).
- **Swipe- & Drag-Steuerung:** Direkt auf dem Rad in beliebige Richtung wischen oder ziehen — das Rad dreht sich mit natürlicher Beschleunigung und läuft sanft aus.
- **Echte Gleichverteilung:** Zufallsauswahl über `java.security.SecureRandom` (je 1/8 = 12,5 % für jedes Feld), inklusive sicherem Abstand zu den Speichengrenzen.
- **Feedback:** Federnder Zeiger-Ausschlag an jeder Speiche, Haptik-Ticks und synthetisierter Klick-/Abschluss-Sound.
- **Bearbeitungsmodus (3× tippen):** Überall dreimal tippen, um alle 8 Felder frei zu beschriften, zwischen den 3 Themen zu wechseln, Ton und Ergebniskarte (*Caption*) umzuschalten oder die Standardtexte zurückzusetzen.

## Direkt installieren (APK)
Die signierte Release-APK (`v1.1.1`) findest du unter **Releases** in diesem Repository:
1. APK auf das Android-Gerät (Android 8.0 / API 26+) herunterladen.
2. Datei öffnen und ggf. „Aus dieser Quelle installieren“ erlauben.

## Selbst bauen & testen
```bash
./gradlew testDebugUnitTest assembleRelease --max-workers=1
```
Die Release-Signatur wird optional aus `~/.android/gluecksrad-release.jks` und `~/.android/gluecksrad-release.pass` (Alias `gluecksrad`) gelesen. Ohne Keystore bleibt der Release-Build unsigniert.
