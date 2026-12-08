package slimeknights.mantle.data.loadable.common;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;

/**
 * Stack data beyond custom data for loadables, which read and write stacks the 1.20.1 way.
 * <p>
 * In 1.20.1 the {@code "nbt"} of an item stack in JSON was the whole item tag, so {@code {"Potion": "minecraft:water"}}
 * made a water bottle. Since 1.20.5 that data lives in components, and Neo Mantle used to put the whole tag into custom
 * data, so a stack written the 1.20.1 way lost its potion, enchantments or name. {@link #legacyItem} runs the tag through
 * vanilla's own item stack upgrade (the one that upgrades 1.20.4 worlds), which turns the vanilla keys into components
 * and keeps everything else as custom data, so the stack comes out as it did in 1.20.1.
 * <p>
 * Components other than custom data are written to JSON as {@code "components"}, next to {@code "nbt"} (see
 * {@link ItemStackLoadable#parseComponents}). In packets the
 * layout stays item, count and custom data NBT, with the other components inside that NBT under {@value #PACKET_KEY},
 * so an older Neo Mantle on the other side still reads the packet and just keeps that key as custom data.
 */
public final class StackComponents {
  private StackComponents() {}

  private static final Logger LOG = LogManager.getLogger("mantle-stack-components");
  /** Data version of Minecraft 1.20.1, the version stack NBT in JSON is written for */
  private static final int LEGACY_DATA_VERSION = 3465;
  /** Key in packet NBT holding the components other than custom data */
  public static final String PACKET_KEY = "neomantle:components";


  /* Registry access */

  /** Gets ops for the given format with registry access if available */
  private static <T> DynamicOps<T> ops(DynamicOps<T> base, @Nullable RegistryOps<?> registries) {
    return registries != null ? registries.withParent(base) : base;
  }

  /** Gets NBT ops for a packet, with the registry access of the connection if it has one */
  private static DynamicOps<Tag> packetOps(FriendlyByteBuf buffer) {
    if (buffer instanceof RegistryFriendlyByteBuf registryBuffer) {
      return registryBuffer.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }
    return NbtOps.INSTANCE;
  }


  /* Legacy NBT */

  /**
   * Makes an item stack from 1.20.1 item NBT, turning vanilla data into components.
   * @param item        Item, not air
   * @param count       Stack count, above 0
   * @param nbt         1.20.1 item tag, may be null
   * @param registries  Registry access for components that refer to registries, such as enchantments. Without it those are kept as custom data.
   * @return  Item stack
   */
  public static ItemStack legacyItem(Item item, int count, @Nullable CompoundTag nbt, @Nullable RegistryOps<?> registries) {
    ItemStack stack = new ItemStack(item, count);
    if (nbt != null && !nbt.isEmpty()) {
      stack.applyComponents(legacyComponents(item, nbt, registries));
    }
    return stack;
  }

