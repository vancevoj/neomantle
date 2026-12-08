package neomantle.loader;

import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Candidate phase. Runs after NeoForge's own locators (priority 1000) and before the Neo Tinkers' experimental shell
 * (500) and ModsFolderLocator (0):
 * <ol>
 *   <li>adds the nested Neo Mantle mod, first and unconditionally;</li>
 *   <li>unless switched off, moves Slime Knights' Mantle and the mods that use it aside ({@link OfficialMantle}), so
 *       both Mantles load. Running before the Neo Tinkers' shell means this copy of the step is the one that acts
 *       when both jars are installed; the shell then finds official Mantle already located and skips.</li>
 * </ol>
 * Never throws: on any failure the rest is left to NeoForge with a warning.
 */
public final class LoaderLocator implements IModFileCandidateLocator {
    static final int PRIORITY = 600;
    private static final Logger LOG = LoggerFactory.getLogger("NeoMantleLoader");

    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        try {
            Path root = NestedMod.loaderRoot();
            if (NestedMod.add(root, pipeline).isEmpty()) {
                LOG.error("Neo Mantle was not accepted from {}", root);
            }
        } catch (Throwable t) {
            LOG.error("Neo Mantle could not be loaded from its jar", t);
            pipeline.addIssue(ModLoadingIssue.error(LoaderText.neoMantleMissing(t)).withCause(t));
        }
        try {
            LoaderConfig config = LoaderConfig.load(FMLPaths.CONFIGDIR.get());
            if (config.problem() != null) {
                LOG.warn("Neo Mantle: config/{} {}; using the defaults", LoaderConfig.FILE_NAME, config.problem());
                pipeline.addIssue(ModLoadingIssue.warning(LoaderText.configProblem(config.problem())));
            }
            if (!config.officialMantle()) {
                LOG.info("Neo Mantle: official_mantle = false in config/{}, so Slime Knights' Mantle is left to NeoForge", LoaderConfig.FILE_NAME);
                return;
            }
            if (LoaderConfig.flagOff(System.getProperty(LoaderConfig.OFFICIAL_MANTLE_FLAG))) {
                LOG.info("Neo Mantle: -D{}=false, so Slime Knights' Mantle is left to NeoForge", LoaderConfig.OFFICIAL_MANTLE_FLAG);
                return;
            }
            OfficialMantle.run(context, pipeline, FMLPaths.MODSDIR.get(), FMLPaths.GAMEDIR.get());
        } catch (Throwable t) {
            LOG.warn("Neo Mantle: could not check for Slime Knights' Mantle; it is left to NeoForge", t);
        }
    }

    @Override
    public int getPriority() {
        return PRIORITY;
    }

    @Override
    public String toString() {
        return "neomantle-loader";
    }
}
