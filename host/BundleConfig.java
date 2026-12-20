package dev.victorious.dreamos.host;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

/** Runtime metadata loaded from assets/dreamos/bundle.properties. Pure Java for JVM unit tests. */
final class BundleConfig {
    static final String ASSET_PATH = "dreamos/bundle.properties";
    static final String DEFAULT_VERSION = "0.5.0";
    static final String DEFAULT_EDITION = "dual";
    static final String DEFAULT_ROM_ASSET = "dreamos/rom/dreamos-android15.7z";
    static final String DEFAULT_ROM_FILENAME = "dreamos-android15.7z";

    final String version;
    final String edition;
    final boolean romEmbedded;
    final String romAsset;
    final String romFilename;
    final long romSize;
    final String romSha256;

    BundleConfig(String version, String edition, boolean romEmbedded,
                 String romAsset, String romFilename, long romSize, String romSha256) {
        this.version = nonEmpty(version, DEFAULT_VERSION);
        this.edition = normalizeEdition(edition);
        this.romEmbedded = romEmbedded;
        this.romAsset = romEmbedded ? nonEmpty(romAsset, DEFAULT_ROM_ASSET) : "";
        this.romFilename = nonEmpty(romFilename, DEFAULT_ROM_FILENAME);
        this.romSize = romSize > 0 ? romSize : RomCheck.SIZE;
        this.romSha256 = nonEmpty(romSha256, RomCheck.DIGEST);
    }

    static BundleConfig defaults() {
        return new BundleConfig(
                DEFAULT_VERSION, DEFAULT_EDITION, false,
                "", DEFAULT_ROM_FILENAME, RomCheck.SIZE, RomCheck.DIGEST);
    }

    static BundleConfig parse(InputStream in) {
        if (in == null) {
            return defaults();
        }
        Properties props = new Properties();
        try {
            props.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return defaults();
        }
        String version = props.getProperty("dreamos.version", DEFAULT_VERSION);
        String edition = props.getProperty("edition", DEFAULT_EDITION);
        boolean embedded = "true".equalsIgnoreCase(trimOrEmpty(props.getProperty("rom.embedded")));
        String romAsset = props.getProperty("rom.asset", embedded ? DEFAULT_ROM_ASSET : "");
        String romFilename = props.getProperty("rom.filename", DEFAULT_ROM_FILENAME);
        long romSize = parsePositiveLong(props.getProperty("rom.size"), RomCheck.SIZE);
        String romSha = props.getProperty("rom.sha256", RomCheck.DIGEST);
        return new BundleConfig(version, edition, embedded, romAsset, romFilename, romSize, romSha);
    }

    static BundleConfig parseString(String text) {
        if (text == null) {
            return defaults();
        }
        return parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    boolean hasStandard() {
        return "dual".equals(edition) || "standard".equals(edition);
    }

    boolean hasRooted() {
        return "dual".equals(edition) || "rooted".equals(edition);
    }

    boolean isDual() {
        return "dual".equals(edition);
    }

    String editionLabel() {
        if ("standard".equals(edition)) {
            return "Non-Rooted (Standard)";
        }
        if ("rooted".equals(edition)) {
            return "Rooted (Magisk)";
        }
        return "Dual ROM (Non-Rooted + Rooted)";
    }

    private static String normalizeEdition(String raw) {
        String s = trimOrEmpty(raw).toLowerCase(Locale.ROOT);
        if ("standard".equals(s) || "rooted".equals(s) || "dual".equals(s)) {
            return s;
        }
        return DEFAULT_EDITION;
    }

    private static String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private static String nonEmpty(String s, String fallback) {
        String t = trimOrEmpty(s);
        return t.isEmpty() ? fallback : t;
    }

    private static long parsePositiveLong(String s, long fallback) {
        if (s == null) {
            return fallback;
        }
        try {
            long value = Long.parseLong(s.trim());
            return value > 0 ? value : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
