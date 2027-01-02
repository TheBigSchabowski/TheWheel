# The Wheel (Glücksrad)

Android-App (Kotlin, Jetpack Compose, Material 3) **und** iPhone/iPad-Web-App (PWA) für ein interaktives 8-Felder-Glücksrad mit frei anpassbaren Texten und drei visuellen Themen.

## Features
- **Drei visuelle Themen:** *Tarot Klassik*, *Tarot Nachtgold* und *Streichholzschachtel* — jeweils in drei sauber ausgerichteten Layern (Rahmen, frei drehbare Radscheibe und federnd gelagerter Zeiger).
- **Swipe- & Drag-Steuerung:** Direkt auf dem Rad in beliebige Richtung wischen oder ziehen — das Rad dreht sich mit natürlicher Beschleunigung und läuft sanft aus.
- **Echte Gleichverteilung:** Zufallsauswahl über `java.security.SecureRandom` (Android) bzw. `crypto.getRandomValues` mit Rejection-Sampling (Web/iPhone) — je 1/8 = 12,5 % für jedes Feld, inklusive sicherem Abstand zu den Speichengrenzen.
- **Feedback:** Federnder Zeiger-Ausschlag an jeder Speiche und synthetisierter Klick-/Abschluss-Sound (auf Android zusätzlich Haptik-Ticks).
- **Bearbeitungsmodus (3× tippen):** Überall dreimal tippen, um alle 8 Felder frei zu beschriften, zwischen den 3 Themen zu wechseln, Ton und Ergebniskarte (*Caption*) umzuschalten oder die Standardtexte zurückzusetzen.

## Auf dem iPhone / iPad installieren (Web-App / PWA)
Da Apple auf dem iPhone keine direkte Installation per Datei (`.ipa`) wie bei Android erlaubt, gibt es **The Wheel** als installierbare, offlinefähige Web-App (PWA) über GitHub Pages:

**Direktlink:** https://thebigschabowski.github.io/TheWheel/

1. Den Link auf dem iPhone in **Safari** öffnen *(wichtig: Safari nutzen, nicht Chrome oder einen In-App-Browser)*.
2. Unten in der Leiste auf das **Teilen-Symbol** (Quadrat mit Pfeil nach oben) tippen.
3. Nach unten scrollen und **„Zum Home-Bildschirm“** auswählen.
4. Oben rechts auf **„Hinzufügen“** tippen.
5. Fertig — die App erscheint mit eigenem Icon auf dem Home-Bildschirm, startet im Vollbildmodus und funktioniert nach dem ersten Laden **komplett offline** (Service Worker).

> **Hinweis für den ersten Start:** Alle Einstellungen (Texte, Thema, Ton, Ergebniskarte) werden lokal auf dem Gerät gespeichert. Einzige Einschränkung gegenüber Android: iOS Safari unterstützt keine klassische Vibration über die Web-API.
>
> **Einmalige Einrichtung (Repository-Owner):** Falls der Link oben noch 404 liefert, in GitHub unter *Settings → Pages* als Quelle *Deploy from a branch* → Branch `main`, Ordner `/docs` auswählen und speichern.

## Auf Android installieren (APK)
Die signierte Release-APK findest du unter **Releases** in diesem Repository:
1. APK auf das Android-Gerät (Android 8.0 / API 26+) herunterladen.
2. Datei öffnen und ggf. „Aus dieser Quelle installieren“ erlauben.

## Selbst bauen & testen
### Android
```bash
./gradlew testDebugUnitTest assembleRelease --max-workers=1
```
Die Release-Signatur wird optional aus `~/.android/gluecksrad-release.jks` und `~/.android/gluecksrad-release.pass` (Alias `gluecksrad`) gelesen. Ohne Keystore bleibt der Release-Build unsigniert.

### Web-App / PWA lokal testen
```bash
python3 -m http.server 8000 --directory docs
```
Danach im Browser `http://localhost:8000/` öffnen.
