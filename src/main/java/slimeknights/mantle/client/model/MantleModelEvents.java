package slimeknights.mantle.client.model;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.item.ItemModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.client.resources.VanillaClientListeners;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.client.model.connected.ConnectedBlockStateModel;
import slimeknights.mantle.client.model.connected.ConnectedModel;
import slimeknights.mantle.client.model.util.ColoredBlockModel;
import slimeknights.mantle.client.model.util.MantleItemLayerModel;
import slimeknights.mantle.client.model.util.ModelHelper;

/** Registers all model loaders, block state model types, item model types and model related reload listeners */
public final class MantleModelEvents {
  private static final DeferredRegister<UnbakedModelLoader<?>> MODEL_LOADERS = DeferredRegister.create(NeoForgeClientRegistries.UNBAKED_MODEL_LOADER, Mantle.modId);
  private static final DeferredRegister<MapCodec<? extends CustomUnbakedBlockStateModel>> BLOCK_STATE_MODELS = DeferredRegister.create(NeoForgeClientRegistries.BLOCK_STATE_MODEL_TYPE, Mantle.modId);
  private static final DeferredRegister<MapCodec<? extends ItemModel.Unbaked>> ITEM_MODELS = DeferredRegister.create(ClientRegistries.ITEM_MODEL_TYPE, Mantle.modId);

  private MantleModelEvents() {}

  /**
   * Registers all model event listeners
   * @param modBus  Mantle mod event bus
   */
  public static void init(IEventBus modBus) {
    // since 26.4 model loaders, block state model types and item model types are client registries
    MODEL_LOADERS.register(modBus);
    BLOCK_STATE_MODELS.register(modBus);
    ITEM_MODELS.register(modBus);
    modBus.addListener(MantleModelEvents::registerReloadListeners);

    // standard models - useful in resource packs for any model
    MODEL_LOADERS.register("connected", () -> ConnectedModel.LOADER);
    MODEL_LOADERS.register("item_layer", () -> MantleItemLayerModel.LOADER);
    MODEL_LOADERS.register("colored_block", () -> ColoredBlockModel.LOADER);
    MODEL_LOADERS.register("fallback", () -> FallbackModelLoader.INSTANCE);
    // NBT dynamic models - require specific data defined in the block/item to use
    MODEL_LOADERS.register("nbt_key", () -> NBTKeyModel.LOADER);
    MODEL_LOADERS.register("retextured", () -> RetexturedModel.LOADER);

    // dynamic block state model types, used in blockstate JSON with "type"
    BLOCK_STATE_MODELS.register(ConnectedBlockStateModel.ID.getPath(), () -> ConnectedBlockStateModel.Unbaked.CODEC);
    BLOCK_STATE_MODELS.register(RetexturedBlockStateModel.ID.getPath(), () -> RetexturedBlockStateModel.Unbaked.CODEC);

    // dynamic item model types, used in client item JSON with "type"
    ITEM_MODELS.register(RetexturedItemModel.ID.getPath(), () -> RetexturedItemModel.Unbaked.MAP_CODEC);
    ITEM_MODELS.register(NBTKeyItemModel.ID.getPath(), () -> NBTKeyItemModel.Unbaked.MAP_CODEC);
  }

  /** Registers reload listeners clearing model caches */
  private static void registerReloadListeners(AddClientReloadListenersEvent event) {
    event.addListener(Mantle.getResource("model_helper"), ModelHelper.LISTENER);
    event.addListener(Mantle.getResource("texture_colors"), TextureColorHelper.RELOAD_LISTENER);
    event.addListener(Mantle.getResource("texture_maps"), TextureMapManager.INSTANCE);
    // caches hold onto block models and sprites, so clear them after models reload
    event.addDependency(VanillaClientListeners.MODELS, Mantle.getResource("model_helper"));
    event.addDependency(VanillaClientListeners.MODELS, Mantle.getResource("texture_colors"));
    event.addDependency(VanillaClientListeners.MODELS, Mantle.getResource("texture_maps"));
  }
}
