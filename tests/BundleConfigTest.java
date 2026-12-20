package dev.victorious.dreamos.host;

/** Pure-JVM unit tests for BundleConfig parsing and edition helpers. */
public final class BundleConfigTest {
    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    public static void main(String[] args) {
        BundleConfig def = BundleConfig.defaults();
        check("0.5.0".equals(def.version), "default version");
        check("dual".equals(def.edition), "default edition");
        check(!def.romEmbedded, "default romEmbedded=false");
        check(def.hasStandard() && def.hasRooted() && def.isDual(), "default dual flags");
        check(def.romSize == RomCheck.SIZE, "default romSize");

        BundleConfig fromNull = BundleConfig.parse(null);
        check("dual".equals(fromNull.edition) && !fromNull.romEmbedded, "null stream fallback");

        BundleConfig fromNullStr = BundleConfig.parseString(null);
        check("dual".equals(fromNullStr.edition) && !fromNullStr.romEmbedded, "null string fallback");

        BundleConfig dualEmbedded = BundleConfig.parseString(
                "dreamos.version=0.5.0\n"
                + "edition=dual\n"
                + "rom.embedded=true\n"
                + "rom.asset=dreamos/rom/dreamos-android15.7z\n"
                + "rom.filename=dreamos-android15.7z\n"
                + "rom.size=857353983\n"
                + "rom.sha256=" + RomCheck.DIGEST + "\n");
        check(dualEmbedded.romEmbedded, "dual embedded flag");
        check("dreamos/rom/dreamos-android15.7z".equals(dualEmbedded.romAsset), "dual romAsset");
        check(dualEmbedded.hasStandard() && dualEmbedded.hasRooted() && dualEmbedded.isDual(), "dual flags");

        BundleConfig standardOnly = BundleConfig.parseString(
                "edition=STANDARD\nrom.embedded=true\n");
        check("standard".equals(standardOnly.edition), "standard normalized");
        check(standardOnly.hasStandard(), "standard hasStandard");
        check(!standardOnly.hasRooted(), "standard !hasRooted");
        check(!standardOnly.isDual(), "standard !isDual");
        check(standardOnly.romEmbedded, "standard romEmbedded");
        check(BundleConfig.DEFAULT_ROM_ASSET.equals(standardOnly.romAsset), "default asset when embedded");

        BundleConfig rootedOnly = BundleConfig.parseString(
                "edition=rooted\nrom.embedded=false\nrom.size=notanumber\n");
        check("rooted".equals(rootedOnly.edition), "rooted edition");
        check(!rootedOnly.hasStandard(), "rooted !hasStandard");
        check(rootedOnly.hasRooted(), "rooted hasRooted");
        check(!rootedOnly.isDual(), "rooted !isDual");
        check(!rootedOnly.romEmbedded, "rooted !romEmbedded");
        check("".equals(rootedOnly.romAsset), "empty romAsset when not embedded");
        check(rootedOnly.romSize == RomCheck.SIZE, "malformed romSize falls back");

        BundleConfig unknown = BundleConfig.parseString("edition=mystery\nrom.size=-5\n");
        check("dual".equals(unknown.edition), "unknown edition falls back to dual");
        check(unknown.romSize == RomCheck.SIZE, "negative romSize falls back");

        System.out.println("BundleConfigTest: all checks passed");
    }
}
