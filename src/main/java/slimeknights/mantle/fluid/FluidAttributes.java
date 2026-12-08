package slimeknights.mantle.fluid;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.datamaps.builtin.FluidTemperature;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fluid attributes that NeoForge no longer keeps since it removed {@code FluidType} in 26.4: temperature, density and viscosity.
 * <p>
 * Fluids registered through Mantle get theirs from {@link FluidProperties}. Temperature is also a NeoForge data map
 * ({@link NeoForgeDataMaps#FLUID_TEMPERATURES}), which wins when it has a value, so data packs and other mods can change it.
 * Fluids without attributes count as water, except lava.
 *
 * @param temperature  Temperature in Kelvin
 * @param density      Density, negative for fluids lighter than air
 * @param viscosity    Viscosity
 */
public record FluidAttributes(int temperature, int density, int viscosity) {
  /** Attributes of water, and of every fluid without attributes */
  public static final FluidAttributes WATER = new FluidAttributes(FluidTemperature.WATER_TEMPERATURE, 1000, 1000);
  /** Attributes of lava, same as NeoForge had for lava */
  public static final FluidAttributes LAVA = new FluidAttributes(FluidTemperature.LAVA_TEMPERATURE, 3000, 6000);
  /** Attributes by fluid */
  private static final Map<Fluid,FluidAttributes> ATTRIBUTES = new ConcurrentHashMap<>();

  /** Sets the attributes of a fluid, called when Mantle creates a fluid */
  public static void register(Fluid fluid, FluidAttributes attributes) {
    ATTRIBUTES.put(fluid, attributes);
  }

  /** Gets the attributes of the given fluid */
  public static FluidAttributes get(Fluid fluid) {
    FluidAttributes attributes = ATTRIBUTES.get(fluid);
    if (attributes != null) {
      return attributes;
    }
    return fluid == Fluids.LAVA ? LAVA : WATER;
  }

  /** Gets the temperature of the fluid in Kelvin, from the data map if it has one */
  public static int getTemperature(Fluid fluid) {
    FluidTemperature temperature = fluid.builtInRegistryHolder().getData(NeoForgeDataMaps.FLUID_TEMPERATURES);
    if (temperature != null) {
      return temperature.kelvin();
    }
    return get(fluid).temperature();
  }

  /** Gets the temperature of the fluid in Kelvin, from the data map if it has one */
  public static int getTemperature(FluidStack stack) {
    return getTemperature(stack.getFluid());
  }

  /** Gets the density of the fluid */
  public static int getDensity(Fluid fluid) {
    return get(fluid).density();
  }

  /** Gets the viscosity of the fluid */
  public static int getViscosity(Fluid fluid) {
    return get(fluid).viscosity();
  }

  /** Checks if the fluid is lighter than air, which rises and renders upside down in tanks */
  public static boolean isLighterThanAir(Fluid fluid) {
    return get(fluid).density() < 0;
  }

  /** Checks if the fluid is lighter than air, which rises and renders upside down in tanks */
  public static boolean isLighterThanAir(FluidStack stack) {
    return isLighterThanAir(stack.getFluid());
  }
}
