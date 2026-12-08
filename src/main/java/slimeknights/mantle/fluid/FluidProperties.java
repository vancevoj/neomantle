package slimeknights.mantle.fluid;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Properties of a fluid registered through Mantle, standing in for NeoForge's {@code FluidType.Properties} which NeoForge
 * removed in 26.4. Method names match the old builder so fluid definitions read the same.
 * <p>
 * Most settings go to vanilla {@link Fluid.Properties} and NeoForge's extended fluid properties ({@link #apply(Fluid.Properties)}),
 * read back from the fluid ({@code fluid.getLightEmission()}, {@code fluid.getSound(action)}...). Temperature, density and
 * viscosity have no home there and are kept by Mantle, see {@link FluidAttributes}.
 */
@SuppressWarnings("unused")  // API
public class FluidProperties {
  @Nullable
  private String descriptionId;
  private int temperature = 300;
  private int density = 1000;
  private int viscosity = 1000;
  private int lightLevel = 0;
  private Rarity rarity = Rarity.COMMON;
  private final Map<SoundAction,SoundEvent> sounds = new LinkedHashMap<>();
  @Nullable
  private SoundEvent fillSound;
  private boolean canDrown = true;
  private boolean canExtinguish = false;
  private boolean canPushEntity = true;
  private boolean supportsBoating = false;
  private boolean canHydrate = false;
  @Nullable
  private PathType pathType = PathType.WATER;
  @Nullable
  private PathType adjacentPathType = PathType.WATER_BORDER;
  private double itemMovementMultiplier = 0.99;
  private double flowScale = 0.014;
  private float drag = 0.8f;
  private float fallDistanceMultiplier = 0;
  private FogType fogType = FogType.NONE;

  protected FluidProperties() {}

  /** Creates a new properties instance */
  public static FluidProperties create() {
    return new FluidProperties();
  }


  /* Settings */

  /** Sets the translation key of the fluid name */
  public FluidProperties descriptionId(String descriptionId) {
    this.descriptionId = descriptionId;
    return this;
  }

  /** Sets the temperature in Kelvin, water is 300, lava 1300 */
  public FluidProperties temperature(int temperature) {
    this.temperature = temperature;
    return this;
  }

  /** Sets the density, negative densities make the fluid lighter than air (it rises, and renders upside down) */
  public FluidProperties density(int density) {
    this.density = density;
    return this;
  }

  /** Sets the viscosity. Kept for mods that read it, nothing in vanilla or NeoForge uses it anymore. */
  public FluidProperties viscosity(int viscosity) {
    this.viscosity = viscosity;
    return this;
  }

  /** Sets the light emitted by the fluid */
  public FluidProperties lightLevel(int lightLevel) {
    this.lightLevel = lightLevel;
    return this;
  }

  /** Sets the rarity of the fluid name */
  public FluidProperties rarity(Rarity rarity) {
    this.rarity = rarity;
    return this;
  }

  /**
   * Sets the sound played when a bucket picks up the fluid. Since 26.4 this is vanilla's fluid pickup sound,
   * NeoForge removed its {@code BUCKET_FILL} sound action.
   */
  public FluidProperties fillSound(SoundEvent sound) {
    this.fillSound = sound;
    return this;
  }

  /** Sets a sound for the fluid, such as {@link SoundActions#BUCKET_EMPTY}. For the bucket fill sound use {@link #fillSound(SoundEvent)}. */
  public FluidProperties sound(SoundAction action, SoundEvent sound) {
    this.sounds.put(action, sound);
    return this;
  }

  /** Sets whether entities can drown in the fluid */
  public FluidProperties canDrown(boolean canDrown) {
    this.canDrown = canDrown;
    return this;
  }

  /** Sets whether the fluid puts out burning entities */
  public FluidProperties canExtinguish(boolean canExtinguish) {
    this.canExtinguish = canExtinguish;
    return this;
  }

