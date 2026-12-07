package slimeknights.mantle.data.loadable.common;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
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
import java.util.function.Supplier;

/**
 * Stack data beyond custom data for loadables, which read and write stacks the 1.20.1 way.
 * <p>
 * In 1.20.1 the {@code "nbt"} of an item stack in JSON was the whole item tag, so {@code {"Potion": "minecraft:water"}}
 * made a water bottle. Since 1.20.5 that data lives in components, and Neo Mantle used to put the whole tag into custom
 * data, so a stack written the 1.20.1 way lost its potion, enchantments or name. {@link #legacyItem} runs the tag through
 * vanilla's own item stack upgrade (the one that upgrades 1.20.4 worlds), which turns the vanilla keys into components
 * and keeps everything else as custom data, so the stack comes out as it did in 1.20.1.
 * <p>
 * Components other than custom data are written to JSON as {@code "components"}, next to {@code "nbt"}. In packets the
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
  /** Registry access of the data currently loading or saving, for components that refer to registries */
  private static final ThreadLocal<RegistryOps<?>> REGISTRIES = new ThreadLocal<>();


  /* Registry access */

  /**
   * Runs the action with the registry access of the given ops, if they have any.
   * Used where Mantle bridges codecs to loadables, so stacks read while recipes load can resolve every component.
   */
  public static <T> T withRegistries(DynamicOps<?> ops, Supplier<T> action) {
    if (!(ops instanceof RegistryOps<?> registryOps)) {
      return action.get();
    }
    RegistryOps<?> previous = REGISTRIES.get();
    REGISTRIES.set(registryOps);
    try {
      return action.get();
    } finally {
      if (previous == null) {
        REGISTRIES.remove();
      } else {
        REGISTRIES.set(previous);
      }
    }
  }

  /** Gets the registry access of the data currently loading, or null outside of it */
  @Nullable
  public static RegistryOps<?> currentRegistries() {
    return REGISTRIES.get();
  }

  /** Gets ops for the given format with registry access if available */
  private static <T> DynamicOps<T> ops(DynamicOps<T> base, @Nullable RegistryOps<?> registries) {
    return registries != null ? registries.withParent(base) : base;
  }

  /** Gets NBT ops for a packet, with the registry access of the connection if it has one */
  private static DynamicOps<Tag> packetOps(FriendlyByteBuf buffer) {
    if (buffer instanceof RegistryFriendlyByteBuf registryBuffer) {
      return registryBuffer.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }
    return ops(NbtOps.INSTANCE, currentRegistries());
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
    if (nbt == null || nbt.isEmpty()) {
      return stack;
    }
    CompoundTag old = new CompoundTag();
    old.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
    old.putByte("Count", (byte)1);
    old.put("tag", nbt.copy());
    CompoundTag components = null;
    try {
      Dynamic<Tag> fixed = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, old),
                                                            LEGACY_DATA_VERSION, SharedConstants.getCurrentVersion().getDataVersion().getVersion());
      if (fixed.getValue() instanceof CompoundTag fixedTag && fixedTag.get("components") instanceof CompoundTag tag) {
        components = tag;
      }
    } catch (RuntimeException e) {
      LOG.debug("Could not upgrade the NBT of {}, keeping it as custom data", old, e);
    }
    if (components == null) {
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
      return stack;
    }
    // apply each component on its own, so one that cannot be read does not lose the rest
    DynamicOps<Tag> ops = ops(NbtOps.INSTANCE, registries);
    CompoundTag unread = new CompoundTag();
    for (String key : components.getAllKeys()) {
      Tag value = components.get(key);
      CompoundTag single = new CompoundTag();
      single.put(key, value);
      DataResult<DataComponentPatch> patch = DataComponentPatch.CODEC.parse(ops, single);
      if (patch.result().isPresent()) {
        stack.applyComponents(patch.result().get());
      } else {
        unread.put(key, value);
      }
    }
    if (!unread.isEmpty()) {
      // keep what could not be read where it was before, so nothing is silently dropped
      LOG.debug("Could not read components {} of {}, keeping the original NBT as custom data", unread.getAllKeys(), old);
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
    }
    return stack;
  }

  /** Gets the components of a patch other than custom data */
  private static DataComponentPatch withoutCustomData(DataComponentPatch patch) {
    return patch.forget(type -> type == DataComponents.CUSTOM_DATA);
  }


  /* JSON */

  /** Gets the components of the stack other than custom data as JSON, or null if it has none or they cannot be written */
  @Nullable
  public static JsonElement toJson(ItemStack stack) {
    return toJson(stack.getComponentsPatch());
  }

  /** Gets the components of the stack other than custom data as JSON, or null if it has none or they cannot be written */
  @Nullable
  public static JsonElement toJson(FluidStack stack) {
    return toJson(stack.getComponentsPatch());
  }

  /** Gets the components of the patch other than custom data as JSON, or null if none or they cannot be written */
  @Nullable
  private static JsonElement toJson(DataComponentPatch patch) {
    patch = withoutCustomData(patch);
    if (patch.isEmpty()) {
      return null;
    }
    DataResult<JsonElement> result = DataComponentPatch.CODEC.encodeStart(ops(JsonOps.INSTANCE, currentRegistries()), patch);
    if (result.error().isPresent()) {
      LOG.warn("Could not write stack components {}: {}", patch, result.error().get().message());
    }
    return result.result().orElse(null);
  }

  /** Reads stack components from JSON, or null if they cannot be read */
  @Nullable
  public static DataComponentPatch fromJson(JsonElement json) {
    DataResult<DataComponentPatch> result = DataComponentPatch.CODEC.parse(ops(JsonOps.INSTANCE, currentRegistries()), json);
    if (result.error().isPresent()) {
      LOG.error("Could not read stack components {}: {}", json, result.error().get().message());
    }
    return result.result().orElse(null);
  }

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
