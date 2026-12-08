package neomantle.loader;

import neomantle.loader.toml.Toml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * config/neomantle-loader.toml, read only: Neo Mantle never creates or changes it, and a missing file means the
 * defaults. A file that cannot be read never stops the game: defaults are used and {@link #problem()} says why.
 *
 * @param officialMantle true: Slime Knights' Mantle, when installed, loads next to Neo Mantle as mantle_official for
 *                       the mods that need it
 * @param problem        null when the file is missing or was read cleanly
 */
record LoaderConfig(boolean officialMantle, String problem) {
    static final String FILE_NAME = "neomantle-loader.toml";
    /** Launch flag that leaves official Mantle to NeoForge for one launch: -Dneomantle.officialMantle=false */
    static final String OFFICIAL_MANTLE_FLAG = "neomantle.officialMantle";

    static LoaderConfig defaults() {
        return new LoaderConfig(true, null);
    }

    /** The launch flag wins over the file: -Dneomantle.officialMantle=false switches the step off. */
    static boolean flagOff(String flagValue) {
        return flagValue != null && flagValue.trim().equalsIgnoreCase("false");
    }

    static LoaderConfig load(Path configDir) {
        Path file = configDir.resolve(FILE_NAME);
        if (!Files.exists(file)) {
            return defaults();
        }
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            return new LoaderConfig(true, "could not be read (" + e.getMessage() + ")");
        }
    }

    static LoaderConfig parse(String text) {
        Map<String, Object> t;
        try {
            t = Toml.parse(text);
        } catch (Toml.TomlException e) {
            return new LoaderConfig(true, "is not valid TOML (" + e.getMessage() + ")");
        }
        Object v = t.get("official_mantle");
        if (v == null) {
            return defaults();
        }
        if (v instanceof Boolean b) {
            return new LoaderConfig(b, null);
        }
        return new LoaderConfig(true, "has an invalid value: official_mantle must be true or false");
    }
}
