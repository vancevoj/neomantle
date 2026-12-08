package slimeknights.mantle.command.client;

import java.util.concurrent.CompletableFuture;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.client.book.BookLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Root command for all commands in mantle
 */
public class MantleClientCommand {
  /** Suggestion provider that lists registered book ids */
  public static SuggestionProvider<CommandSourceStack> REGISTERED_BOOKS;
  /** Suggestion provider that lists registered book domains */
  public static SuggestionProvider<CommandSourceStack> REGISTERED_BOOK_DOMAINS;


  /** Registers all Mantle client command related content */
  @SuppressWarnings("deprecation")
  public static void init() {
    // register arguments
    // since 26.4 client command suggestions are custom suggestions too, see clientSuggestions
    REGISTERED_BOOKS = clientSuggestions((context, builder) ->
      SuggestionContext.suggestResource(BookLoader.getAllBooks(), builder));
    REGISTERED_BOOK_DOMAINS = clientSuggestions((context, builder) ->
      SuggestionContext.suggest(BookLoader.getAllBooks().stream().map(Identifier::getNamespace).distinct(), builder));

    // source command suggestions
    // atlases are owned by the atlas manager since 1.21.9, keyed by the ID of their definition in the atlases folder
    ClientSourcesCommand.registerMinecraft("atlases", (context, builder) -> {
      List<Identifier> atlases = new ArrayList<>();
      Minecraft.getInstance().getAtlasManager().forEach((id, atlas) -> atlases.add(id));
      return SuggestionContext.suggestResource(atlases, builder);
    });
    ClientSourcesCommand.registerMinecraft("blockstates", (context, builder)
      -> SuggestionContext.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder));
    ClientSourcesCommand.register("item_models", "models/item", ".json", (context, builder)
      -> SuggestionContext.suggestResource(BuiltInRegistries.ITEM.keySet(), builder));
    // client item definitions, used to select the model for an item since 1.21.4
    ClientSourcesCommand.registerMinecraft("items", (context, builder)
      -> SuggestionContext.suggestResource(BuiltInRegistries.ITEM.keySet(), builder));

    // add command listener
    NeoForge.EVENT_BUS.addListener(MantleClientCommand::registerCommand);
  }

  /**
   * Creates suggestions for a client command, computed on the client. Since 26.4 every suggestion in a command tree must be
   * a custom suggestion. NeoForge sends "ask server" suggestions of client commands to the client command dispatcher, so a
   * server only suggestion that does not need the server runs locally.
   * @param provider  Suggestion provider, given the client command source
   * @return  Suggestion provider for the command tree
   */
  @SuppressWarnings("unchecked")
  public static SuggestionProvider<CommandSourceStack> clientSuggestions(SuggestionProvider<CommandSourceStack> provider) {
    ServerOnlyCustomSuggestion suggestion = new ServerOnlyCustomSuggestion() {
      @Override
      public CompletableFuture<Suggestions> generate(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) throws CommandSyntaxException {
        return provider.getSuggestions((CommandContext<CommandSourceStack>) (CommandContext<?>) context, builder);
      }

      @Override
      public CompletableFuture<Suggestions> generate(MinecraftServer server, CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) throws CommandSyntaxException {
        return generate(context, builder);
      }
    };
    return suggestion.toBrigadier();
  }

  /** Registers a sub command for the root Mantle client command */
  private static void register(LiteralArgumentBuilder<CommandSourceStack> root, String name, Consumer<LiteralArgumentBuilder<CommandSourceStack>> consumer) {
    LiteralArgumentBuilder<CommandSourceStack> subCommand = Commands.literal(name);
    consumer.accept(subCommand);
    root.then(subCommand);
  }

  /** Event listener to register the Mantle client command */
  private static void registerCommand(RegisterClientCommandsEvent event) {
    LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("mantle");

    // sub commands
    register(builder, "book", BookCommand::register);
    register(builder, "clear_book_cache", ClearBookCacheCommand::register);
    // sources assets is registered as a client command
    register(builder, "sources", b -> {
      register(b, "assets", ClientSourcesCommand::register);
    });

    // register final command
    event.getDispatcher().register(builder);
  }
}
