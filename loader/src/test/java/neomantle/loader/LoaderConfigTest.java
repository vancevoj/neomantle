package neomantle.loader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoaderConfigTest {
    @Test
    void missingFileMeansOnAndIsNeverCreated(@TempDir Path config) {
        assertEquals(LoaderConfig.defaults(), LoaderConfig.load(config));
        assertTrue(LoaderConfig.defaults().officialMantle());
        assertFalse(Files.exists(config.resolve(LoaderConfig.FILE_NAME)));
        assertEquals(LoaderConfig.defaults(), LoaderConfig.load(config.resolve("does-not-exist")));
    }

    @Test
    void readsOfficialMantle(@TempDir Path config) throws IOException {
        Files.writeString(config.resolve(LoaderConfig.FILE_NAME), "# leave Slime Knights' Mantle alone\nofficial_mantle = false\n");
        LoaderConfig c = LoaderConfig.load(config);
        assertFalse(c.officialMantle());
        assertNull(c.problem());
        assertTrue(LoaderConfig.parse("official_mantle = true").officialMantle());
        assertTrue(LoaderConfig.parse("something_else = 1").officialMantle());
        assertNull(LoaderConfig.parse("").problem());
    }

    @Test
    void badFilesFallBackToOn() {
        LoaderConfig wrongType = LoaderConfig.parse("official_mantle = \"no\"");
        assertTrue(wrongType.officialMantle());
        assertNotNull(wrongType.problem());
        LoaderConfig broken = LoaderConfig.parse("official_mantle = [[[");
        assertTrue(broken.officialMantle());
        assertTrue(broken.problem().startsWith("is not valid TOML"), broken.problem());
    }

    @Test
    void launchFlag() {
        assertTrue(LoaderConfig.flagOff("false"));
        assertTrue(LoaderConfig.flagOff(" FALSE "));
        assertFalse(LoaderConfig.flagOff(null));
        assertFalse(LoaderConfig.flagOff("true"));
        assertFalse(LoaderConfig.flagOff(""));
    }

    @Test
    void textIsSafeForFml() {
        String s = LoaderText.configProblem("is not valid TOML (expected '=' at {line 1}, 100%s)");
        assertFalse(s.contains("'"), s);
        assertFalse(s.contains("{"), s);
        assertFalse(s.contains("%s"), s);
        assertTrue(s.startsWith("config/neomantle-loader.toml "), s);
    }
}
