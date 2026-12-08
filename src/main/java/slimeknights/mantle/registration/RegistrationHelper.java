package slimeknights.mantle.registration;

import com.mojang.brigadier.arguments.ArgumentType;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;
import slimeknights.mantle.util.RegistryHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class RegistrationHelper {
  /** Wood types to register with the texture atlas */
  private static final List<WoodType> WOOD_TYPES = new ArrayList<>();

  /**
   * Properties for a standard bucket item. This is an operator rather than a properties instance as properties may not be shared between items,
   * as each item stamps its ID into its properties before construction.
   */
  /** Bucket properties. Since 26.4 dispensers read the behavior from the item, so buckets get the vanilla filled bucket behavior. */
  public static final UnaryOperator<Item.Properties> BUCKET_PROPS = props -> props.craftRemainder(Items.BUCKET).stacksTo(1).dispensed(DispenseBehaviorIds.FILLED_BUCKET);

  /**
   * Used to mark injected registry objects, as despite being set to null they will be nonnull at runtime.
   * @param <T>  Class type
   * @return  Null, its a lie
   */
  @SuppressWarnings("ConstantConditions")
  public static <T> T injected() {
    return null;
  }

  /**
   * Gets a holder for a registry object
   * @param registry  Registry instance
   * @param entry     Entry to fetch holder
   * @param <T>       Registry type
   * @param <R>       Return type, typically but not strictly registry type
   * @return  Supplier for the given registry casted to the requested type
   */
  @SuppressWarnings("unchecked")  // we know the entry is the given type
  public static <T, R extends T> Supplier<R> getCastedHolder(DefaultedRegistry<T> registry, T entry) {
    Supplier<T> holder = RegistryHelper.getHolder(registry, entry);
    return () -> (R) holder.get();
  }

  /** Registers a wood type to be injected into the atlas, should be called before client setup */
  public static void registerWoodType(WoodType type) {
    synchronized (WOOD_TYPES) {
      // vanilla has no wood type registry since 26.4
      WOOD_TYPES.add(type);
    }
  }

  /** Runs the given consumer for each wood type registered */
  public static void forEachWoodType(Consumer<WoodType> consumer) {
    WOOD_TYPES.forEach(consumer);
  }

  /** Casts the class type to make it a valid argument type */
  @SuppressWarnings("unchecked")
  public static <T extends ArgumentType<?>> Class<T> genericArgumentType(Class<? super T> type) {
    return (Class<T>) type;
  }


  /* Properties */

  /**
   * Creates item properties for the item with the given ID. Items need their ID set in the properties before the constructor runs.
   * @param id     Item ID
   * @param props  Operator to apply to the new properties
   * @return  Item properties with the ID set
   */
  public static Item.Properties itemProperties(Identifier id, UnaryOperator<Item.Properties> props) {
    return props.apply(new Item.Properties()).setId(ResourceKey.create(Registries.ITEM, id));
  }

  /**
   * Creates item properties for a block item with the given ID, matching vanilla block items.
   * Uses the block description ID and copies the required features from the block.
   * @param id     Item ID
   * @param block  Block for the item
   * @return  Item properties with the ID set
   */
  public static Item.Properties blockItemProperties(Identifier id, Block block) {
    return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().requiredFeatures(block.requiredFeatures());
  }

  /**
   * Creates block properties for the block with the given ID. Blocks need their ID set in the properties before the constructor runs.
   * @param id     Block ID
   * @param props  Supplier of new properties. Must return a new instance each call, as blocks keep their properties.
   * @return  Block properties with the ID set
   */
  public static BlockBehaviour.Properties blockProperties(Identifier id, Supplier<BlockBehaviour.Properties> props) {
    return props.get().setId(ResourceKey.create(Registries.BLOCK, id));
  }
}
