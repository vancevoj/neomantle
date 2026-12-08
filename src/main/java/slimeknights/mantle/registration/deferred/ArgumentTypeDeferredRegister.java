package slimeknights.mantle.registration.deferred;

import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;

/**
 * Register for command argument types.
 * <p>
 * Since 26.4 an argument type is a {@link SerializableArgument} whose {@link SerializableArgument#type()} returns a
 * {@link SerializableArgument.Type} (codec and stream codec), and that type is what gets registered. Context free
 * arguments without settings use {@link SerializableArgument#singletonType(SerializableArgument)}.
 */
@SuppressWarnings("UnusedReturnValue")
public class ArgumentTypeDeferredRegister extends DeferredRegisterWrapper<SerializableArgument.Type<?>> {
  public ArgumentTypeDeferredRegister(String modID) {
    super(Registries.COMMAND_ARGUMENT_TYPE, modID);
  }

  /**
   * Registers an argument type
   * @param name  Name of the argument
   * @param type  Supplier to the argument type, normally a static field of the argument class
   * @param <A>  Argument class
   * @return  Registry object
   */
  public <A extends SerializableArgument<?>> DeferredHolder<SerializableArgument.Type<?>, SerializableArgument.Type<A>> register(String name, Supplier<SerializableArgument.Type<A>> type) {
    return register.register(name, type);
  }
}
