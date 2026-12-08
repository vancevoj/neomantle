package neomantle.loader;

import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The candidate step against stand ins for FML's launch context (the located set) and discovery pipeline, with real
 * jars on disk: what is added, what is marked located, and that a second copy of the step (the Neo Tinkers'
 * experimental shell runs the same scan) never moves official Mantle twice.
 */
class OfficialMantleRunTest {
    /** FML's located set: service layer jars are in it from the start. */
    static final class Launch {
        final Set<Path> located = new HashSet<>();
        final List<Path> added = new ArrayList<>();
        final List<ModLoadingIssue> issues = new ArrayList<>();

        ILaunchContext context() {
            return (ILaunchContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ILaunchContext.class}, (proxy, m, args) -> switch (m.getName()) {
                case "isLocated" -> located.contains(args[0]);
                case "addLocated" -> located.add((Path) args[0]);
                case "toString" -> "test launch context";
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }

        IDiscoveryPipeline pipeline() {
            return (IDiscoveryPipeline) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{IDiscoveryPipeline.class}, (proxy, m, args) -> switch (m.getName()) {
                case "readModFile" -> modFile(((cpw.mods.jarhandling.JarContents) args[0]).getPrimaryPath());
                case "addModFile" -> added.add((Path) ((IModFile) args[0]).getFilePath());
                case "addIssue" -> issues.add((ModLoadingIssue) args[0]);
                case "toString" -> "test pipeline";
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }

        IModFile modFile(Path path) {
            return (IModFile) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{IModFile.class}, (proxy, m, args) -> switch (m.getName()) {
                case "getFilePath" -> path;
                case "toString" -> "mod file " + path;
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }
    }

    static Path jar(Path dir, String name, Map<String, byte[]> entries) throws IOException {
        Path p = dir.resolve(name);
        Files.write(p, OfficialMantleTest.zip(entries));
        return p;
    }

    static Map<String, byte[]> modJar(String toml, String className, byte[] classBytes) {
        Map<String, byte[]> e = new LinkedHashMap<>();
        e.put("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        e.put("META-INF/neoforge.mods.toml", toml.getBytes(StandardCharsets.UTF_8));
        e.put(className, classBytes);
        return e;
    }

    record Game(Path game, Path mods, Path loader, Path official, Path ceramics) {
    }

    static Game game(Path tmp) throws IOException {
        Path game = tmp.resolve("game");
        Path mods = Files.createDirectories(game.resolve("mods"));
        // the outer Neo Mantle jar carries a copy of the mod's toml for launchers; FML has located it as a service jar
        Path loader = jar(mods, "NeoMantle-1.21.1-1.21.0-v29.jar", modJar(OfficialMantleTest.NEO_TOML, "neomantle/loader/LoaderLocator.class", OfficialMantleTest.sampleClass()));
        Path official = jar(mods, "Mantle-1.21.1-1.12.35.jar", modJar(OfficialMantleTest.OFFICIAL_TOML, "slimeknights/mantle/Sample.class", OfficialMantleTest.sampleClass()));
        Path ceramics = jar(mods, "Ceramics-1.21.1-1.9.0.jar", modJar(OfficialMantleTest.CERAMICS_TOML, "slimeknights/mantle/Sample.class", OfficialMantleTest.sampleClass()));
        jar(mods, "unrelated.jar", modJar("[[mods]]\nmodId=\"unrelated\"\n", "a/B.class", OfficialMantleTest.sampleClass()));
        return new Game(game, mods, loader, official, ceramics);
    }

    @Test
    void movesOfficialMantleAndItsModsOnce(@TempDir Path tmp) throws IOException {
        Game g = game(tmp);
        Launch launch = new Launch();
        launch.located.add(g.loader());

        List<Path> taken = OfficialMantle.run(launch.context(), launch.pipeline(), g.mods(), g.game());
        assertEquals(List.of(g.official(), g.ceramics()), taken);
        assertTrue(launch.located.containsAll(List.of(g.loader(), g.official(), g.ceramics())));
        assertEquals(2, launch.added.size(), launch.added.toString());
        Path cache = OfficialMantle.cacheDir(g.game());
        for (Path p : launch.added) {
            assertTrue(p.startsWith(cache), p.toString());
            try (ZipFile z = new ZipFile(p.toFile())) {
                String toml = new String(z.getInputStream(z.getEntry("META-INF/neoforge.mods.toml")).readAllBytes(), StandardCharsets.UTF_8);
                assertTrue(toml.contains("mantle_official"), toml);
                assertTrue(z.getEntry("slimeknights/mantle_official/Sample.class") != null);
            }
        }
        assertTrue(launch.issues.isEmpty(), launch.issues.toString());

        // the second copy of the step in the same launch (the Neo Tinkers' shell scans the same way) finds nothing
        assertFalse(OfficialMantle.scan(g.mods(), launch.context()::isLocated).active());
        assertEquals(List.of(), OfficialMantle.run(launch.context(), launch.pipeline(), g.mods(), g.game()));
        assertEquals(2, launch.added.size(), "no second mantle_official");
    }

    @Test
    void skipsWhenTheOtherCopyActedFirst(@TempDir Path tmp) throws IOException {
        Game g = game(tmp);
        Launch launch = new Launch();
        launch.located.addAll(List.of(g.loader(), g.official(), g.ceramics()));
        assertEquals(List.of(), OfficialMantle.run(launch.context(), launch.pipeline(), g.mods(), g.game()));
        assertTrue(launch.added.isEmpty());
        assertFalse(Files.exists(OfficialMantle.cacheDir(g.game())), "nothing is written when there is nothing to do");
    }

    @Test
    void nextLaunchUsesTheCacheAndPrunesOldEntries(@TempDir Path tmp) throws IOException {
        Game g = game(tmp);
        Launch first = new Launch();
        OfficialMantle.run(first.context(), first.pipeline(), g.mods(), g.game());
        Path cache = OfficialMantle.cacheDir(g.game());
        Path stale = Files.createDirectories(cache.resolve("0123456789abcdef"));
        Files.writeString(stale.resolve("Old.jar"), "x");
        Path keepOther = Files.createDirectories(cache.resolve("not-a-hash"));
        FileTime before = Files.getLastModifiedTime(first.added.get(0));

        Launch second = new Launch();
        OfficialMantle.run(second.context(), second.pipeline(), g.mods(), g.game());
        assertEquals(first.added, second.added);
        assertEquals(before, Files.getLastModifiedTime(second.added.get(0)), "taken from the cache, not rewritten");
        assertFalse(Files.exists(stale), "cache of a jar that is gone is removed");
        assertTrue(Files.exists(keepOther), "only 16 hex digit folders are touched");
    }

    @Test
    void brokenOfficialMantleIsLeftToNeoForge(@TempDir Path tmp) throws IOException {
        Game g = game(tmp);
        jar(g.mods(), g.official().getFileName().toString(), modJar(OfficialMantleTest.OFFICIAL_TOML, "slimeknights/mantle/Broken.class", new byte[]{1, 2, 3, 4}));
        Launch launch = new Launch();
        launch.located.add(g.loader());
        assertEquals(List.of(), OfficialMantle.run(launch.context(), launch.pipeline(), g.mods(), g.game()));
        assertTrue(launch.added.isEmpty());
        assertEquals(Set.of(g.loader()), launch.located, "official Mantle and Ceramics stay with ModsFolderLocator");
        assertEquals(1, launch.issues.size());
        assertEquals(ModLoadingIssue.Severity.WARNING, launch.issues.get(0).severity());
        assertTrue(launch.issues.get(0).translationKey().startsWith("Neo Mantle could not load Slime Knights\u2019 Mantle"), launch.issues.get(0).translationKey());
    }

    @Test
    void withoutOfficialMantleNothingHappens(@TempDir Path tmp) throws IOException {
        Game g = game(tmp);
        Files.delete(g.official());
        Launch launch = new Launch();
        launch.located.add(g.loader());
        assertEquals(List.of(), OfficialMantle.run(launch.context(), launch.pipeline(), g.mods(), g.game()));
        assertTrue(launch.added.isEmpty());
        assertTrue(launch.issues.isEmpty());
        assertEquals(Set.of(g.loader()), launch.located);
    }
}
