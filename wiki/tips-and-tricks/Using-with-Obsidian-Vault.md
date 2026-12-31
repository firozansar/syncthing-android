# Using Syncthing-Fork with an Obsidian Vault

Syncthing-Fork works well for syncing an [Obsidian](https://obsidian.md/) vault directly between your desktop and Android device with no cloud subscription required. This guide covers both the recommended setup and the built-in Obsidian helpers included in this app.

## Built-in Obsidian Features

This app includes several helpers specifically designed for Obsidian vaults:

1. **Obsidian vault detection & one-tap `.stignore` preset (Create & Edit Folder)**
   - When a folder contains a `.obsidian/` directory, the folder editor shows an **Obsidian vault detected** notice.
   - Tap **Apply Obsidian preset** in **Ignore Patterns** (available both when *creating* a new folder and when *editing* an existing folder) to merge recommended Obsidian ignore rules into `.stignore`.
   - Merging is safe and idempotent: existing custom rules are preserved and duplicate lines are skipped.
   - When creating a new folder, `.stignore` is written to disk **before** Syncthing adds the folder, preventing workspace conflicts on the very first sync.
2. **Quick "Open in Obsidian" action (Folder List)**
   - Any folder containing `.obsidian/` displays a purple book icon below the file manager icon.
   - Tapping it opens the vault directly in Obsidian via `obsidian://open?vault=<folder-name>`.
3. **Share web links and text snippets as Markdown notes**
   - Share a URL or selected text from any Android app to **Syncthing-Fork**.
   - Choose your Obsidian vault folder (and optional subfolder, e.g. `Inbox`), adjust the filename if desired, and tap **Save**.
   - The app creates a UTF-8 `.md` note with YAML frontmatter (`created`, `source: syncthing-share`), a heading from the share subject (when available), and a formatted Markdown link for URLs.
4. **Interactive sync conflict manager**
   - When `.sync-conflict-*` files are detected in a folder, tap the orange conflict summary in the folder list.
   - Select any conflict file to **Open** it (`.md` and `.markdown` files are mapped to `text/markdown`), **Share** it to a diff/notes app, or **Delete** it with confirmation.
   - Deleting a conflict file immediately updates the folder conflict badge and triggers a folder rescan.

---

## 1. Prerequisites & Android 17 (API 37) Permissions

During onboarding (or in Android system settings), grant the following permissions:

- **All files access (`MANAGE_EXTERNAL_STORAGE`)**: Required so Syncthing can read and write your vault folder (for example `/storage/emulated/0/Documents/MyVault`).
- **Local network access (`ACCESS_LOCAL_NETWORK`)**: Required on Android 17 (API 37) and newer so Syncthing can discover and sync with devices on your local Wi-Fi network.
- **Notifications (`POST_NOTIFICATIONS`)**: Keeps the foreground sync status notification visible and surfaces sync alerts.
- **Battery optimization → Unrestricted**: Prevents Android from terminating Syncthing in the background while you are switching between apps or editing notes.

---

## 2. Step-by-Step Vault Setup

### On Desktop (Windows / macOS / Linux)

1. Install Syncthing and add your Obsidian vault folder as a shared folder (keep the **Folder ID** short and memorable, e.g. `obsidian-vault`).
2. Create a `.stignore` file in the root of your vault folder and paste the recommended rules from Section 3 below.
   - **Important:** Syncthing **never** syncs `.stignore` itself. You must configure `.stignore` on **every** device.
3. Share the folder with your Android device.

### On Android (Syncthing-Fork)

1. Add your desktop device in the **Devices** tab (scan its QR code or enter its Device ID).
2. Create (or pick) the local folder for your vault, e.g. `/storage/emulated/0/Documents/MyVault`.
   - **Tip:** The folder name in Android should match your Obsidian vault name so the **Open in Obsidian** button (`obsidian://open?vault=<name>`) opens the right vault.
3. In the **Folders** tab, tap **+** (or accept the incoming share request) to configure the folder:
   - **Folder ID**: Must match your desktop Folder ID exactly.
   - **Folder Type**: `Send & Receive`.
   - **Ignore Patterns**: Tap **Apply Obsidian preset** before saving!
   - **File Watcher**: Enabled (so edits sync quickly).
   - **File Versioning**: Keep **Trash Can** versioning enabled (e.g. 14 days) as a safety net for accidental deletions or edits.
4. Save the folder and wait for the initial sync to finish (**Up to Date**).
5. Open **Obsidian**, choose **Open folder as vault**, and select your synced folder.

---

## 3. Recommended `.stignore` Template

This is the preset applied by **Apply Obsidian preset**:

```text
// Obsidian device-local workspace & cache files
.obsidian/workspace
.obsidian/workspace.json
.obsidian/workspace-mobile.json
.obsidian/cache
.obsidian/.cache

// Optional: uncomment if these cause conflicts on your setup
// .obsidian/plugins/recent-files-obsidian/data.json
// .trash/

// OS & temporary editor files
.DS_Store
Thumbs.db
desktop.ini
*~
*.tmp
*.swp
```

### What stays synced?

- All your Markdown notes (`.md`), Canvas files (`.canvas`), Bases (`.base`), and attachments.
- Shared `.obsidian/` configuration: core settings, hotkeys, themes, CSS snippets, and community plugins.

### Optional rules to consider

- `.obsidian/plugins/recent-files-obsidian/data.json`: Frequently rewritten on every note click and a common source of conflicts.
- `.obsidian/plugins/<plugin>/cache*` or device-specific plugin state files if a plugin generates frequent conflicts.
- `.trash/`: Uncomment if you prefer separate local trash folders on desktop and Android.
- `.obsidian/plugins/` and `.obsidian/community-plugins.json`: Only ignore if you want completely separate plugin sets on desktop and mobile.

---

## 4. Recommended App & Workflow Settings

- **Run Conditions**: Keep Syncthing running on Wi-Fi (or mobile data if you need sync on the go). If you use scheduled sync, sharing a note through **ShareActivity** automatically triggers an active sync window.
- **Avoid double-syncing with Obsidian Git auto-commit**: Running Syncthing and aggressive Git auto-commits at the same time can cause race conditions and `.sync-conflict-*` files. If you use Git for history, disable auto-commit/auto-pull and commit manually on one device (usually desktop).
- **Let sync settle before editing**: When switching from desktop to phone (or back), give Syncthing a few seconds to reach **Up to Date** before editing the same note.
- **Quick Settings Tiles**: Add the **Force run** or **Run for 5 minutes** tile to trigger an immediate vault sync before opening Obsidian.

---

## 5. Handling Sync Conflicts

If the same note is edited on two devices before syncing finishes, Syncthing keeps both versions and names the conflicting copy:

```text
My Note.sync-conflict-20261230-180512-ABCDEFG.md
```

To resolve it:

1. In the **Folders** tab, tap the orange **⚠ N conflict(s)** text under your vault.
2. Tap the conflict file to choose:
   - **Open** — view the conflict note in Obsidian or another Markdown viewer.
   - **Share** — send it to a diff tool or another app.
   - **Delete** — permanently remove the conflict copy after merging any unique edits into your main note.
3. Syncthing-Fork removes the resolved entry from the badge and triggers a rescan automatically.

---

## 6. Troubleshooting

| Symptom | Cause / Fix |
| --- | --- |
| Frequent `workspace.json` or `workspace-mobile.json` conflicts | Make sure `.stignore` contains the Obsidian preset on **both** desktop and Android. Remember `.stignore` does not sync. |
| **Open in Obsidian** says Obsidian is not installed or opens the wrong vault | Install Obsidian (`md.obsidian`), open the folder once in Obsidian as a vault, and verify the folder's basename matches the Obsidian vault name. |
| Devices cannot see each other on Wi-Fi (Android 17+) | Ensure the **Local network** permission (`ACCESS_LOCAL_NETWORK`) is granted in App Info → Permissions. |
| Vault falls behind in the background | Set Battery usage to **Unrestricted** and keep the persistent notification enabled. See [battery optimization info](../Info-on-battery-optimization-and-settings-affecting-battery-usage.md). |
| Shared web link didn't appear in Obsidian | Check the selected target folder and subfolder in the share dialog, and wait a moment or trigger a rescan from the **Folders** menu. |
| Markdown file won't open from the conflict dialog | Install a Markdown viewer/editor (such as Obsidian) that handles `text/markdown`. |
