package slimeknights.mantle.command.argument;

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
import net.minecraft.core.RegistryAccess.RegistryEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.ApiStatus.Internal;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static slimeknights.mantle.Mantle.getResource;

/**
 * Argument type that supports any vanilla registry plus custom tag sources. Due to the lack of context, not a true argument type but rather helpers.
 * @see slimeknights.mantle.command.RegistryArgument
 */
public class TagSourceArgument {
  /* Name is invalid */
  private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(name -> Component.translatable("command.mantle.tag_source.not_found", String.valueOf(name)));
  /** Map of non-registry tag sources */
  private static final Map<ResourceKey<? extends Registry<?>>,TagSource<?>> CUSTOM_TAG_SOURCES = new HashMap<>();

  // suggestion providers
  /** Suggestion provider for a tag source */
  public static SuggestionProvider<CommandSourceStack> SOURCE;
  /** Suggestion provider for all valid tags in a tag source */
  public static SuggestionProvider<CommandSourceStack> TAG;
  /** Suggestion provider for all values in a registry */
  public static SuggestionProvider<CommandSourceStack> VALUE;
  /** Suggestion provider for all tags or values in a registry */
  public static SuggestionProvider<CommandSourceStack> ENTRY;

  /** Creates all suggestion providers. Since 26.4 the client asks the server for these suggestions. */
  @Internal
  public static void registerSuggestions() {
    SOURCE = SuggestionProviders.serverOnly((server, context, builder) ->
      SuggestionContext.suggestResource(allKeys(server).map(ResourceKey::identifier), builder));
    TAG = SuggestionProviders.serverOnly((server, context, builder) -> {
      TagSource<?> result = get(server, context);
      return SuggestionContext.suggestResource(result.tagKeys().map(TagKey::location), builder);
    });
    VALUE = SuggestionProviders.serverOnly((server, context, builder) -> {
      TagSource<?> result = get(server, context);
      return SuggestionContext.suggestResource(result.valueKeys(), builder);
    });
    ENTRY = SuggestionProviders.serverOnly((server, context, builder) -> {
      TagSource<?> result = get(server, context);
      // entries
      SuggestionContext.suggestResource(result.valueKeys(), builder);
      // tags
      SuggestionContext.suggestResource(result.tagKeys().map(TagKey::location), builder, "#");
      return builder.buildFuture();
    });
  }

  /** Registers a non-registry tag source */
  @SuppressWarnings("unused")
  public static <T> TagSource<T> registerCustom(TagSource<T> source) {
    TagSource<?> existing = CUSTOM_TAG_SOURCES.putIfAbsent(source.key(), source);
    if (existing != null) {
      throw new IllegalArgumentException("Duplicate custom tag source: " + source.key());
    }
    return source;
  }


  /* Argument creation */

  /** Creates an argument instance */
  public static ArgumentType<Identifier> source() {
    return IdentifierArgument.id();
  }

  /** Creates an argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> argument() {
    return Commands.argument("type", source()).suggests(SOURCE);
  }

  /** Creates a tag argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> tagArgument(String key) {
    return Commands.argument(key, IdentifierArgument.id()).suggests(TAG);
  }

  /** Creates a value argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> valueArgument(String key) {
    return Commands.argument(key, IdentifierArgument.id()).suggests(VALUE);
  }

  /** Creates an entry (tag or value) argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,ResourceOrTagKeyArgument.Result> entryArgument(String key) {
    return Commands.argument(key, ResourceOrTagKeyArgument.key()).suggests(ENTRY);
  }

  /** Gets a stream of all tag sources */
  public static Stream<TagSource<?>> allSources(CommandContext<CommandSourceStack> context) {
    return allSources(context.getSource().getServer());
  }

  /** Gets a stream of all tag sources */
  public static Stream<TagSource<?>> allSources(MinecraftServer server) {
    return Stream.concat(
      server.registryAccess().registries().map(entry -> new RegistryTagSource<>(entry.value())),
      CUSTOM_TAG_SOURCES.values().stream()
    );
  }

  /** Gets a stream of all tag source keys */
  public static Stream<ResourceKey<? extends Registry<?>>> allKeys(MinecraftServer server) {
    return Stream.concat(
      server.registryAccess().registries().map(RegistryEntry::key),
      CUSTOM_TAG_SOURCES.keySet().stream()
    );
  }


  /* Argument fetching */

  /** Gets the result of this argument */
  public static TagSource<?> get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    return get(context.getSource().getServer(), context);
  }

  /** Gets the result of this argument from the registries of the server */
  public static TagSource<?> get(MinecraftServer server, CommandContext<?> context) throws CommandSyntaxException {
    Identifier id = context.getArgument("type", Identifier.class);
    ResourceKey<? extends Registry<?>> key = ResourceKey.createRegistryKey(id);
    // try a custom source first, saves a lookup to the registry
    TagSource<?> custom = CUSTOM_TAG_SOURCES.get(key);
    if (custom != null) {
      return custom;
    }
    return new RegistryTagSource<>(server.registryAccess()
      .lookup(key)
      .orElseThrow(() -> NOT_FOUND.create(id)));
  }
}
