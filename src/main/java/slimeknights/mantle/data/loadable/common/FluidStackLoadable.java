package slimeknights.mantle.data.loadable.common;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import slimeknights.mantle.data.loadable.ErrorFactory;
import slimeknights.mantle.data.loadable.Loadable;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.field.LoadableField;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.util.typed.TypedMap;

import javax.annotation.Nullable;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/** Loadable for a fluid stack */
@SuppressWarnings("unused")  // API
public class FluidStackLoadable {
  private FluidStackLoadable() {}

  /* reused lambdas */
  /** Getter for an item from a stack */
  private static final Function<FluidStack,Fluid> FLUID_GETTER = FluidStack::getFluid;
  /** Checks if a stack can be serialized to a primitive, ignoring count */
  private static final Predicate<FluidStack> COMPACT_NBT = stack -> !hasTag(stack) && !StackComponents.hasComponents(stack);
  /** Maps a fluid stack that may be empty to a strictly not empty one */
  private static final BiFunction<FluidStack,ErrorFactory,FluidStack> NOT_EMPTY = (stack, error) -> {
    if (stack.isEmpty()) {
      throw error.create("FluidStack cannot be empty");
    }
    return stack;
  };

  /* fields */
  /** Field for an optional fluid */
  private static final LoadableField<Fluid,FluidStack> FLUID = Loadables.FLUID.defaultField("fluid", Fluids.EMPTY, false, FLUID_GETTER);
  /** Field for fluid stack count that allows empty */
  private static final LoadableField<Integer,FluidStack> AMOUNT = IntLoadable.FROM_ZERO.requiredField("amount", FluidStack::getAmount);
  /** Field for fluid stack count */
  private static final LoadableField<CompoundTag,FluidStack> NBT = NBTLoadable.ALLOW_STRING.nullableField("nbt", FluidStackLoadable::getTag);
  /** Same as {@link #NBT} for packets, writing the given NBT so the packet layout stays the same */
  private static final LoadableField<CompoundTag,CompoundTag> PACKET_NBT = NBTLoadable.ALLOW_STRING.nullableField("nbt", Function.identity());


  /* Optional */
  /** Single item which may be empty with an amount of 1000 */
  public static final Loadable<FluidStack> OPTIONAL_BUCKET = fixedSize(FluidType.BUCKET_VOLUME);
  /** Loadable for a stack that may be empty with variable count */
  public static final RecordLoadable<FluidStack> OPTIONAL_STACK = RecordLoadable.create(FLUID, AMOUNT, (fluid, count) -> makeStack(fluid, count, null));
  /** Loadable for a stack that may be empty with NBT and an amount of 1000 */
  public static final RecordLoadable<FluidStack> OPTIONAL_BUCKET_NBT = fixedSizeNBT(FluidType.BUCKET_VOLUME);
  /** Loadable for a stack that may be empty with variable count and NBT */
  public static final RecordLoadable<FluidStack> OPTIONAL_STACK_NBT = new NBTStack(0);


  /* Required */
  /** Single item which may not be empty with an amount of 1000 */
  public static final Loadable<FluidStack> REQUIRED_BUCKET = notEmpty(OPTIONAL_BUCKET);
  /** Loadable for a stack that may not be empty with variable count */
  public static final RecordLoadable<FluidStack> REQUIRED_STACK = notEmpty(OPTIONAL_STACK);
  /** Loadable for a stack that may not be empty with NBT and an amount of 1000 */
  public static final RecordLoadable<FluidStack> REQUIRED_BUCKET_NBT = notEmpty(OPTIONAL_BUCKET_NBT);
  /** Loadable for a stack that may not be empty with variable count and NBT */
  public static final RecordLoadable<FluidStack> REQUIRED_STACK_NBT = notEmpty(OPTIONAL_STACK_NBT);


  /* Helpers */

  /** Makes an item stack from the given parameters */
  private static FluidStack makeStack(Fluid fluid, int amount, @Nullable CompoundTag nbt) {
    if (fluid == Fluids.EMPTY || amount <= 0) {
      return FluidStack.EMPTY;
    }
    FluidStack stack = new FluidStack(fluid, amount);
    // NBT on a stack is stored as the custom data component since 1.20.5
    if (nbt != null && !nbt.isEmpty()) {
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
    }
    return stack;
  }

