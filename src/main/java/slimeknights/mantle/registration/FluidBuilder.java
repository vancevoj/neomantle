package slimeknights.mantle.registration;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import slimeknights.mantle.fluid.FluidProperties;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Fluid builder. Since 26.4 a fluid is one registry entry configured through {@link Fluid.Properties}, NeoForge's fluid types
 * are gone, so this collects the {@link FluidProperties} along with the bucket, block and flow settings.
 */
@Getter
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public class FluidBuilder<T extends FluidBuilder<T>> {
  /** Fluid properties, see {@link #properties(FluidProperties)} */
  protected FluidProperties properties = FluidProperties.create();
  /** Bucket item, if any */
  @Nullable
  protected Supplier<? extends Item> bucket;
  /** Registry key of the bucket when the builder registers it, as fluids are created before items */
  @Nullable
  protected ResourceKey<Item> bucketKey;
  @Nullable
  protected Supplier<? extends LiquidBlock> block;
  private int slopeFindDistance = 4;
  private int levelDecreasePerBlock = 1;
  private float explosionResistance = 1;
  private int tickRate = 5;

  /** Creates a new builder instance */
  public static FluidBuilder<?> create(FluidProperties properties) {
    FluidBuilder<?> builder = new FluidBuilder<>();
    builder.properties = properties;
    return builder;
  }

  /** Returns self casted to the given type */
  @SuppressWarnings("unchecked")
  private T self() {
    return (T) this;
  }

  /** Sets the fluid properties */
  public T properties(FluidProperties properties) {
    this.properties = properties;
    return self();
  }

  /** Sets the supplier for the bucket */
  public T bucket(Supplier<? extends Item> value) {
    this.bucket = value;
    return self();
  }

  /** Sets the supplier for the bucket */
  public T block(Supplier<? extends LiquidBlock> value) {
    this.block = value;
    return self();
  }


  /* Basic properties */

  /** Sets the slope find distance, only used in flowing fluids */
  public T slopeFindDistance(int value) {
    this.slopeFindDistance = value;
    return self();
  }

  /** Sets how far the fluid can flow, only used in flowing fluids */
  public T levelDecreasePerBlock(int value) {
    this.levelDecreasePerBlock = value;
    return self();
  }

  /** Sets the explosion resistance */
  public T explosionResistance(int value) {
    this.explosionResistance = value;
    return self();
  }

  /** Sets the fluid tick rate */
  public T tickRate(int value) {
    this.tickRate = value;
    return self();
  }

  /**
   * Builds the vanilla fluid properties from this builder
   * @return  Fluid properties for the fluid constructor
   */
  public Fluid.Properties build() {
    Fluid.Properties props = Fluid.Properties.of().explosionResistance(this.explosionResistance);
    if (this.bucketKey != null) {
      props.bucketItem(this.bucketKey);
    }
    return properties.apply(props);
  }
}
