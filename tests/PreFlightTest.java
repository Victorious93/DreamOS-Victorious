package dev.victorious.dreamos.host;

/** Pure-JVM unit tests for the host Pre-Flight Check decision logic. */
public final class PreFlightTest {
    private static int passed;
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
        passed++;
    }

    public static void main(String[] args) {
        long rom = RomCheck.SIZE;
        long gib = 1024L * PreFlight.MIB;

        check(PreFlight.hasArm64(new String[]{"arm64-v8a", "armeabi-v7a"}), "arm64 detected");
        check(!PreFlight.hasArm64(new String[]{"armeabi-v7a"}), "32-bit only");
        check(!PreFlight.hasArm64(null), "null abis");
        check("OK".equals(PreFlight.abiStatus(new String[]{"arm64-v8a"})), "abi ok");
        check("FAIL".equals(PreFlight.abiStatus(new String[]{"x86_64"})), "abi fail");
        check("WARN".equals(PreFlight.abiStatus(new String[0])), "abi empty warn");
        check("WARN".equals(PreFlight.abiStatus(null)), "abi null warn");

        check("FAIL".equals(PreFlight.apiStatus(25)), "api 25 fail");
        check("OK".equals(PreFlight.apiStatus(26)), "api 26 ok");
        check("OK".equals(PreFlight.apiStatus(36)), "api 36 ok");

        check(PreFlight.saveMinimum(rom) == rom + 512L * PreFlight.MIB, "save minimum");
        check(PreFlight.saveMinimum(-5) == 512L * PreFlight.MIB, "negative rom size");
        check(PreFlight.importRecommended(rom, 2) >= PreFlight.DUAL_RECOMMENDED, "dual at least 2.5 GiB");
        check(PreFlight.DUAL_RECOMMENDED == 5L * gib / 2L, "2.5 GiB constant");
        check(PreFlight.importRecommended(rom, 2) == rom * 3 + 512L * PreFlight.MIB, "dual estimate ~2.9 GiB");
        check(PreFlight.importRecommended(rom, 1) == rom * 2 + 512L * PreFlight.MIB, "single estimate");
        check(PreFlight.importRecommended(rom, 0) == PreFlight.importRecommended(rom, 1), "zero vms treated as one");

        check(PreFlight.vmCount(BundleConfig.defaults()) == 2, "default dual vms");
        check(PreFlight.vmCount(null) == 2, "null bundle vms");
        check(PreFlight.vmCount(BundleConfig.parseString("edition=standard\n")) == 1, "standard vms");
        check(PreFlight.vmCount(BundleConfig.parseString("edition=rooted\n")) == 1, "rooted vms");

        check("WARN".equals(PreFlight.storageStatus(-1, rom, 2)), "unreadable storage warn");
        check("FAIL".equals(PreFlight.storageStatus(rom, rom, 2)), "rom-sized free fails");
        check("FAIL".equals(PreFlight.storageStatus(PreFlight.saveMinimum(rom) - 1, rom, 1)), "below save minimum fails");
        check("WARN".equals(PreFlight.storageStatus(PreFlight.saveMinimum(rom), rom, 2)), "save ok but import tight warns");
        check("WARN".equals(PreFlight.storageStatus(2 * gib, rom, 2)), "2 GiB warns for dual");
        check("OK".equals(PreFlight.storageStatus(PreFlight.importRecommended(rom, 2), rom, 2)), "recommended ok");
        check("OK".equals(PreFlight.storageStatus(8 * gib, rom, 2)), "8 GiB ok");
        check(PreFlight.storageDetail(2 * gib, rom, 2).contains("importing may run out"), "warn detail explains");
        check(PreFlight.storageDetail(-1, rom, 1).startsWith("could not read"), "unknown detail");
        check("2.00 GiB".equals(PreFlight.mib(2 * gib)), "mib gib format");
        check("512 MiB".equals(PreFlight.mib(512L * PreFlight.MIB)), "mib format");
        check("unknown".equals(PreFlight.mib(-1)), "mib unknown");

        check("OK".equals(PreFlight.engineStatus("com.vmos.plus", "1.2.3.3")), "engine ok");
        check("WARN".equals(PreFlight.engineStatus("com.vmos.plus", "1.2.4")), "engine version warn");
        check("WARN".equals(PreFlight.engineStatus("com.vmos.plus", null)), "engine null version warn");
        check("WARN".equals(PreFlight.engineStatus("other.app", "1.2.3.3")), "engine package warn");

        System.out.println("PreFlightTest: passed " + passed + " checks");
    }
}