  /** Sets whether the fluid pushes entities */
  public FluidProperties canPushEntity(boolean canPushEntity) {
    this.canPushEntity = canPushEntity;
    return this;
  }

  /** Sets whether boats float on the fluid */
  public FluidProperties supportsBoating(boolean supportsBoating) {
    this.supportsBoating = supportsBoating;
    return this;
  }

  /** Sets whether the fluid hydrates farmland and alike */
  public FluidProperties canHydrate(boolean canHydrate) {
    this.canHydrate = canHydrate;
    return this;
  }

  /** Sets the path type of the fluid for mob navigation */
  public FluidProperties pathType(@Nullable PathType pathType) {
    this.pathType = pathType;
    return this;
  }

  /** Sets the path type next to the fluid for mob navigation */
  public FluidProperties adjacentPathType(@Nullable PathType adjacentPathType) {
    this.adjacentPathType = adjacentPathType;
    return this;
  }

  /** Sets how fast items move in the fluid, water is 0.99, lava 0.95 */
  public FluidProperties itemMovementMultiplier(double multiplier) {
    this.itemMovementMultiplier = multiplier;
    return this;
  }

  /** Sets how strongly the flow of the fluid pushes entities, water is 0.014, lava 0.0023 */
  public FluidProperties motionScale(double motionScale) {
    this.flowScale = motionScale;
    return this;
  }

  /** Sets how much the fluid slows entities, water is 0.8, lava 0.5 */
  public FluidProperties drag(float drag) {
    this.drag = drag;
    return this;
  }

  /** Sets how much fall distance the fluid keeps, water is 0, lava 0.5 */
  public FluidProperties fallDistanceMultiplier(float multiplier) {
    this.fallDistanceMultiplier = multiplier;
    return this;
  }

  /** Sets the fog type of the fluid for the camera */
  public FluidProperties fogType(FogType fogType) {
    this.fogType = fogType;
    return this;
  }

  /**
   * Old NeoForge setting for whether entities can swim in the fluid, which no longer exists.
   * @deprecated does nothing since 26.4
   */
  @Deprecated
  public FluidProperties canSwim(boolean canSwim) {
    return this;
  }


  /* Getters */

  @Nullable
  public String getDescriptionId() {
    return descriptionId;
  }

  public int getTemperature() {
    return temperature;
  }

  public int getDensity() {
    return density;
  }

  public int getViscosity() {
    return viscosity;
  }

  public int getLightLevel() {
    return lightLevel;
  }

  /** How strongly the flow pushes entities, see {@link Fluid#getFlowScale(net.minecraft.world.level.Level)} */
  public double getFlowScale() {
    return flowScale;
  }

  /** Gets the attributes Mantle keeps for the fluid */
  public FluidAttributes attributes() {
    return new FluidAttributes(temperature, density, viscosity);
  }

  /**
   * Applies these properties to vanilla and NeoForge fluid properties
   * @param properties  Fluid properties to fill
   * @return  The same properties
   */
  public Fluid.Properties apply(Fluid.Properties properties) {
    if (descriptionId != null) {
      properties.descriptionId(descriptionId);
    }
    properties.canDrown(canDrown)
              .canExtinguish(canExtinguish)
              .canPushEntity(canPushEntity)
              .supportsBoating(supportsBoating)
              .canHydrate(canHydrate)
              .pathType(pathType)
              .adjacentPathType(adjacentPathType)
              .itemMovementMultiplier(itemMovementMultiplier)
              .lightEmission(lightLevel)
              .rarity(rarity)
              .drag(drag)
              .fallDistanceMultiplier(fallDistanceMultiplier)
              .fogType(fogType);
    for (Map.Entry<SoundAction,SoundEvent> entry : sounds.entrySet()) {
      properties.sound(entry.getKey(), entry.getValue());
    }
    // vanilla plays its own pickup sound when a bucket picks the fluid up
    if (fillSound != null) {
      properties.soundEvent(fillSound);
    }
    return properties;
  }
}
