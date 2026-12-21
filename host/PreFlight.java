package dev.victorious.dreamos.host;

import java.util.Locale;

/**
 * Pure decision logic for the host Pre-Flight Check. No Android imports, so it runs in JVM tests.
 * The check is read-only: it never writes, installs or unpacks anything.
 */
final class PreFlight {
    private PreFlight() {}

    static final long MIB = 1024L * 1024L;
    /** VMOS+ 1.2.3.3 host minimum (minSdk 26 = Android 8.0). */
    static final int MIN_SDK = 26;
    static final String ENGINE_PACKAGE = "com.vmos.plus";
    static final String ENGINE_VERSION = "1.2.3.3";
    /** Extra free space kept for VMOS+ itself and normal phone use. */
    static final long HEADROOM = 512L * MIB;
    /** Recommended free space for the dual build (two Android 15 VMs). */
    static final long DUAL_RECOMMENDED = 5L * 1024L * MIB / 2L;

    static String mib(long bytes) {
        if (bytes < 0) return "unknown";
        double m = bytes / (double) MIB;
        if (m >= 1024) return String.format(Locale.US, "%.2f GiB", m / 1024.0);
        return String.format(Locale.US, "%.0f MiB", m);
    }

    static boolean hasArm64(String[] abis) {
        if (abis == null) return false;
        for (String a : abis) if ("arm64-v8a".equals(a)) return true;
        return false;
    }

    static String abiStatus(String[] abis) {
        if (abis == null || abis.length == 0) return "WARN";
        return hasArm64(abis) ? "OK" : "FAIL";
    }

    static String apiStatus(int sdk) {
        if (sdk < MIN_SDK) return "FAIL";
        return "OK";
    }

    /** Space needed to save the built-in ROM once, plus headroom. */
    static long saveMinimum(long romSize) {
        return Math.max(0, romSize) + HEADROOM;
    }

    /**
     * Space recommended before importing: the saved .7z copy plus roughly one unpacked copy per VM.
     * Dual builds plan for two VMs and never recommend less than 2.5 GiB.
     */
    static long importRecommended(long romSize, int vms) {
        long size = Math.max(0, romSize);
        int count = Math.max(1, vms);
        long estimate = size * (count + 1L) + HEADROOM;
        return count >= 2 ? Math.max(DUAL_RECOMMENDED, estimate) : estimate;
    }

    static int vmCount(BundleConfig b) {
        if (b == null) return 2;
        return b.isDual() ? 2 : 1;
    }

    /** free &lt; 0 means storage could not be read. */
    static String storageStatus(long free, long romSize, int vms) {
        if (free < 0) return "WARN";
        if (free < saveMinimum(romSize)) return "FAIL";
        if (free < importRecommended(romSize, vms)) return "WARN";
        return "OK";
    }

    static String storageDetail(long free, long romSize, int vms) {
        String need = "save needs about " + mib(saveMinimum(romSize)) + "; "
                + vms + (vms == 1 ? " VM import" : " VM imports") + " recommend "
                + mib(importRecommended(romSize, vms));
        if (free < 0) return "could not read free space; " + need;
        String s = mib(free) + " free; " + need;
        if (free < saveMinimum(romSize)) return s + ". Free space before saving the ROM.";
        if (free < importRecommended(romSize, vms)) return s + ". Enough to save the ROM, but importing may run out of space.";
        return s;
    }

    static String engineStatus(String packageName, String versionName) {
        if (!ENGINE_PACKAGE.equals(packageName)) return "WARN";
        return ENGINE_VERSION.equals(versionName) ? "OK" : "WARN";
    }
}
