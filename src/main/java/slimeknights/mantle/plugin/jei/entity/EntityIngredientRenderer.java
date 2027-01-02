package slimeknights.mantle.plugin.jei.entity;

import lombok.RequiredArgsConstructor;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.joml.Vector2f;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.recipe.ingredient.EntityIngredient;
import slimeknights.mantle.recipe.ingredient.EntityIngredient.EntityInput;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renderer for entity type ingredients
 */
@RequiredArgsConstructor
public class EntityIngredientRenderer implements IIngredientRenderer<EntityIngredient.EntityInput> {
  private static final Identifier MISSING = Mantle.getResource("textures/item/missingno.png");
  /** Entity types that will not render, as they either errored or are the wrong type */
  private static final Set<EntityType<?>> IGNORED_ENTITIES = new HashSet<>();

  /** Square size of the renderer in pixels */
  private final int size;

  /** Cache of entities for each entity type */
  private final Map<EntityType<?>,Entity> ENTITY_MAP = new HashMap<>();

  @Override
  public int getWidth() {
    return size;
  }

  @Override
  public int getHeight() {
    return size;
  }

  @Override
  public void render(GuiGraphicsExtractor graphics, @Nullable EntityIngredient.EntityInput input) {
    if (input != null) {
      Level world = Minecraft.getInstance().level;
      EntityType<?> type = input.type();
      if (world != null && !IGNORED_ENTITIES.contains(type)) {
        Entity entity;
        // players cannot be created using the type, but we can use the client player
        // side effect is it renders armor/items
        if (type == EntityTypes.PLAYER) {
          entity = Minecraft.getInstance().player;
        } else {
          // entity is created with the client world, but the entity map is thrown away when JEI restarts so they should be okay I think
          entity = ENTITY_MAP.computeIfAbsent(type, t -> {
            Entity created = t.create(world, EntitySpawnReason.LOAD);
            if (created != null) {
              // never added to a level so it has no ID, and reading an unassigned ID throws (living renderers read it); same ID vanilla gives spawner display entities
              created.setId(-1);
            }
            return created;
          });
        }
        // only can draw living entities, plus non-living ones don't get recipes anyways
        if (entity instanceof LivingEntity livingEntity) {
          // catch exceptions drawing the entity to be safe, any caught exceptions blacklist the entity
          try {
            // entity rendering ignores the pose, so transform our box into absolute screen coordinates first
            // JEI translates the pose to the slot position, and may scale it for bookmarks
            Vector2f min = graphics.pose().transformPosition(0, 0, new Vector2f());
            Vector2f max = graphics.pose().transformPosition(size, size, new Vector2f());
            int x0 = Math.round(min.x);
            int y0 = Math.round(min.y);
            int x1 = Math.round(max.x);
            int y1 = Math.round(max.y);
            float poseScale = (max.x - min.x) / size;

            // scale down large mobs, but don't scale up small ones
            float scale = size / 2f;
            float height = entity.getBbHeight();
            float width = entity.getBbWidth();
            if (height > 2 || width > 2) {
              scale = size / Math.max(height, width);
            }
            // the entity anchors at the bottom center of the box. mouseX/mouseY at the bottom center give a forward-facing entity
            EntityPortraitWidget.renderEntityInInventoryFollowsAngle(graphics, x0, y0, x1, y1, Math.max(1, (int)(scale * poseScale)), 0.0F, 0.0F, 0.0F, portraitState(livingEntity));
            return;
          } catch (Exception e) {
            Mantle.logger.error("Error drawing entity " + BuiltInRegistries.ENTITY_TYPE.getKey(type), e);
            IGNORED_ENTITIES.add(type);
            ENTITY_MAP.remove(type);
          }
        } else {
          // not living, so might as well skip next time
          IGNORED_ENTITIES.add(type);
          ENTITY_MAP.remove(type);
        }
      }

      // fallback, draw a pink and black "spawn egg"
      int offset = (size - 16) / 2;
      graphics.blit(GuiPipeline.TEXTURED, MISSING, offset, offset, 0, 0, 16, 16, 16, 16);
    }
  }

  @Override
  public List<Component> getTooltip(EntityIngredient.EntityInput ingredient, TooltipContext context, @Nullable Player player, TooltipFlag flag) {
    EntityType<?> type = ingredient.type();
    List<Component> tooltip = new ArrayList<>();
    tooltip.add(type.getDescription());
    if (flag.isAdvanced()) {
      tooltip.add(Component.literal(Loadables.ENTITY_TYPE.getString(type)).withStyle(ChatFormatting.DARK_GRAY));
    }
    return tooltip;
  }

  @Override
  public void getTooltip(ITooltipBuilder tooltip, EntityInput ingredient, TooltipContext context, @Nullable Player player, TooltipFlag flag) {
    EntityType<?> type = ingredient.type();
    tooltip.add(type.getDescription());
    if (flag.isAdvanced()) {
      tooltip.add(Component.literal(Loadables.ENTITY_TYPE.getString(type)).withStyle(ChatFormatting.DARK_GRAY));
    }
  }

  /** Creates the render state for an entity portrait, same as the private vanilla helper in {@link EntityPortraitWidget} */
  private static EntityRenderState portraitState(Entity entity) {
    EntityRenderer<? super Entity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
    EntityRenderState state = renderer.createRenderState(entity, 1.0F);
    state.shadowPieces.clear();
    state.outlineColor = 0;
    if (state instanceof LivingEntityRenderState living) {
      living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
      living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
      living.eyeHeight = living.eyeHeight / living.scale;
      living.scale = 1.0F;
    }
    return state;
  }
}
