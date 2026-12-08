package slimeknights.mantle.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.MapCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionContext.ElementSuggestionType;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagKey;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Argument that can be either a tag or a value. Like vanilla's resource or tag arguments but without a required registry,
 * and without checking that the value or tag exists.
 */
public record ResourceOrTagKeyArgument<T>(@Nullable ResourceKey<? extends Registry<T>> registry) implements SerializableArgument.ContextFree<ResourceOrTagKeyArgument.Result> {
  private static final Collection<String> EXAMPLES = Arrays.asList("foo", "foo:bar", "012", "#skeletons", "#minecraft:skeletons");

  /* Serializing, since 26.4 every argument type sent to clients needs a codec and a stream codec */
  @SuppressWarnings({"unchecked", "rawtypes"})
  private static final MapCodec<ResourceOrTagKeyArgument<?>> MAP_CODEC = Identifier.CODEC.optionalFieldOf("registry").xmap(
    registry -> new ResourceOrTagKeyArgument(registry.map(ResourceKey::createRegistryKey).orElse(null)),
    argument -> Optional.ofNullable(argument.registry).map(ResourceKey::identifier));
  /** Same layout as before 26.4: the registry ID, or an empty string for no registry */
  @SuppressWarnings({"unchecked", "rawtypes"})
  private static final StreamCodec<ByteBuf, ResourceOrTagKeyArgument<?>> STREAM_CODEC = ByteBufCodecs.STRING_UTF8.map(
    str -> new ResourceOrTagKeyArgument(str.isEmpty() ? null : ResourceKey.createRegistryKey(Identifier.parse(str))),
    argument -> argument.registry == null ? "" : argument.registry.identifier().toString());
  /** Argument type, registered as {@code mantle:resource_or_tag_key} */
  public static final SerializableArgument.Type<ResourceOrTagKeyArgument<?>> TYPE = new SerializableArgument.Type<>(MAP_CODEC, STREAM_CODEC);

  @SuppressWarnings({"unchecked", "rawtypes"})
  @Override
  public SerializableArgument.Type<? extends SerializableArgument.ContextFree<Result>> type() {
    return (SerializableArgument.Type) TYPE;
  }

  /** Creates an argument */
  public static ArgumentType<Result> key() {
    return new ResourceOrTagKeyArgument<>(null).toBrigadier();
  }

  /** Creates an argument */
  public static <T> ArgumentType<Result> registry(ResourceKey<? extends Registry<T>> registry) {
    return new ResourceOrTagKeyArgument<>(registry).toBrigadier();
  }

  /** Gets the result */
  public static Result get(CommandContext<CommandSourceStack> context, String key) {
    return context.getArgument(key, Result.class);
  }

  @Override
  public Result parse(StringReader reader) throws CommandSyntaxException {
    // tag
    if (reader.canRead() && reader.peek() == '#') {
      int pos = reader.getCursor();
      try {
        reader.skip();
        return new Result(Identifier.read(reader), true);
      } catch (CommandSyntaxException ex) {
        reader.setCursor(pos);
        throw ex;
      }
    }
    return new Result(Identifier.read(reader), false);
  }

  @Override
  public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
    if (registry != null) {
      return context.getSource().suggestRegistryElements(context, registry, ElementSuggestionType.ALL, builder);
    }
    return Suggestions.empty();
  }

  @Override
  public Collection<String> getExamples() {
    return EXAMPLES;
  }

  /** Result for this argument type */
  public record Result(Identifier location, boolean isTag) {
    /** Creates a resource key from the result */
    public <T> TagKey<T> resource(ResourceKey<? extends Registry<T>> registry) {
      if (isTag) {
        throw new IllegalStateException("Cannot create a resource key for a tag result");
      } else {
        return TagKey.create(registry, location);
      }
    }

    /** Creates a tag key from the result */
    public <T> TagKey<T> tag(ResourceKey<? extends Registry<T>> registry) {
      if (isTag) {
        return TagKey.create(registry, location);
      } else {
        throw new IllegalStateException("Cannot create a tag for a value result");
      }
    }

    /** Creates a tag entry from this result */
    public TagEntry tagEntry() {
      if (isTag) {
        return TagEntry.tag(location);
      } else {
        return TagEntry.element(location);
      }
    }

    /** Gets a string representation of this result */
    @Override
    public String toString() {
      if (isTag) {
        return '#' + location.toString();
      }
      return location.toString();
    }
  }
}