  /** Gets the custom data NBT from a stack, or null if absent */
  @Nullable
  private static CompoundTag getTag(FluidStack stack) {
    CustomData data = stack.getComponents().get(DataComponents.CUSTOM_DATA);
    return data == null ? null : data.copyTag();
  }

  /** Checks if a stack has custom data NBT */
  private static boolean hasTag(FluidStack stack) {
    CustomData data = stack.getComponents().get(DataComponents.CUSTOM_DATA);
    return data != null && !data.isEmpty();
  }

  /** Creates a loadable for a stack with a single item */
  public static Loadable<FluidStack> fixedSize(int amount) {
    if (amount <= 0) {
      throw new IllegalArgumentException("Count must be positive, received " + amount);
    }
    return Loadables.FLUID.map(fluid -> makeStack(fluid, amount, null), FLUID_GETTER);
  }

  /** Creates a loadable for a stack with a single item */
  public static RecordLoadable<FluidStack> fixedSizeNBT(int amount) {
    if (amount <= 0) {
      throw new IllegalArgumentException("Amount must be positive, received " + amount);
    }
    return new NBTStack(amount).compact(OPTIONAL_BUCKET, COMPACT_NBT);
  }

  /** Creates a non-empty variant of the loadable */
  public static Loadable<FluidStack> notEmpty(Loadable<FluidStack> loadable) {
    return loadable.validate(NOT_EMPTY);
  }

  /** Creates a non-empty variant of the loadable */
  public static RecordLoadable<FluidStack> notEmpty(RecordLoadable<FluidStack> loadable) {
    return loadable.validate(NOT_EMPTY);
  }

  /**
   * Loadable for a fluid stack with NBT and other components. JSON and packets keep the layout of fluid, amount and NBT,
   * with components other than custom data in {@code "components"} in JSON and inside the NBT in packets, see {@link StackComponents}.
   * @param amount  Fixed amount, or 0 to read the amount
   */
  private record NBTStack(int amount) implements RecordLoadable<FluidStack> {
    private int amount(JsonObject json, TypedMap context) {
      return amount > 0 ? amount : AMOUNT.get(json, context);
    }

    @Override
    public FluidStack deserialize(JsonObject json, TypedMap context) {
      FluidStack stack = makeStack(FLUID.get(json, context), amount(json, context), NBT.get(json, context));
      // components other than custom data, written by newer Neo Mantle; older versions ignore the key
      if (json.has("components") && !stack.isEmpty()) {
        DataComponentPatch components = StackComponents.fromJson(json.get("components"));
        if (components != null) {
          stack.applyComponents(components);
        }
      }
      return stack;
    }

    @Override
    public void serialize(FluidStack stack, JsonObject json) {
      FLUID.serialize(stack, json);
      if (amount == 0) {
        AMOUNT.serialize(stack, json);
      }
      NBT.serialize(stack, json);
      JsonElement components = StackComponents.toJson(stack);
      if (components != null) {
        json.add("components", components);
      }
    }

    @Override
    public FluidStack decode(FriendlyByteBuf buffer, TypedMap context) {
      Fluid fluid = FLUID.decode(buffer, context);
      int amount = this.amount > 0 ? this.amount : AMOUNT.decode(buffer, context);
      CompoundTag nbt = NBT.decode(buffer, context);
      DataComponentPatch components = StackComponents.fromPacket(nbt, buffer);
      FluidStack stack = makeStack(fluid, amount, nbt);
      if (components != null && !stack.isEmpty()) {
        stack.applyComponents(components);
      }
      return stack;
    }

    @Override
    public void encode(FriendlyByteBuf buffer, FluidStack stack) {
      FLUID.encode(buffer, stack);
      if (amount == 0) {
        AMOUNT.encode(buffer, stack);
      }
      PACKET_NBT.encode(buffer, StackComponents.toPacket(stack, buffer));
    }
  }
}
