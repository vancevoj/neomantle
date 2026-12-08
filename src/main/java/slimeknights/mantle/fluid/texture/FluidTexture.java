package slimeknights.mantle.fluid.texture;

import net.minecraft.core.registries.BuiltInRegistries;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import slimeknights.mantle.client.model.TextureColorHelper;
import slimeknights.mantle.data.loadable.common.ColorLoadable;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.util.JsonHelper;

import javax.annotation.Nullable;
import java.util.Objects;

/**
 * Record representing a fluid texture.
 * <p>
 * 26.3: the still, flowing and overlay textures and the color are turned into the vanilla fluid model, see
 * {@link FluidTextureManager#createModel(net.minecraft.world.level.material.Fluid)}. Set {@link #translucent()} for fluids
 * whose textures are opaque but should still render in the translucent chunk layer.
 */
@Accessors(fluent = true)
@Data
@AllArgsConstructor
public final class FluidTexture {
  private static final EnumLoadable<FogShape> FOG_SHAPE_LOADABLE = new EnumLoadable<>(FogShape.class);

  private final Identifier still;
  private final Identifier flowing;
  @Nullable
  private final Identifier overlay;
  @Nullable
  private final Identifier camera;
  private final float cameraOpacity;
  private final int color;
  // fog
  private int fogColor;
  private final boolean calculateFogColor;
  @Nullable
  private final FogShape fogShape;
  private final float fogStart;
  private final float fogEnd;
  /** If true, the fluid always renders in the translucent chunk layer, even if its textures are opaque */
  private final boolean translucent;

  /** Creates a fluid texture that uses the chunk layer matching its textures */
  public FluidTexture(Identifier still, Identifier flowing, @Nullable Identifier overlay, @Nullable Identifier camera, float cameraOpacity, int color, int fogColor, boolean calculateFogColor, @Nullable FogShape fogShape, float fogStart, float fogEnd) {
    this(still, flowing, overlay, camera, cameraOpacity, color, fogColor, calculateFogColor, fogShape, fogStart, fogEnd, false);
  }

  /** @deprecated use {@link #FluidTexture(Identifier, Identifier, Identifier, Identifier, float, int, int, boolean, FogShape, float, float, boolean)} */
  @Deprecated(forRemoval = true)
  public FluidTexture(Identifier still, Identifier flowing, @Nullable Identifier overlay, @Nullable Identifier camera, int color) {
    this(still, flowing, overlay, camera, 0.1f, color, -1, false, null, 0.25f, 1, false);
  }

  /** Gets the fog color for this fluid */
  public int fogColor() {
    if (calculateFogColor && fogColor == -1) {
      fogColor = TextureColorHelper.getAverageColor(still);
    }
    return fogColor;
  }

  /** Serializes this to JSON */
  public JsonObject serialize() {
    JsonObject json = new JsonObject();
    json.addProperty("still", still.toString());
    json.addProperty("flowing", flowing.toString());
    if (overlay != null) {
      json.addProperty("overlay", overlay.toString());
    }
    // during datagen, we just write the texture directly, we will include the needed prefix/suffix on read
    if (camera != null) {
      if (cameraOpacity <= 0 || cameraOpacity > 1) {
        throw new IllegalStateException("Camera opacity must be between 0 (exclusive) and 1 (inclusive)");
      }
      json.addProperty("camera", camera.toString());
      json.addProperty("camera_opacity", cameraOpacity);
    }
    json.add("color", ColorLoadable.ALPHA.serialize(color));
    JsonObject fog = new JsonObject();
    if (fogColor != -1) {
      fog.add("color", ColorLoadable.NO_ALPHA.serialize(fogColor));
    } else if (calculateFogColor) {
      fog.addProperty("calculate_color", true);
    }
    if (fogShape != null) {
      fog.add("shape", FOG_SHAPE_LOADABLE.serialize(fogShape));
      fog.addProperty("start", fogStart);
      fog.addProperty("end", fogEnd);
    }
    if (!fog.keySet().isEmpty()) {
      json.add("fog", fog);
    }
    if (translucent) {
      json.addProperty("translucent", true);
    }

    return json;
  }

  /** Deserializes this from JSON */
  public static FluidTexture deserialize(JsonObject json) {
    Identifier still = JsonHelper.getResourceLocation(json, "still");
    Identifier flowing = JsonHelper.getResourceLocation(json, "flowing");
    Identifier overlay = JsonHelper.getResourceLocation(json, "overlay", null);
    Identifier camera = null;
    float cameraOpacity = 0;
    if (json.has("camera")) {
      camera = JsonHelper.wrap(JsonHelper.getResourceLocation(json, "camera"), "textures/", ".png");
      cameraOpacity = GsonHelper.getAsFloat(json, "camera_opacity");
      if (cameraOpacity <= 0 || cameraOpacity > 1) {
        throw new JsonSyntaxException("Camera opacity must be between 0 (exclusive) and 1 (inclusive)");
      }
    }
    int color = ColorLoadable.ALPHA.getOrWhite(json, "color");
    int fogColor = color | 0xFF000000; // default fog color to opaque variant of fluid color. If no tint this will end up as -1
    boolean calculateFogColor = false;
    FogShape fogShape = null;
    float fogStart = 0.25f;
    float fogEnd = 1;
    if (json.has("fog")) {
      JsonObject fog = GsonHelper.getAsJsonObject(json, "fog");
      if (fog.has("color")) {
        fogColor = ColorLoadable.NO_ALPHA.getIfPresent(fog, "color");
      } else if (color == -1) {
        calculateFogColor = GsonHelper.getAsBoolean(fog, "calculate_color", false);
      }
      fogShape = FOG_SHAPE_LOADABLE.getOrDefault(fog, "shape", null);
      if (fogShape != null) {
        fogStart = GsonHelper.getAsFloat(fog, "start", 0.25f);
        fogEnd = GsonHelper.getAsFloat(fog, "end", 1);
      }
    }
    boolean translucent = GsonHelper.getAsBoolean(json, "translucent", false);
    return new FluidTexture(still, flowing, overlay, camera, cameraOpacity, color, fogColor, calculateFogColor, fogShape, fogStart, fogEnd, translucent);
  }

