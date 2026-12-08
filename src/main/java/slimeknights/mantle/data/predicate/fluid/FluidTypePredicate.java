package slimeknights.mantle.data.predicate.fluid;

import com.google.common.collect.ImmutableSet;
import net.minecraft.world.level.material.Fluid;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.predicate.IJsonPredicate;

import java.util.Set;

/**
 * Predicate that checks if the fluid matches any of a set of fluids. Before 26.4 this matched NeoForge fluid types, which
 * NeoForge removed. Fluid types were named after their fluid and still and flowing are one fluid now, so the same
 * {@code fluid_types} list of IDs matches the same fluids.
 */
public record FluidTypePredicate(Set<Fluid> types) implements FluidPredicate {
  public static final RecordLoadable<FluidTypePredicate> LOADER = RecordLoadable.create(Loadables.FLUID.set().requiredField("fluid_types", FluidTypePredicate::types), FluidTypePredicate::new);

  public FluidTypePredicate(Fluid... types) {
    this(ImmutableSet.copyOf(types));
  }

  @Override
  public boolean matches(Fluid fluid) {
    return types.contains(fluid);
  }

  @Override
  public RecordLoadable<? extends IJsonPredicate<Fluid>> getLoader() {
    return LOADER;
  }
}
