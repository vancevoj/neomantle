package slimeknights.mantle.fluid;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import slimeknights.mantle.registration.FluidBuilder;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Flowing fluid made by Mantle's fluid builder.
 * <p>
 * Since 26.4 the still and flowing forms are one fluid (vanilla keeps the source flag in the fluid state), so this replaces
 * the old {@code BaseFlowingFluid.Source} and {@code BaseFlowingFluid.Flowing} pair. The builder sets how far it flows,
 * how fast, and its bucket.
 */
public class SimpleFlowingFluid extends BaseFlowingFluid implements TexturedFluid {
  private final int slopeFindDistance;
  private final int dropOff;
  private final int tickDelay;
  private final double flowScale;
  /** Bucket for fluids whose bucket is not registered by the builder, such as a vanilla item */
  @Nullable
  private final Supplier<? extends Item> bucket;

  public SimpleFlowingFluid(FluidBuilder<?> builder) {
    super(builder.build(), builder.getBlock());
    this.slopeFindDistance = builder.getSlopeFindDistance();
    this.dropOff = builder.getLevelDecreasePerBlock();
    this.tickDelay = builder.getTickRate();
    this.bucket = builder.getBucketKey() == null ? builder.getBucket() : null;
    this.flowScale = builder.getProperties().getFlowScale();
    FluidAttributes.register(this, builder.getProperties().attributes());
  }

  @Override
  protected int getSlopeFindDistance(LevelReader level) {
    return slopeFindDistance;
  }

  @Override
  protected int getDropOff(LevelReader level) {
    return dropOff;
  }

  @Override
  public int getTickDelay(LevelReader level) {
    return tickDelay;
  }

  @Override
  public double getFlowScale(Level level) {
    return flowScale;
  }

  @Override
  public ResourceKey<Item> getBucket() {
    return bucketKey(super.getBucket(), bucket);
  }

  /** Gets the key of a bucket given as an item supplier, as fluids are created before items are registered */
  static ResourceKey<Item> bucketKey(ResourceKey<Item> key, @Nullable Supplier<? extends Item> bucket) {
    if (bucket != null) {
      Item item = bucket.get();
      if (item != Items.AIR) {
        return BuiltInRegistries.ITEM.getResourceKey(item).orElse(key);
      }
    }
    return key;
  }
}
