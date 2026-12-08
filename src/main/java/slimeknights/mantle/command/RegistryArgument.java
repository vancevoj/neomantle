package slimeknights.mantle.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus.Internal;

import static slimeknights.mantle.Mantle.getResource;

/**
 * Argument type that supports any vanilla registry. Due to the lack of context, not a true argument type but rather helpers.
 * TODO 1.21: move to {@link slimeknights.mantle.command.argument}.
 * @see slimeknights.mantle.command.argument.TagSourceArgument
 */
public class RegistryArgument {
  /* Name is invalid */
  private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(name -> Component.translatable("command.mantle.registry.not_found", String.valueOf(name)));

  // suggestion providers
  /** Suggestion provider for a registry */
  public static SuggestionProvider<CommandSourceStack> REGISTRY;
  /** Suggestion provider for all valid tags in a registry */
  public static SuggestionProvider<CommandSourceStack> TAG;
  /** Suggestion provider for all values in a registry */
  public static SuggestionProvider<CommandSourceStack> VALUE;

  /** Creates all suggestion providers. Since 26.4 the client asks the server for these suggestions. */
  @Internal
  static void registerSuggestions() {
    REGISTRY = SuggestionProviders.serverOnly((server, context, builder) ->
      SuggestionContext.suggestResource(server.registryAccess().registries().map(entry -> entry.key().identifier()), builder));
    // TODO 1.21: rename to "registry_tags"
    TAG = SuggestionProviders.serverOnly((server, context, builder) -> {
      Registry<?> result = get(server, context, "type");
      return SuggestionContext.suggestResource(result.getTags().map(tag -> tag.key().location()), builder);
    });
    VALUE = SuggestionProviders.serverOnly((server, context, builder) -> {
      Registry<?> result = get(server, context, "type");
      return SuggestionContext.suggestResource(result.keySet(), builder);
    });
  }

  /** Creates an argument instance */
  public static ArgumentType<Identifier> registry() {
    return IdentifierArgument.id();
  }

  /** Creates an argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> argument() {
    return Commands.argument("type", registry()).suggests(REGISTRY);
  }

  /**
   * Gets the result of this argument.
   * TODO 1.21: rename to {@code get}
   */
  public static Registry<?> getResult(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
    return get(context.getSource().getServer(), context, name);
  }

  /** Gets the result of this argument */
  public static Registry<?> get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    return getResult(context, "type");
  }

  /** Gets the registry named by the argument from the registries of the server */
  private static Registry<?> get(MinecraftServer server, CommandContext<?> context, String name) throws CommandSyntaxException {
    Identifier id = context.getArgument(name, Identifier.class);
    return server.registryAccess()
                 .lookup(ResourceKey.createRegistryKey(id))
                 .orElseThrow(() -> NOT_FOUND.create(id));
  }
}
