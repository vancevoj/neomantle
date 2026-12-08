package slimeknights.mantle.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import slimeknights.mantle.registration.FluidBuilder;

import java.util.function.Supplier;

/** Fluid with a bucket form, but no block form (hence no flowing) */
public class UnplaceableFluid extends Fluid implements TexturedFluid {
  /** Bucket for fluids whose bucket is not registered by the builder, such as a vanilla item */
  @Nullable
  private final Supplier<? extends Item> bucket;
  private final int tickRate;
  private final double flowScale;

  public UnplaceableFluid(FluidBuilder<?> builder) {
    super(builder.build());
    this.bucket = builder.getBucketKey() == null ? builder.getBucket() : null;
    this.tickRate = builder.getTickRate();
    this.flowScale = builder.getProperties().getFlowScale();
    FluidAttributes.register(this, builder.getProperties().attributes());
  }

  @Override
  public double getFlowScale(Level level) {
    return flowScale;
  }

  @Override
  public ResourceKey<Item> getBucket() {
    return SimpleFlowingFluid.bucketKey(super.getBucket(), bucket);
  }

  @Override
  protected boolean canBeReplacedWith(FluidState state, BlockGetter world, BlockPos pos, FluidState other, Direction side) {
    return false;
  }

  @Override
  public int getTickDelay(LevelReader world) {
    return tickRate;
  }

  @Override
  protected BlockState createLegacyBlock(FluidState state) {
    return Blocks.AIR.defaultBlockState();
  }

  /* Required methods */

  @Override
  protected Vec3 getFlow(BlockGetter world, BlockPos pos, FluidState state) {
    return Vec3.ZERO;
  }

  @Override
  public boolean isSource(FluidState state) {
    return true;
  }

  @Override
  public boolean isFalling(FluidState state) {
    return false;
  }

  @Override
  public float getOwnHeight(FluidState state) {
    return 1;
  }

  @Override
  public float getHeight(FluidState state, BlockGetter world, BlockPos pos) {
    return 1;
  }

  @Override
  public int getAmount(FluidState state) {
    return 0;
  }

  @Override
  public VoxelShape getShape(FluidState state, BlockGetter world, BlockPos pos) {
    return Shapes.block();
  }
}
