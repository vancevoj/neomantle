package slimeknights.mantle.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.neoforge.common.world.BiomeModifier;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.util.JsonHelper;

import java.nio.file.Path;

import static net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.BIOME_MODIFIERS;

/**
 * Helpers to remove various non-recipe data.
 * @see RemoveRecipesCommand
 */
public class RemoveDataCommand {
  /* Name is invalid */
  private static final Dynamic2CommandExceptionType INVALID_REGISTRY = new Dynamic2CommandExceptionType((name, registry) -> Mantle.makeComponent("command", "key.wrong_registry", String.valueOf(name), String.valueOf(registry)));
  // success
  /** Translation key for successfully removing structure sets */
  private static final String STRUCTURE_SET_SUCCESS = Mantle.makeDescriptionId("command", "remove_data.structure.success");
  /** Translation key for successfully removing biome modifiers */
  private static final String BIOME_MODIFIER_SUCCESS = Mantle.makeDescriptionId("command", "remove_data.biome_modifier.success");

  /**
   * Registers this sub command with the root command
   * @param subCommand Command builder
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand) {
    subCommand
      .then(Commands.literal("structure_set")
        .then(Commands.argument("id", IdentifierArgument.id()).suggests(suggestKeys(Registries.STRUCTURE_SET))
          .executes(RemoveDataCommand::removeStructureSet)))
      .then(Commands.literal("biome_modifier")
        .then(Commands.argument("id", IdentifierArgument.id()).suggests(suggestKeys(BIOME_MODIFIERS))
          .executes(RemoveDataCommand::removeBiomeModifier)));
  }

  /** Suggests the keys of the given registry, asking the server since 26.4 */
  private static SuggestionProvider<CommandSourceStack> suggestKeys(ResourceKey<? extends Registry<?>> registry) {
    return SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggestResource(
      server.registryAccess().lookup(registry).map(lookup -> lookup.listElementIds().map(ResourceKey::identifier)).orElse(java.util.stream.Stream.empty()), builder));
  }

  /** Fetches a resource key for the given registry. The vanilla resource key argument is gone since 26.4, the argument is a plain ID. */
  private static <T> ResourceKey<T> getResourceKey(CommandContext<CommandSourceStack> context, String name, ResourceKey<Registry<T>> registry) throws CommandSyntaxException {
    return ResourceKey.create(registry, IdentifierArgument.getId(context, name));
  }

  /** Empties the given structure set */
  private static int removeStructureSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    ResourceKey<StructureSet> id = getResourceKey(context, "id", Registries.STRUCTURE_SET);

    // start by fetching the existing structure set JSON
    Identifier setLocation = JsonHelper.wrap(id.identifier(), Registries.STRUCTURE_SET.identifier().getPath() + '/' , ".json");

    // determine the path for the resulting datapack
    Path pack = GeneratePackHelper.getDatapackPath(context.getSource().getServer());
    GeneratePackHelper.saveMcmeta(pack);

    // save the final JSON
    Path path = pack.resolve(PackType.SERVER_DATA.getDirectory()).resolve(setLocation.getNamespace() + '/' + setLocation.getPath());
    if (!GeneratePackHelper.saveConditionRemove(context.getSource().getServer().registryAccess(), path)) {
      throw GeneratePackHelper.FAILED_SAVE.create(id.identifier().toString());
    }

    // send success
    float time = (System.nanoTime() - startTime) / 1000000f;
    context.getSource().sendSuccess(() -> Component.translatable(STRUCTURE_SET_SUCCESS, id.identifier().toString(), time, GeneratePackHelper.getOutputComponent(pack)), true);
    return 1;
  }

  /**
   * Removes the given biome modifier.
   * NeoForge 26.3 has no none biome modifier type anymore, so like structure sets this overrides the file with a never condition, which skips the registry entry.
   */
  private static int removeBiomeModifier(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    ResourceKey<BiomeModifier> id = getResourceKey(context, "id", BIOME_MODIFIERS);

    // start by fetching the existing structure set JSON
    Identifier modifierLocation = JsonHelper.wrap(id.identifier(), BIOME_MODIFIERS.identifier().getNamespace() + '/' + BIOME_MODIFIERS.identifier().getPath() + '/', ".json");

    // determine the path for the resulting datapack
    Path pack = GeneratePackHelper.getDatapackPath(context.getSource().getServer());
    GeneratePackHelper.saveMcmeta(pack);

    Path path = pack.resolve(PackType.SERVER_DATA.getDirectory()).resolve(modifierLocation.getNamespace() + '/' + modifierLocation.getPath());
    if (!GeneratePackHelper.saveConditionRemove(context.getSource().getServer().registryAccess(), path)) {
      throw GeneratePackHelper.FAILED_SAVE.create(id.identifier().toString());
    }

    // send success
    float time = (System.nanoTime() - startTime) / 1000000f;
    context.getSource().sendSuccess(() -> Component.translatable(BIOME_MODIFIER_SUCCESS, id.identifier().toString(), time, GeneratePackHelper.getOutputComponent(pack)), true);
    return 1;
  }
}
