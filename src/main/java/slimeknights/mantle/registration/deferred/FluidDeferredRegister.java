package slimeknights.mantle.registration.deferred;

import java.util.List;
import java.util.ArrayList;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.Registry;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;
import slimeknights.mantle.block.fluid.BurningLiquidBlock;
import slimeknights.mantle.block.fluid.MobEffectLiquidBlock;
import slimeknights.mantle.fluid.FluidProperties;
import slimeknights.mantle.fluid.InvertedFluid;
import slimeknights.mantle.fluid.SimpleFlowingFluid;
import slimeknights.mantle.fluid.UnplaceableFluid;
import slimeknights.mantle.registration.DelayedSupplier;
import slimeknights.mantle.registration.FluidBuilder;
import slimeknights.mantle.registration.RegistrationHelper;
import slimeknights.mantle.registration.object.FlowingFluidObject;
import slimeknights.mantle.registration.object.FluidObject;

import javax.annotation.Nullable;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Deferred register solving the nightmare that is registering fluids with Forge
 */
@SuppressWarnings({"unused", "WeakerAccess"})
public class FluidDeferredRegister extends DeferredRegisterWrapper<Fluid> {
  private final SynchronizedDeferredRegister<Block> blockRegister;
  private final SynchronizedDeferredRegister<Item> itemRegister;

  public FluidDeferredRegister(String modID) {
    super(Registries.FLUID, modID);
    this.blockRegister = SynchronizedDeferredRegister.create(Registries.BLOCK, modID);
    this.itemRegister = SynchronizedDeferredRegister.create(Registries.ITEM, modID);
  }

  /** Names of flowing fluids, which had a {@code flowing_} fluid before 26.4 */
  private final List<String> flowingNames = new ArrayList<>();

  @Override
  public void register(IEventBus bus) {
    super.register(bus);
    blockRegister.register(bus);
    itemRegister.register(bus);
    bus.addListener(this::registerAliases);
  }

  /**
   * Since 26.4 still and flowing are one fluid. Old worlds can still name the {@code flowing_} fluid, such as in scheduled
   * fluid ticks, so it is an alias of the fluid.
   */
  private void registerAliases(RegisterEvent event) {
    if (event.getRegistryKey().equals(Registries.FLUID)) {
      Registry<Fluid> registry = event.getRegistry(Registries.FLUID);
      for (String name : flowingNames) {
        registry.addAlias(resource("flowing_" + name), resource(name));
      }
    }
  }

  /**
   * Registers a fluid to the registry
   * @param name  Name of the fluid to register
   * @param sup   Fluid supplier
   * @param <I>   Fluid type
   * @return  Fluid to supply
   */
  public <I extends Fluid> DeferredHolder<? super I, I> registerFluid(String name, Supplier<? extends I> sup) {
    return register.register(name, sup);
  }

  /** Starts a builder for a fluid */
  public Builder register(String name) {
    return new Builder(name);
  }

  @Accessors(fluent = true)
  @Setter
  public class Builder extends FluidBuilder<Builder> {
    private final String name;
    private final DelayedSupplier<Fluid> stillDelayed = new DelayedSupplier<>();
    /** Name for the common tag, if unset will only get a local tag */
    @Nullable
    private String commonTag = null;

    private Builder(String name) {
      this.name = name;
    }

    /** Adds a common tag to the builder */
    public Builder commonTag() {
      return this.commonTag(name);
    }

    /* Fluid properties, NeoForge removed fluid types in 26.4 */

    /** Sets the fluid properties */
    public Builder type(FluidProperties properties) {
      return this.properties(properties);
    }

    /** Sets the fluid properties, for a fluid lighter than air. Build it with {@link #invertedFlowing()} to make it rise. */
    public Builder invertedType(FluidProperties properties) {
      return this.properties(properties);
    }

    /** Uses the default fluid properties */
    public Builder type() {
      return type(FluidProperties.create());
    }

    /** Uses the default fluid properties */
    public Builder invertedType() {
      return invertedType(FluidProperties.create());
    }


    /* Bucket */

    /**
     * Creates the bucket using the given constructor
     * @param constructor  Constructor taking the still fluid supplier and the item properties. The properties have the ID set and the bucket properties applied.
     * @return  Builder instance
     */
    public Builder bucket(BiFunction<Supplier<? extends Fluid>, Item.Properties, ? extends Item> constructor) {
      if (this.bucket != null) {
        throw new IllegalStateException("Bucket already created for " + name);
      }
      // fluids are created before items, so they hold the registry key of their bucket
      this.bucketKey = ResourceKey.create(Registries.ITEM, resource(name + "_bucket"));
      return bucket(itemRegister.register(name + "_bucket", id -> constructor.apply(stillDelayed, RegistrationHelper.itemProperties(id, RegistrationHelper.BUCKET_PROPS))));
    }

