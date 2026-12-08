package slimeknights.mantle.registration.adapter;

import net.minecraft.core.Registry;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FlowingFluid;
import slimeknights.mantle.fluid.SimpleFlowingFluid;
import slimeknights.mantle.registration.FluidBuilder;

import java.util.function.Function;

/**
 * Registry adapter for registering fluids
 */
@SuppressWarnings("unused")
public class FluidRegistryAdapter extends RegistryAdapter<Fluid> {
  /** @inheritDoc */
  public FluidRegistryAdapter(Registry<Fluid> registry) {
    super(registry);
  }

  /** @inheritDoc */
  public FluidRegistryAdapter(Registry<Fluid> registry, String modId) {
    super(registry, modId);
  }

  /**
   * Registers a new flowing fluid. Since 26.4 still and flowing are one fluid, the source flag is part of the fluid state.
   * @param builder      Fluid builder, contains the properties and possible bucket and block forms
   * @param constructor  Fluid constructor
   * @param name         Fluid name
   * @param <F>          Fluid type
   * @return  Fluid instance
   */
  public <F extends FlowingFluid> F register(FluidBuilder<?> builder, Function<FluidBuilder<?>, F> constructor, String name) {
    return register(constructor.apply(builder), name);
  }

  /**
   * Registers a fluid using the default constructor
   * @param builder  Fluid builder
   * @param name     Fluid name
   * @return  Fluid instance
   */
  public SimpleFlowingFluid register(FluidBuilder<?> builder, String name) {
    return register(builder, SimpleFlowingFluid::new, name);
  }
}