  /**
   * Shape of the fluid fog, kept from the 1.21.1 vanilla enum for the JSON format.
   * In 26.3, {@link #SPHERE} limits the environmental fog (spherical distance) and {@link #CYLINDER} limits the render
   * distance fog (cylindrical distance), which matches how the old shapes measured distance.
   */
  public enum FogShape { SPHERE, CYLINDER }


  /**
   * Builder for this object
   */
  @SuppressWarnings("unused") // API
  @Setter
  @Accessors(fluent = true)
  @RequiredArgsConstructor
  public static class Builder {

    private final Fluid fluid;
    /**
     * Base path, make sure to include the trailing "_" or "/"
     */
    private Identifier root;
    private Identifier still;
    private Identifier flowing;
    @Nullable
    private Identifier overlay = null;
    @Nullable
    private Identifier camera = null;
    private float cameraOpacity = 0.1f;
    private int color = -1;
    private int fogColor = -1;
    private boolean calculateFogColor = false;
    @Nullable
    private FogShape fogShape = null;
    private float fogStart = 0.25f;
    private float fogEnd = 1;
    /** If true, forces the fluid into the translucent chunk layer */
    private boolean translucent = false;

    /**
     * Adds textures using the fluid registry ID
     *
     * @param prefix  Prefix for where to place textures
     * @param suffix  Suffix for placing textures, included before "still" or "flowing". Typically will want "/" or "_".
     * @param overlay If true, include an overlay texture
     * @param camera  If true, include a camera texture
     * @return Builder instance
     */
    public Builder wrapId(String prefix, String suffix, boolean overlay, boolean camera) {
      return textures(JsonHelper.wrap(Objects.requireNonNull(BuiltInRegistries.FLUID.getKey(fluid)), prefix, suffix), overlay, camera);
    }

    /**
     * Sets the still texture from {@link #root}
     */
    public Builder still() {
      if (root == null) {
        throw new IllegalStateException("Automatic still texture requires root to be set");
      }
      return still(root.withSuffix("still"));
    }

    /**
     * Sets the flowing texture from {@link #root}
     */
    public Builder flowing() {
      if (root == null) {
        throw new IllegalStateException("Automatic flowing texture requires root to be set");
      }
      return flowing(root.withSuffix("flowing"));
    }

    /**
     * Sets the overlay texture from {@link #root}
     */
    public Builder overlay() {
      if (root == null) {
        throw new IllegalStateException("Automatic overlay texture requires root to be set");
      }
      return overlay(root.withSuffix("overlay"));
    }

    /**
     * Sets the camera texture from {@link #root}
     */
    public Builder camera() {
      if (root == null) {
        throw new IllegalStateException("Automatic camera texture requires root to be set");
      }
      return camera(root.withSuffix("camera"));
    }

    /**
     * Sets all textures by suffixing the given path
     *
     * @param path    Base path, make sure to include the trailing "_" or "/"
     * @param overlay If true, include an overlay texture
     * @param camera  If true, include a camera texture
     * @return Builder instance
     * @deprecated use {@link #root(Identifier)}, {@link #still()}, {@link #flowing()}, {@link #camera()}, and {@link #overlay()}
     */
    @Deprecated
    public Builder textures(Identifier path, boolean overlay, boolean camera) {
      root(path).still().flowing();
      if (overlay) {
        overlay();
      }
      if (camera) {
        camera();
      }
      return this;
    }

    /** Sets all 3 fog properties */
    public Builder fog(FogShape shape, float start, float end) {
      return fogShape(shape).fogStart(start).fogEnd(end);
    }

    /**
     * Builds the fluid texture instance
     */
    public FluidTexture build() {
      if (still == null || flowing == null) {
        throw new IllegalStateException("Must set both still and flowing");
      }
      return new FluidTexture(still, flowing, overlay, camera, cameraOpacity, color, fogColor, fogColor == -1 && calculateFogColor, fogShape, fogStart, fogEnd, translucent);
    }

    /* Getters for other datagen */

    /**
     * Gets the still texture for the builder
     */
    public Identifier getStill() {
      return Objects.requireNonNull(still, "Still must be set");
    }

    /**
     * Gets the flowing texture for the builder
     */
    public Identifier getFlowing() {
      return Objects.requireNonNull(flowing, "Flowing must be set");
    }

    /**
     * Gets the camera texture for the builder
     */
    @Nullable
    public Identifier getCamera() {
      return camera;
    }

    /**
     * Gets the overlay texture for the builder
     */
    @Nullable
    public Identifier getOverlay() {
      return overlay;
    }
  }
}
