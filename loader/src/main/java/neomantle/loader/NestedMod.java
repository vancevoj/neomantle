package neomantle.loader;

import cpw.mods.jarhandling.JarContents;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** The byte identical Neo Mantle mod jar nested in this jar at META-INF/neomantle/mod/. */
final class NestedMod {
    static final String MOD_DIR = "META-INF/neomantle/mod/";

    private NestedMod() {
    }

    /**
     * Root of this jar's contents. Service layer classes report their module location as code source: a plain file
     * path is opened as a zip file system (kept open for the whole launch, FML reads Neo Mantle through it), a union
     * file system root is used as is.
     */
    static Path loaderRoot() throws Exception {
        URI location = NestedMod.class.getProtectionDomain().getCodeSource().getLocation().toURI();
        Path p = Path.of(location);
        if (Files.isRegularFile(p)) {
            FileSystem zip = FileSystems.newFileSystem(p);
            return zip.getPath("/");
        }
        return p;
    }

    /** The nested Neo Mantle jar: the single *.jar below META-INF/neomantle/mod/. */
    static Path modJar(Path root) throws IOException {
        List<Path> jars;
        try (Stream<Path> s = Files.list(root.resolve(MOD_DIR))) {
            jars = s.filter(x -> x.getFileName().toString().endsWith(".jar")).toList();
        }
        if (jars.size() != 1) {
            throw new IOException("expected exactly one nested mod jar in " + MOD_DIR + ", found " + jars.size());
        }
        return jars.get(0);
    }

    /**
     * Adds Neo Mantle exactly the way FML adds a jar-in-jar mod (JarInJarDependencyLocator.loadModFileFrom): the nested
     * path is mounted with the JarJar "jij" file system and read by FML's own mod file readers, so it becomes a normal
     * MOD file in the GAME layer.
     */
    static Optional<IModFile> add(Path root, IDiscoveryPipeline pipeline) throws Exception {
        Path nested = modJar(root);
        URI uri = new URI("jij:" + nested.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
        FileSystem fs = FileSystems.newFileSystem(uri, Map.of("packagePath", nested));
        JarContents contents = JarContents.of(fs.getPath("/"));
        return pipeline.addJarContent(contents, ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
    }
}
