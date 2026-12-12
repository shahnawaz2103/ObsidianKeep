# JTO ONM Notes: Android app

This repo builds your notes app into an Android app (.apk) on GitHub, with no Android Studio needed.
The same `JTO-ONM-Notes.html` keeps working as your web page on GitHub Pages.

## One-time setup (about 10 minutes)

1. Open your GitHub repo (`ObsidianKeep`). Click **Add file > Upload files**.
2. Drag in everything from this zip, keeping the folders:
   - `JTO-ONM-Notes.html`
   - `package.json`, `capacitor.config.json`, `.gitignore`, `README.md`
   - the `native` folder
   - the `.github` folder (it holds `workflows/build-apk.yml`)
   If the `.github` folder will not upload, use **Add file > Create new file**, type
   `.github/workflows/build-apk.yml` as the name, and paste the file's text.
3. Click **Commit changes** (on the main branch).
4. Open the **Actions** tab. A run called **Build Android APK** starts by itself (the first build takes about 5 to 8 minutes). If it does not start, pick it on the left and press **Run workflow**.
5. When it shows a green tick, open **Releases** (right side of the repo's main page), then **JTO ONM Notes (Android)**.

## Install on your phone

1. On the phone, open the repo's **Releases** page in Chrome and tap **JTO-ONM-Notes.apk**.
2. Allow "Install unknown apps" for Chrome when Android asks, then install.
3. Open the app and tap **Select folder**. Choose the folder that holds your notes (for example a folder that Dropbox, Syncthing or FolderSync keeps in sync with your PC). Tap **Use this folder** and allow access.
4. When you set your first reminder, allow notifications.

## Updating later

Upload a new `JTO-ONM-Notes.html` (same name) to the repo. The build runs again and the Releases page gets the new APK.
Install it over the old one. Your data stays, because notes live in your folder.

## Good to know

- The app keeps its access to the folder after restarts. If Android ever removes it, the app shows a button to choose the folder again.
- Reminders are scheduled with Android, so they ring even when the app is closed. On Android 14 and newer, allow
  "Alarms & reminders" for the app (Settings > Apps > JTO ONM Notes) for exact times.
- You cannot pick top-level folders such as Download or Documents themselves. Pick a sub-folder, for example `Documents/Notes`.
- Opening an attachment other than an image (a PDF, say) may not work yet inside the app.