    /** Creates the default bucket */
    public Builder bucket() {
      return bucket((fluid, props) -> new BucketItem(fluid.get(), props));
    }


    /* Block */

    /**
     * Creates the block form using the given constructor
     * @param constructor  Constructor taking the still fluid supplier and the block properties. The properties have the ID set.
     * @param props        Supplier creating new block properties
     * @return  Builder instance
     */
    @SuppressWarnings({"unchecked", "rawtypes"})  // if you are calling this method, you must have a flowing fluid by the end, we throw later if not
    public Builder block(BiFunction<Supplier<? extends FlowingFluid>, BlockBehaviour.Properties, ? extends LiquidBlock> constructor, Supplier<BlockBehaviour.Properties> props) {
      if (this.block != null) {
        throw new IllegalStateException("Block already created for " + name);
      }
      return block(blockRegister.register(name + "_fluid", id -> constructor.apply((Supplier<FlowingFluid>)(Supplier)stillDelayed, RegistrationHelper.blockProperties(id, props))));
    }

    /**
     * Creates the block form using the given constructor and the default fluid block properties
     * @param color        Map color for the block
     * @param lightLevel   Light level for the block
     * @param constructor  Constructor taking the still fluid supplier and the block properties. The properties have the ID set.
     * @return  Builder instance
     */
    public Builder block(MapColor color, int lightLevel, BiFunction<Supplier<? extends FlowingFluid>, BlockBehaviour.Properties, ? extends LiquidBlock> constructor) {
      return block(constructor, () -> createProperties(color, lightLevel));
    }

    /** Creates the default block from the given material and light level */
    public Builder block(MapColor color, int lightLevel) {
      // fluids register before blocks, so the still fluid is available when the block is constructed
      return block(color, lightLevel, (sup, props) -> new LiquidBlock(sup.get(), props));
    }

    /** Creates a block that lights entities on fire and damages them over time */
    public Builder burningBlock(MapColor color, int lightLevel, int burnTime, float damage) {
      return block(color, lightLevel, (sup, props) -> new BurningLiquidBlock(sup, props, burnTime, damage));
    }

    /** Creates a block that applies an effect to the target entity */
    public Builder mobEffectBlock(MapColor color, int lightLevel, Supplier<MobEffectInstance> effect) {
      return block(color, lightLevel, (sup, props) -> new MobEffectLiquidBlock(sup, props, effect));
    }


    /* Final fluid */

    /** Builds an unplacable fluid with the default constructor */
    public FluidObject<UnplaceableFluid> unplacable() {
      return unplacable(UnplaceableFluid::new);
    }

    /**
     * Builds an unplacable fluid with the passed constructor
     * @param constructor  Constructor taking a fluid type and bucket supplier. Note the bucket supplier may be null.
     * @param <F> Resulting fluid type
     * @return  Fluid object instance
     */
    public <F extends Fluid> FluidObject<F> unplacable(Function<FluidBuilder<?>,F> constructor) {
      if (block != null) {
        throw new IllegalStateException("Cannot build an unplacable fluid with a block form");
      }
      DeferredHolder<? super F, F> fluid = registerFluid(name, () -> constructor.apply(this));
      stillDelayed.setSupplier(fluid);
      return new FluidObject<>(resource(name), commonTag, fluid);
    }

    /** Builds a flowing fluid with the default constructor */
    public FlowingFluidObject<BaseFlowingFluid> flowing() {
      return flowing(SimpleFlowingFluid::new);
    }

    /** Builds a flowing fluid that rises instead of falling */
    public FlowingFluidObject<InvertedFluid> invertedFlowing() {
      return flowing(InvertedFluid::new);
    }

    /**
     * Builds a flowing fluid with the given constructor. Since 26.4 still and flowing are one fluid, the source flag is
     * part of the fluid state, so there is no {@code flowing_} fluid anymore.
     * @param constructor  Constructor taking this builder, which has the properties, bucket, block and flow settings
     * @param <F>  Type of fluid being created
     * @return  Flowing fluid object instance
     */
    public <F extends FlowingFluid> FlowingFluidObject<F> flowing(Function<FluidBuilder<?>,? extends F> constructor) {
      Supplier<F> fluid = registerFluid(name, () -> constructor.apply(this));
      flowingNames.add(name);
      stillDelayed.setSupplier(fluid);
      return new FlowingFluidObject<>(resource(name), commonTag, fluid, this.block);
    }
  }

  /** Creates properties for a fluid */
  public static BlockBehaviour.Properties createProperties(MapColor color, int lightLevel) {
    return BlockBehaviour.Properties.of().mapColor(color).replaceable().noCollision().randomTicks().strength(100.0F).lightLevel(state -> lightLevel).pushReaction(PushReaction.POPPED).noLootTable().liquid().noSound();
  }
}
