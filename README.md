# Transkriptor – WhatsApp-Sprachnachrichten mit Gemini transkribieren

Android-App (Kotlin, Jetpack Compose, Material 3) mit Share-Sheet-Integration,
Gemini Files API und verschlüsselter API-Key-Speicherung.

## APK bauen – ohne lokale Installation (empfohlen)

Die APK wird automatisch von GitHub Actions in der Cloud gebaut:

1. Kostenloses Konto auf https://github.com anlegen (falls noch keines vorhanden).
2. Neues Repository erstellen: **New repository** → Name z. B. `transkriptor` → **Private** → Create.
3. **Add file → Upload files** wählen und den *Inhalt* dieses ZIP-Ordners per
   Drag & Drop hochladen (alle Dateien und Ordner, inkl. `app/`).
   **Wichtig:** Prüfe nach dem Commit, ob der Ordner `.github/workflows/build-apk.yml`
   im Repo sichtbar ist. Falls der versteckte `.github`-Ordner beim Drag & Drop
   nicht mitgekommen ist: **Add file → Create new file**, als Dateiname
   `.github/workflows/build-apk.yml` eintippen und den Inhalt der Datei aus dem
   ZIP hineinkopieren.
4. Auf den Tab **Actions** klicken → der Workflow „Build APK" startet automatisch
   (ggf. einmalig Workflows bestätigen). Nach ca. 3–5 Minuten ist er grün.
5. Den fertigen Lauf anklicken → unten unter **Artifacts** die Datei
   **Transkriptor-APK** herunterladen und das ZIP entpacken → `app-debug.apk`.

## Auf dem Pixel installieren

1. Die `app-debug.apk` auf das Handy übertragen (z. B. per Google Drive oder USB)
   oder den Artifact-Download direkt auf dem Handy im Browser durchführen.
2. APK antippen → Android fragt nach der Berechtigung „Unbekannte Apps installieren"
   für die jeweilige Quelle (Chrome/Files) → erlauben → installieren.

## Einrichtung in der App

1. App öffnen → Gemini API-Key einfügen (kostenlos unter https://aistudio.google.com/apikey)
   → **Speichern**. Der Key wird per EncryptedSharedPreferences (AES-256) verschlüsselt abgelegt.
2. Optional: **Modell-Liste aktualisieren** und ein Modell wählen
   (Standard: `gemini-2.5-flash`).
3. In WhatsApp: Sprachnachricht gedrückt halten → **Teilen** → **Transkriptor**.
   Das Transkript erscheint als Bottom-Sheet-Overlay.

## Alternativ: lokal bauen

Projekt in Android Studio öffnen → **Build → Build APK(s)**, oder im Terminal:
`gradle assembleDebug` (Gradle 8.7+, JDK 17).

## Hinweis

Die Debug-APK ist mit dem automatischen Debug-Schlüssel signiert – für die private
Nutzung auf dem eigenen Gerät ist das genau richtig.
