package com.nutomic.syncthingandroid.util;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.nutomic.syncthingandroid.R;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Helpers for working smoothly with Obsidian vaults stored in Syncthing folders.
 */
public final class ObsidianVaultUtil {

    private static final String TAG = "ObsidianVaultUtil";

    public static final String OBSIDIAN_CONFIG_DIR = ".obsidian";
    public static final String OBSIDIAN_PACKAGE_NAME = "md.obsidian";

    private static final Pattern INVALID_FILENAME_CHARS = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]+");
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("\\s+");
    private static final Pattern HTTP_URL = Pattern.compile("^https?://\\S+$", Pattern.CASE_INSENSITIVE);

    /**
     * Recommended Syncthing ignore patterns for Obsidian vaults.
     * Prevents workspace/cache churn and sync conflicts across desktop and Android.
     * Optional lines are included as Syncthing comments so users can uncomment them if desired.
     */
    private static final String[] RECOMMENDED_IGNORE_PATTERNS = new String[] {
            "// Obsidian device-local workspace & cache files",
            ".obsidian/workspace",
            ".obsidian/workspace.json",
            ".obsidian/workspace-mobile.json",
            ".obsidian/cache",
            ".obsidian/.cache",
            "// Optional: uncomment if these cause conflicts on your setup",
            "// .obsidian/plugins/recent-files-obsidian/data.json",
            "// .trash/",
            "// OS & temporary editor files",
            ".DS_Store",
            "Thumbs.db",
            "desktop.ini",
            "*~",
            "*.tmp",
            "*.swp"
    };

    private ObsidianVaultUtil() {
        // Utility class
    }

    /**
     * Result of merging recommended ignore patterns into existing .stignore content.
     */
    public static final class MergeResult {
        public final String content;
        public final int addedPatternCount;

        public MergeResult(String content, int addedPatternCount) {
            this.content = content;
            this.addedPatternCount = addedPatternCount;
        }
    }

    /**
     * Returns true when the given folder path contains an Obsidian configuration directory (.obsidian).
     */
    public static boolean isObsidianVault(@Nullable String folderPath) {
        if (TextUtils.isEmpty(folderPath)) {
            return false;
        }
        File obsidianDir = new File(folderPath, OBSIDIAN_CONFIG_DIR);
        return obsidianDir.exists() && obsidianDir.isDirectory();
    }

    /**
     * Returns a copy of the recommended Obsidian .stignore lines.
     */
    @NonNull
    public static String[] getRecommendedIgnorePatterns() {
        return RECOMMENDED_IGNORE_PATTERNS.clone();
    }

    /**
     * Merges the recommended Obsidian ignore patterns into existing .stignore content.
     * Existing user rules are preserved; duplicate active patterns and duplicate comment headers are skipped.
     */
    @NonNull
    public static MergeResult mergeIgnorePatterns(@Nullable String existingContent,
                                                  @NonNull String[] presetLines) {
        List<String> resultLines = new ArrayList<>();
        Set<String> existingTrimmed = new HashSet<>();

        if (!TextUtils.isEmpty(existingContent)) {
            String[] existingLines = existingContent.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1);
            for (String line : existingLines) {
                resultLines.add(line);
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    existingTrimmed.add(trimmed);
                }
            }
            // Trim trailing blank lines before appending so output stays tidy.
            while (!resultLines.isEmpty() && resultLines.get(resultLines.size() - 1).trim().isEmpty()) {
                resultLines.remove(resultLines.size() - 1);
            }
        }

        List<String> linesToAdd = new ArrayList<>();
        int addedActivePatterns = 0;
        for (String rawLine : presetLines) {
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty() || existingTrimmed.contains(trimmed)) {
                continue;
            }
            linesToAdd.add(rawLine);
            existingTrimmed.add(trimmed);
            if (!trimmed.startsWith("//")) {
                addedActivePatterns++;
            }
        }

        // Only append if at least one non-comment rule is missing.
        if (addedActivePatterns == 0) {
            return new MergeResult(existingContent == null ? "" : existingContent, 0);
        }

        if (!resultLines.isEmpty()) {
            resultLines.add("");
        }
        resultLines.addAll(linesToAdd);

        return new MergeResult(TextUtils.join("\n", resultLines), addedActivePatterns);
    }

    /**
     * Opens the given vault folder in Obsidian using the obsidian://open?vault=<name> URI scheme.
     */
    public static void openVaultInObsidian(@NonNull Context context, @Nullable String folderPath) {
        if (TextUtils.isEmpty(folderPath)) {
            Toast.makeText(context, R.string.obsidian_open_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        String vaultName = new File(folderPath).getName();
        if (TextUtils.isEmpty(vaultName)) {
            Toast.makeText(context, R.string.obsidian_open_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        Uri obsidianUri = new Uri.Builder()
                .scheme("obsidian")
                .authority("open")
                .appendQueryParameter("vault", vaultName)
                .build();

        Intent intent = new Intent(Intent.ACTION_VIEW, obsidianUri);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "Obsidian app not installed or unable to handle obsidian:// URI", e);
            Toast.makeText(context, R.string.obsidian_not_installed, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Resolves a relative conflict file path safely inside the given folder root.
     * Returns null if the resolved path escapes the folder root or does not exist.
     */
    @Nullable
    public static File resolveConflictFile(@NonNull String folderPath, @NonNull String relativePath) {
        try {
            File rootDir = new File(folderPath).getCanonicalFile();
            File candidate = new File(rootDir, relativePath).getCanonicalFile();
            String rootPrefix = rootDir.getPath();
            if (!rootPrefix.endsWith(File.separator)) {
                rootPrefix += File.separator;
            }
            if (!candidate.getPath().startsWith(rootPrefix) || !candidate.isFile()) {
                return null;
            }
            return candidate;
        } catch (IOException e) {
            Log.w(TAG, "Failed to resolve conflict file path: " + relativePath, e);
            return null;
        }
    }

    /**
     * Opens the Android share sheet for a single file using FileProvider.
     */
    public static void shareFile(@NonNull Context context, @NonNull File file) {
        try {
            Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".provider", file);
            String extension = MimeTypeMap.getFileExtensionFromUrl(file.getName());
            String mimeType = FileUtils.getMimeTypeFromFileExtension(extension);
            if (TextUtils.isEmpty(mimeType)) {
                mimeType = "*/*";
            }

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType(mimeType);
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.conflict_action_share)));
        } catch (Exception e) {
            Log.e(TAG, "Failed to share file: " + file.getAbsolutePath(), e);
            Toast.makeText(context, R.string.open_file_no_compatible_app, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Produces a safe Markdown filename from a shared intent subject/title.
     */
    @NonNull
    public static String sanitizeNoteFileName(@Nullable String subject) {
        String baseName = subject == null ? "" : subject.trim();
        baseName = INVALID_FILENAME_CHARS.matcher(baseName).replaceAll(" ");
        baseName = MULTIPLE_SPACES.matcher(baseName).replaceAll(" ").trim();
        // Avoid trailing dots/spaces which break Windows/Android sync targets.
        while (baseName.endsWith(".") || baseName.endsWith(" ")) {
            baseName = baseName.substring(0, baseName.length() - 1);
        }
        if (baseName.length() > 80) {
            baseName = baseName.substring(0, 80).trim();
        }
        if (TextUtils.isEmpty(baseName)) {
            SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US);
            baseName = "Shared Note " + df.format(new Date());
        }
        if (!baseName.toLowerCase(Locale.ROOT).endsWith(".md")) {
            baseName += ".md";
        }
        return baseName;
    }

    /**
     * Formats shared plain text or URL content as a clean Obsidian-friendly Markdown note.
     */
    @NonNull
    public static String formatSharedTextAsMarkdown(@Nullable String subject, @NonNull String text) {
        String trimmedSubject = subject == null ? "" : subject.trim();
        String trimmedText = text.trim();
        SimpleDateFormat isoDate = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);

        StringBuilder sb = new StringBuilder();
        sb.append("---\n");
        sb.append("created: ").append(isoDate.format(new Date())).append("\n");
        sb.append("source: syncthing-share\n");
        sb.append("---\n\n");

        if (!TextUtils.isEmpty(trimmedSubject) && !trimmedSubject.equals(trimmedText)) {
            sb.append("# ").append(trimmedSubject).append("\n\n");
        }

        if (HTTP_URL.matcher(trimmedText).matches()) {
            String linkLabel = TextUtils.isEmpty(trimmedSubject) ? trimmedText : trimmedSubject;
            sb.append("[").append(linkLabel).append("](").append(trimmedText).append(")\n");
        } else {
            sb.append(trimmedText).append("\n");
        }
        return sb.toString();
    }
}
