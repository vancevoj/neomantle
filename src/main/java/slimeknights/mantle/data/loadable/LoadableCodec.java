package slimeknights.mantle.data.loadable;

import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import slimeknights.mantle.data.JsonCodec;
import slimeknights.mantle.data.loadable.common.StackComponents;

/** Implementation of a codec using a loadable. Note this will be inefficient comparatively when using {@link net.minecraft.nbt.NbtOps} */
public record LoadableCodec<T>(Loadable<T> loadable) implements JsonCodec<T> {
  @Override
  public T deserialize(JsonElement element, DynamicOps<?> ops) {
    // registry access lets stacks resolve every component, such as enchantments
    return StackComponents.withRegistries(ops, () -> loadable.convert(element, "codec"));
  }

  @Override
  public JsonElement serialize(T object, DynamicOps<?> ops) {
    return StackComponents.withRegistries(ops, () -> loadable.serialize(object));
  }
}