  /**
   * Turns 1.20.1 item NBT into components without making a stack, for data read before item components are bound.
   * @param item        Item the NBT belongs to, not air
   * @param nbt         1.20.1 item tag
   * @param registries  Registry access for components that refer to registries, such as enchantments. Without it those are kept as custom data.
   * @return  Components for the stack: vanilla data as components, everything else as custom data
   */
  public static DataComponentPatch legacyComponents(Item item, CompoundTag nbt, @Nullable RegistryOps<?> registries) {
    PatchedDataComponentMap result = new PatchedDataComponentMap(DataComponentMap.EMPTY);
    if (nbt.isEmpty()) {
      return result.asPatch();
    }
    CompoundTag old = new CompoundTag();
    old.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
    old.putByte("Count", (byte)1);
    old.put("tag", nbt.copy());
    CompoundTag components = null;
    try {
      Dynamic<Tag> fixed = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, old),
                                                            LEGACY_DATA_VERSION, SharedConstants.getCurrentVersion().dataVersion().version());
      if (fixed.getValue() instanceof CompoundTag fixedTag && fixedTag.get("components") instanceof CompoundTag tag) {
        components = tag;
      }
    } catch (RuntimeException e) {
      LOG.debug("Could not upgrade the NBT of {}, keeping it as custom data", old, e);
    }
    if (components == null) {
      result.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
      return result.asPatch();
    }
    // read each component on its own, so one that cannot be read does not lose the rest
    DynamicOps<Tag> ops = ops(NbtOps.INSTANCE, registries);
    CompoundTag unread = new CompoundTag();
    for (String key : components.keySet()) {
      Tag value = components.get(key);
      CompoundTag single = new CompoundTag();
      single.put(key, value);
      DataResult<DataComponentPatch> patch = DataComponentPatch.CODEC.parse(ops, single);
      if (patch.result().isPresent()) {
        result.applyPatch(patch.result().get());
      } else {
        unread.put(key, value);
      }
    }
    if (!unread.isEmpty()) {
      // keep what could not be read where it was before, so nothing is silently dropped
      LOG.debug("Could not read components {} of {}, keeping the original NBT as custom data", unread.keySet(), old);
      result.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
    }
    return result.asPatch();
  }

  /** Gets the components of a patch other than custom data */
  private static DataComponentPatch withoutCustomData(DataComponentPatch patch) {
    return patch.forget(type -> type == DataComponents.CUSTOM_DATA);
  }


  /* Components */

  /** Checks if the stack has components other than custom data */
  public static boolean hasComponents(ItemStack stack) {
    return !withoutCustomData(stack.getComponentsPatch()).isEmpty();
  }

  /** Checks if the stack has components other than custom data */
  public static boolean hasComponents(FluidStack stack) {
    return !withoutCustomData(stack.getComponentsPatch()).isEmpty();
  }


  /* Packets */

  /** Gets the NBT to write for an item stack in a packet: its custom data plus its other components under {@value #PACKET_KEY} */
  @Nullable
  public static CompoundTag toPacket(ItemStack stack, FriendlyByteBuf buffer) {
    CustomData data = stack.get(DataComponents.CUSTOM_DATA);
    return toPacket(data == null ? null : data.copyTag(), stack.getComponentsPatch(), buffer);
  }

  /** Gets the NBT to write for a fluid stack in a packet: its custom data plus its other components under {@value #PACKET_KEY} */
  @Nullable
  public static CompoundTag toPacket(FluidStack stack, FriendlyByteBuf buffer) {
    CustomData data = stack.get(DataComponents.CUSTOM_DATA);
    return toPacket(data == null ? null : data.copyTag(), stack.getComponentsPatch(), buffer);
  }

  /** Adds the components of the patch other than custom data to the packet NBT */
  @Nullable
  private static CompoundTag toPacket(@Nullable CompoundTag nbt, DataComponentPatch patch, FriendlyByteBuf buffer) {
    patch = withoutCustomData(patch);
    if (patch.isEmpty()) {
      return nbt;
    }
    DataResult<Tag> encoded = DataComponentPatch.CODEC.encodeStart(packetOps(buffer), patch);
    if (encoded.result().isEmpty()) {
      LOG.warn("Could not send stack components {}: {}", patch, encoded.error().map(DataResult.Error::message).orElse(""));
      return nbt;
    }
    CompoundTag tag = nbt == null ? new CompoundTag() : nbt;
    tag.put(PACKET_KEY, encoded.result().get());
    return tag;
  }

  /**
   * Splits packet NBT into custom data and the other components.
   * @param nbt     NBT read from the packet, changed in place: the components are removed
   * @param buffer  Packet buffer, for registry access
   * @return  Components to apply after the custom data, or null if none
   */
  @Nullable
  public static DataComponentPatch fromPacket(@Nullable CompoundTag nbt, FriendlyByteBuf buffer) {
    if (nbt == null || !nbt.contains(PACKET_KEY)) {
      return null;
    }
    Tag tag = nbt.get(PACKET_KEY);
    nbt.remove(PACKET_KEY);
    DataResult<DataComponentPatch> result = DataComponentPatch.CODEC.parse(packetOps(buffer), tag);
    if (result.error().isPresent()) {
      LOG.error("Could not read stack components {} from a packet: {}", tag, result.error().get().message());
    }
    return result.result().orElse(null);
  }
}
