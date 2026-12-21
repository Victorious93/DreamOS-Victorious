package dev.victorious.dreamos.host;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.os.Build;
import android.os.StatFs;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

import dev.victorious.tools.BugReport;
import dev.victorious.tools.Theme;

/**
 * Host Pre-Flight Check for the Dual-ROM Boot Hub. Read-only: it checks the phone (Android version,
 * ARM64, memory, free storage), this app's engine package, the bundled editions and the built-in ROM.
 * It never writes, installs, unpacks, runs other programs or sends anything off the device.
 */
final class HostSelfCheck {
    private HostSelfCheck() {}

    interface Progress { void update(int percent); }

    /** Streams the built-in ROM and compares size and SHA-256 with the bundle. Returns a BugReport status. */
    static String[] verifyEmbeddedRom(Activity a, BundleConfig b, Progress progress) {
        if (!b.romEmbedded) return new String[]{BugReport.INFO, "not built in (external ROM mode)"};
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException e) { return new String[]{BugReport.WARN, "SHA-256 unavailable"}; }
        long total = 0;
        int last = -1;
        byte[] buf = new byte[262144];
        try (InputStream in = a.getAssets().open(b.romAsset)) {
            for (int n; (n = in.read(buf)) != -1;) {
                md.update(buf, 0, n);
                total += n;
                if (total > b.romSize) break;
                if (progress != null && b.romSize > 0) {
                    int pct = (int) Math.min(100, total * 100 / b.romSize);
                    if (pct != last) { last = pct; progress.update(pct); }
                }
            }
        } catch (IOException | RuntimeException e) {
            return new String[]{BugReport.FAIL, "built-in ROM missing or unreadable (" + b.romAsset + ")"};
        }
        StringBuilder hex = new StringBuilder();
        for (byte x : md.digest()) hex.append(String.format(Locale.ROOT, "%02x", x & 255));
        if (total != b.romSize) return new String[]{BugReport.FAIL, "size " + total + " bytes, expected " + b.romSize};
        if (!b.romSha256.equalsIgnoreCase(hex.toString())) return new String[]{BugReport.FAIL, "SHA-256 differs from the pinned build 20030"};
        return new String[]{BugReport.OK, b.romFilename + " · " + PreFlight.mib(total) + " · SHA-256 matches build 20030"};
    }

    static BugReport run(Activity a, BundleConfig b, String[] rom) {
        BugReport r = new BugReport("DreamOS Pre-Flight Check · Host " + b.version + " · " + b.editionLabel());
        PackageManager pm = a.getPackageManager();

        r.section("PHONE");
        r.add(PreFlight.apiStatus(Build.VERSION.SDK_INT), "Android version",
                Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
                + (Build.VERSION.SDK_INT < PreFlight.MIN_SDK ? " · VMOS+ needs Android 8.0 or newer" : ""));
        String[] abis = Build.SUPPORTED_ABIS;
        r.add(PreFlight.abiStatus(abis), "CPU ABIs",
                (abis == null || abis.length == 0 ? "unknown" : String.join(", ", abis))
                + (PreFlight.hasArm64(abis) ? "" : " · the Android 15 ROM needs arm64-v8a"));
        r.add(BugReport.INFO, "64-bit process", Build.SUPPORTED_64_BIT_ABIS != null && Build.SUPPORTED_64_BIT_ABIS.length > 0 ? "supported" : "not reported");
        r.add(BugReport.INFO, "Device model", Build.MANUFACTURER + " " + Build.MODEL);
        try {
            ActivityManager am = a.getSystemService(ActivityManager.class);
            ActivityManager.MemoryInfo ram = new ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(ram);
                r.add(ram.lowMemory ? BugReport.WARN : BugReport.OK, "Memory",
                        String.format(Locale.US, "%.2f of %.2f GiB available%s", ram.availMem / 1073741824.0,
                                ram.totalMem / 1073741824.0, ram.lowMemory ? " · low memory" : ""));
            } else r.add(BugReport.WARN, "Memory", "Android did not report memory");
        } catch (RuntimeException e) { r.add(BugReport.WARN, "Memory", "could not read"); }

        r.section("STORAGE");
        long free = -1;
        try { free = new StatFs(a.getFilesDir().getPath()).getAvailableBytes(); }
        catch (RuntimeException ignored) {}
        int vms = PreFlight.vmCount(b);
        r.add(PreFlight.storageStatus(free, b.romSize, vms), "Free internal storage",
                PreFlight.storageDetail(free, b.romSize, vms));

        r.section("ENGINE");
        String pkg = a.getPackageName();
        String version = null;
        long code = -1;
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, 0);
            version = pi.versionName;
            code = pi.getLongVersionCode();
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
        r.add(PreFlight.engineStatus(pkg, version), "App package",
                pkg + " " + (version == null ? "unknown" : version) + (code >= 0 ? " (" + code + ")" : "")
                + (PreFlight.ENGINE_PACKAGE.equals(pkg) && !PreFlight.ENGINE_VERSION.equals(version)
                    ? " · expected VMOS+ " + PreFlight.ENGINE_VERSION : ""));
        try {
            checkEngineScreen(a, r);
        } catch (RuntimeException e) { r.add(BugReport.WARN, "Engine screen", "could not check"); }

        r.section("DREAMOS BUNDLE");
        r.add(BugReport.INFO, "Edition", b.editionLabel());
        if (b.hasStandard()) checkAsset(a, r, "dreamos/DreamOS-Standard-0.5.0.apk", "Non-Rooted package");
        if (b.hasRooted()) checkAsset(a, r, "dreamos/DreamOS-Rooted-0.5.0-Magisk.zip", "Rooted package");
        if (b.romEmbedded) {
            r.add(BugReport.OK, "Built-in ROM", "packed inside this app as " + b.romFilename);
            r.add(rom == null ? BugReport.INFO : rom[0], "Built-in ROM integrity", rom == null ? "not checked" : rom[1]);
        } else {
            r.add(BugReport.INFO, "Built-in ROM", "not built in; use Get ROM or Check file, or build with DREAMOS_ROM");
        }
        r.add(BugReport.INFO, "ROM build", "Android 15 ARM64 build 20030 · " + PreFlight.mib(b.romSize));
        return r;
    }

    private static void checkEngineScreen(Activity a, BugReport r) {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .setClassName(PreFlight.ENGINE_PACKAGE, "com.vmos.plus.MainActivity");
        boolean found = a.getPackageManager().resolveActivity(i, 0) != null;
        r.add(found ? BugReport.OK : BugReport.FAIL, "Engine screen",
                found ? "VMOS+ MainActivity available for Launch Engine" : "VMOS+ MainActivity not found; Launch Engine will fail");
    }

    private static void checkAsset(Activity a, BugReport r, String path, String name) {
        long len = -1;
        try (AssetFileDescriptor fd = a.getAssets().openFd(path)) {
            len = fd.getLength();
        } catch (IOException | RuntimeException e) {
            try (InputStream in = a.getAssets().open(path)) {
                long t = 0; byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) != -1;) t += n;
                len = t;
            } catch (IOException | RuntimeException e2) { len = -1; }
        }
        r.add(len > 0 ? BugReport.OK : BugReport.FAIL, name, len > 0 ? PreFlight.mib(len) + " bundled" : "missing from this app");
    }

    static int color(String status) {
        switch (status) {
            case BugReport.OK: return Theme.OK;
            case BugReport.WARN: return Theme.WARN;
            case BugReport.FAIL: return Theme.FAIL;
            default: return Theme.CYAN;
        }
    }

    /** Dark neon result dialog with OK/WARN/FAIL/INFO badges, Copy report and Run again. */
    static void showResult(Activity a, BugReport report, Runnable again) {
        if (a.isFinishing() || a.isDestroyed()) return;
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(Theme.BG);
        int pad = Math.round(16 * d);
        body.setPadding(pad, pad, pad, pad);
        TextView sum = new TextView(a);
        sum.setText(report.summary());
        sum.setTextColor(report.count(BugReport.FAIL) > 0 ? Theme.FAIL : report.count(BugReport.WARN) > 0 ? Theme.WARN : Theme.OK);
        sum.setTextSize(14);
        body.addView(sum);
        for (String[] row : report.rows()) {
            if ("#".equals(row[0])) {
                TextView s = new TextView(a);
                s.setText(row[1]); s.setTextColor(Theme.MAGENTA); s.setTextSize(12); s.setLetterSpacing(0.12f);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                sp.topMargin = Math.round(12 * d);
                body.addView(s, sp);
                continue;
            }
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(Math.round(10 * d), Math.round(6 * d), Math.round(10 * d), Math.round(6 * d));
            line.setBackground(Theme.panel(a, Theme.CARD, Theme.LINE));
            line.addView(Theme.pill(a, row[0], color(row[0])));
            TextView text = new TextView(a);
            text.setText(row[1] + "\n" + row[2]); text.setTextColor(Theme.TEXT); text.setTextSize(13);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMarginStart(Math.round(10 * d));
            line.addView(text, lp);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
            rowLp.topMargin = Math.round(4 * d);
            body.addView(line, rowLp);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(Theme.BG);
        scroll.addView(body);
        AlertDialog dialog = Theme.dialog(a).setTitle("Pre-Flight Check").setView(scroll)
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy report", null)
                .setNegativeButton("Run again", null).create();
        Theme.show(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            ClipboardManager clip = a.getSystemService(ClipboardManager.class);
            if (clip == null) { Toast.makeText(a, "Clipboard unavailable", Toast.LENGTH_SHORT).show(); return; }
            clip.setPrimaryClip(ClipData.newPlainText("DreamOS pre-flight report", report.text()));
            Toast.makeText(a, "Pre-flight report copied. Paste it into chat.", Toast.LENGTH_LONG).show();
        });
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> { dialog.dismiss(); again.run(); });
    }
}
