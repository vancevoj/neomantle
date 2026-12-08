package slimeknights.mantle.fluid.texture;

import net.minecraft.core.Registry;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.data.PackOutput.Target;
import net.minecraft.world.level.material.Fluid;
import slimeknights.mantle.fluid.TexturedFluid;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import slimeknights.mantle.data.GenericDataProvider;
import slimeknights.mantle.registration.object.FluidObject;
import slimeknights.mantle.util.JsonHelper;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Data provider for {@link FluidTexture}
 */
@SuppressWarnings("unused")
public abstract class AbstractFluidTextureProvider extends GenericDataProvider {
  private final Map<Fluid,FluidTexture.Builder> allTextures = new HashMap<>();
  private final Set<Fluid> ignore = new HashSet<>();
  @Nullable
  private final String modId;

  public AbstractFluidTextureProvider(PackOutput packOutput, @Nullable String modId) {
    super(packOutput, Target.RESOURCE_PACK, FluidTextureManager.FOLDER, JsonHelper.DEFAULT_GSON);
    this.modId = modId;
  }

  @Override
  public final CompletableFuture<?> run(CachedOutput cache) {
    ensureTexturesAdded();
    Registry<Fluid> fluidRegistry = BuiltInRegistries.FLUID;

    // ensure we added textures for all our fluids, the files are named after the fluid
    if (modId != null) {
      List<String> missing = fluidRegistry.entrySet().stream().filter(entry -> entry.getKey().identifier().getNamespace().equals(modId) && isTextured(entry.getValue()) && !allTextures.containsKey(entry.getValue()) && !ignore.contains(entry.getValue())).map(e -> e.getKey().identifier().toString()).toList();
      if (!missing.isEmpty()) {
        throw new IllegalStateException("Missing fluid textures for: " + String.join(", ", missing));
      }
    }
    // save files
    return allOf(allTextures.entrySet().stream().map(entry -> saveJson(cache, Objects.requireNonNull(fluidRegistry.getKey(entry.getKey())), entry.getValue().build().serialize())));
  }

  /** Adds the textures if not already added */
  private void ensureTexturesAdded() {
    if (allTextures.isEmpty()) {
      addTextures();
    }
  }

  /** Gets the map of all textures. Shouod not be called in {@link #addTextures()}, meant for other data generators to use. */
  public Map<Fluid,FluidTexture.Builder> getAllTextures() {
    ensureTexturesAdded();
    return allTextures;
  }

  /** Override to add your textures at the proper time */
  public abstract void addTextures();

  /** Checks if the fluid needs a texture: fluids with their own client setup do not */
  private static boolean isTextured(Fluid fluid) {
    return fluid instanceof TexturedFluid textured && textured.hasMantleTexture();
  }

  /** Create a new builder for the give fluid */
  public FluidTexture.Builder texture(Fluid fluid) {
    return allTextures.computeIfAbsent(fluid, FluidTexture.Builder::new);
  }

  /** Create a new builder for the give fluid */
  public FluidTexture.Builder texture(FluidObject<?> fluid) {
    return texture(fluid.get());
  }

  /** Create a new builder for the give fluid */
  public FluidTexture.Builder texture(DeferredHolder<Fluid, ? extends Fluid> fluid) {
    return texture(fluid.get());
  }

  /** Marks the given fluid to be ignored by this texture provider */
  public void skip(Fluid fluid) {
    ignore.add(fluid);
  }

  /** Marks the given fluid to be ignored by this texture provider */
  public void skip(FluidObject<?> fluid) {
    skip(fluid.get());
  }

  /** Marks the given fluid to be ignored by this texture provider */
  public void skip(DeferredHolder<Fluid, ? extends Fluid> fluid) {
    skip(fluid.get());
  }
}
