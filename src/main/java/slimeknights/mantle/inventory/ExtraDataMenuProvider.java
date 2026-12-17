package slimeknights.mantle.inventory;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

import javax.annotation.Nullable;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * Menu provider that sends extra data to the client menu factory after the data of the wrapped provider.
 * NeoForge 26.4.0.34 removed {@code Player#openMenu(MenuProvider, BlockPos)} and {@code Player#openMenu(MenuProvider, Consumer)},
 * extra data now only comes from {@link MenuProvider#writeClientSideData(ServerPlayer, AbstractContainerMenu, RegistryFriendlyByteBuf)}.
 * The static methods here open menus the same way the removed methods did.
 */
public record ExtraDataMenuProvider(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData) implements MenuProvider {
  /**
   * Opens a menu, sending the position to the client menu factory. Replaces the removed {@code Player#openMenu(MenuProvider, BlockPos)}.
   * @param player    Player opening the menu, does nothing unless it is a server player
   * @param provider  Menu provider
   * @param pos       Position to write after the provider data, read with {@link RegistryFriendlyByteBuf#readBlockPos()}
   * @return Container ID of the opened menu, or empty if it did not open
   */
  public static OptionalInt openMenu(Player player, @Nullable MenuProvider provider, BlockPos pos) {
    return openMenu(player, provider, buffer -> buffer.writeBlockPos(pos));
  }

  /**
   * Opens a menu, sending extra data to the client menu factory. Replaces the removed {@code Player#openMenu(MenuProvider, Consumer)}.
   * @param player     Player opening the menu, does nothing unless it is a server player
   * @param provider   Menu provider
   * @param extraData  Writes data after the provider data, null for none
   * @return Container ID of the opened menu, or empty if it did not open
   */
  public static OptionalInt openMenu(Player player, @Nullable MenuProvider provider, @Nullable Consumer<RegistryFriendlyByteBuf> extraData) {
    if (provider == null) {
      return OptionalInt.empty();
    }
    return player.openMenu(extraData == null ? provider : new ExtraDataMenuProvider(provider, extraData));
  }

  @Override
  public Component getDisplayName() {
    return provider.getDisplayName();
  }

  @Nullable
  @Override
  public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
    return provider.createMenu(containerId, inventory, player);
  }

  @Override
  public boolean shouldTriggerClientSideContainerClosingOnOpen() {
    return provider.shouldTriggerClientSideContainerClosingOnOpen();
  }

  @Override
  public void writeClientSideData(ServerPlayer player, AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
    provider.writeClientSideData(player, menu, buffer);
    extraData.accept(buffer);
  }
}
