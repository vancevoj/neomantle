package slimeknights.mantle.fluid;

/**
 * Fluid whose textures, color and fog come from Mantle's fluid texture JSONs ({@code assets/<namespace>/mantle/fluid_texture/<fluid>.json}).
 * Mantle registers the fluid model and client extensions for every fluid with {@link #hasMantleTexture()}.
 * Replaces the {@code TextureFluidType} marker, as NeoForge removed fluid types in 26.4.
 */
public interface TexturedFluid {
  /** If false, the fluid registers its own fluid model and client extensions */
  default boolean hasMantleTexture() {
    return true;
  }
}
