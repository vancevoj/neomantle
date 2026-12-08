package slimeknights.mantle.command;

import net.minecraft.network.chat.Component;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.Command;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.CommandPermissionLevels;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import slimeknights.mantle.command.argument.TagSourceArgument;
import slimeknights.mantle.command.tags.ModifyTagCommand;

import java.util.function.Consumer;

/**
 * Root command for all commands in mantle
 */
public class MantleCommand {
  /** Permission level that allows a user to build in spawn protected areas. Use with {@link Commands#hasPermission(PermissionCheck)} */
  public static final PermissionCheck PERMISSION_EDIT_SPAWN = CommandPermissionLevels.LEVEL_MODERATORS;
  /** Permission level that can run standard game commands, used by command blocks and functions */
  public static final PermissionCheck PERMISSION_GAME_COMMANDS = CommandPermissionLevels.LEVEL_GAMEMASTERS;
  /** Standard permission level for server operators */
  public static final PermissionCheck PERMISSION_PLAYER_COMMANDS = CommandPermissionLevels.LEVEL_ADMINS;
  /** Permission level for the server owner, server console, or the player in single player */
  public static final PermissionCheck PERMISSION_OWNER = CommandPermissionLevels.LEVEL_OWNERS;

  /** @deprecated use {@link RegistryArgument#TAG} or {@link TagSourceArgument#TAG} */
  @Deprecated(forRemoval = true)
  public static SuggestionProvider<CommandSourceStack> VALID_TAGS;
  /** @deprecated use {@link RegistryArgument#VALUE} or {@link TagSourceArgument#VALUE} */
  @Deprecated(forRemoval = true)
  public static SuggestionProvider<CommandSourceStack> REGISTRY_VALUES;
  /** @deprecated use {@link RegistryArgument#REGISTRY} or {@link TagSourceArgument#SOURCE} */
  @Deprecated(forRemoval = true)
  public static SuggestionProvider<CommandSourceStack> REGISTRY;

  /** Registers all Mantle command related content */
  public static void init() {
    RegistryArgument.registerSuggestions();
    VALID_TAGS = RegistryArgument.TAG;
    REGISTRY_VALUES = RegistryArgument.VALUE;
    REGISTRY = RegistryArgument.REGISTRY;
    TagSourceArgument.registerSuggestions();

    // register interesting sources
    SourcesCommand.register(Registries.LOOT_TABLE.identifier().getPath(), SuggestionProviders.serverOnly((server, context, builder)
      -> SuggestionContext.suggestResource(server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).listElementIds().map(ResourceKey::identifier), builder)));
    // recipes are a reloadable registry since 26.3, getRecipeNames is gone
    SourcesCommand.register("recipes", Registries.RECIPE.identifier().getPath(), ".json", SuggestionProviders.serverOnly((server, context, builder)
      -> SuggestionContext.suggestResource(server.getRecipeManager().getRecipes().stream().map(recipe -> recipe.id().identifier()), builder)));

    // add command listener
    NeoForge.EVENT_BUS.addListener(MantleCommand::registerCommand);
  }

  /** Registers a sub command for the root Mantle command */
  private static void register(LiteralArgumentBuilder<CommandSourceStack> root, String name, Consumer<LiteralArgumentBuilder<CommandSourceStack>> consumer) {
    LiteralArgumentBuilder<CommandSourceStack> subCommand = Commands.literal(name);
    consumer.accept(subCommand);
    root.then(subCommand);
  }

  /** Event listener to register the Mantle command */
  private static void registerCommand(RegisterCommandsEvent event) {
    LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("mantle");
    CommandBuildContext context = event.getBuildContext();

    // sub commands
    register(builder, "tags", b -> {
      register(b, "view", ViewTagCommand::register);
      register(b, "entries", DumpTagCommand::register);
      register(b, "dump", DumpAllTagsCommand::register);
      register(b, "for", TagsForCommand::register);
      register(b, "preference", TagPreferenceCommand::register);
      ModifyTagCommand.register(b);
    });
    register(builder, "dump_loot_modifiers", DumpLootModifiers::register);
    register(builder, "harvest_tiers", HarvestTiersCommand::register);
    register(builder, "remove", b -> {
      b = b.requires(Commands.hasPermission(MantleCommand.PERMISSION_GAME_COMMANDS));
      register(b, "recipes", b2 -> RemoveRecipesCommand.register(b2, context));
      RemoveDataCommand.register(b);
    });
    // sources assets is registered as a client command
    register(builder, "sources", b -> {
      register(b, "data", SourcesCommand::register);
    });
    register(builder, "hunger", HungerCommand::register);

    // register final command
    event.getDispatcher().register(builder);
  }

  /* Helpers */

  /**
   * Returns true if the source either does not have reduced debug info or they have the proper level
   * Allows limiting a command that prints debug info to not work in reduced debug info
   * @param source             Command source
   * @param reducedDebugLevel  Level to use when reduced debug info is true
   * @return  True if the command can be run
   */
  public static boolean requiresDebugInfoOrOp(CommandSourceStack source, PermissionCheck reducedDebugLevel) {
    return !source.getLevel().getGameRules().get(GameRules.REDUCED_DEBUG_INFO) || reducedDebugLevel.check(source.permissions());
  }

  /** Error when debug info is reduced and the source lacks the permission */
  private static final SimpleCommandExceptionType REDUCED_DEBUG_INFO = new SimpleCommandExceptionType(Component.translatable("command.mantle.reduced_debug_info"));

  /**
   * Wraps a command so it only runs if debug info is not reduced or the source has the permission. Since 26.4 command
   * requirements can only check permissions (they are sent to clients), so the game rule is checked when the command runs.
   */
  public static Command<CommandSourceStack> debugInfoOrOp(PermissionCheck reducedDebugLevel, Command<CommandSourceStack> command) {
    return context -> {
      if (!requiresDebugInfoOrOp(context.getSource(), reducedDebugLevel)) {
        throw REDUCED_DEBUG_INFO.create();
      }
      return command.run(context);
    };
  }
}
