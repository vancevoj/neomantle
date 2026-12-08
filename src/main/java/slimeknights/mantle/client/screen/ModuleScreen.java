package slimeknights.mantle.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

// a sub-gui. Mostly the same as a separate ContainerScreen, but doesn't do the calls that affect the game as if this were the only gui
public abstract class ModuleScreen<P extends MultiModuleScreen<?>, C extends AbstractContainerMenu> extends AbstractContainerScreen<C> {

  protected final P parent;

  // left or right of the parent
  protected final boolean right;
  // top or bottom of the parent
  protected final boolean bottom;

  public int yOffset = 0;
  public int xOffset = 0;

  public ModuleScreen(P parent, C container, Inventory playerInventory, Component title, boolean right, boolean bottom) {
    super(container, playerInventory, title);

    this.parent = parent;
    this.right = right;
    this.bottom = bottom;
  }

  public int guiRight() {
    return this.leftPos + this.imageWidth;
  }

  public int guiBottom() {
    return this.topPos + this.imageHeight;
  }

  public Rect2i getArea() {
    return new Rect2i(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
  }

  @Override
  public void init() {
    this.leftPos = (this.width - this.imageWidth) / 2;
    this.topPos = (this.height - this.imageHeight) / 2;
  }

  public void updatePosition(int parentX, int parentY, int parentSizeX, int parentSizeY) {
    if (this.right) {
      this.leftPos = parentX + parentSizeX;
    } else {
      this.leftPos = parentX - this.imageWidth;
    }

    if (this.bottom) {
      this.topPos = parentY + parentSizeY - this.imageHeight;
    } else {
      this.topPos = parentY;
    }

    this.leftPos += this.xOffset;
    this.topPos += this.yOffset;
  }

  public boolean shouldDrawSlot(Slot slot) {
    return true;
  }

  public boolean isMouseInModule(int mouseX, int mouseY) {
    return mouseX >= this.leftPos && mouseX < this.guiRight() && mouseY >= this.topPos && mouseY < this.guiBottom();
  }

  public boolean isMouseOverFullSlot(double mouseX, double mouseY) {
    for (Slot slot : this.menu.slots) {
      // the slot hover check of container screens is gone since 26.4, slots are widgets
      if (slot.isActive() && this.parent.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY) && slot.hasItem()) {
        return true;
      }
    }
    return false;
  }

  /**
   * Draws the background of this module. Called by the parent screen through {@link #handleDrawGuiContainerBackgroundLayer(GuiGraphicsExtractor, float, int, int)}.
   * 26.3: vanilla removed {@code AbstractContainerScreen#renderBg}, so this is now declared by Mantle with the same signature.
   * Modules are never the active screen, so vanilla's {@code extractBackground} is not called for them.
   */
  protected abstract void renderBg(GuiGraphicsExtractor graphics, float partialTicks, int mouseX, int mouseY);

  /**
   * Callback to draw background elements
   */
  public void handleDrawGuiContainerBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks, int mouseX, int mouseY) {
    this.renderBg(graphics, partialTicks, mouseX, mouseY);
  }

  /**
   * Callback to draw foreground elements
   */
  public void handleDrawGuiContainerForegroundLayer(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    this.extractLabels(graphics);
  }

  /**
   * Callback to draw hovering tooltips
   */
  public void handleRenderHoveredTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    this.extractTooltip(graphics, mouseX, mouseY);
  }

  /**
   * Draws the tooltips of this module. Since 26.4 vanilla draws slot tooltips through slot widgets and container screens
   * have no tooltip method anymore, so this is declared by Mantle with the old signature.
   */
  protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {}

  /**
   * Custom mouse click handling.
   *
   * @param mouseButton  Mouse button using the 26.3 numbering ({@link com.mojang.blaze3d.platform.InputConstants#MOUSE_BUTTON_LEFT} is 1, right is 3)
   * @return True to prevent the main container handling the mouseclick
   */
  public boolean handleMouseClicked(double mouseX, double mouseY, int mouseButton) {
    return false;
  }

  /**
   * Custom mouse click handling.
   *
   * @param clickedMouseButton  Mouse button using the 26.3 numbering ({@link com.mojang.blaze3d.platform.InputConstants#MOUSE_BUTTON_LEFT} is 1, right is 3)
   * @param timeSinceLastClick  Horizontal drag distance (the name is historic)
   * @return True to prevent the main container handling the mouseclick
   */
  public boolean handleMouseClickMove(double mouseX, double mouseY, int clickedMouseButton, double timeSinceLastClick) {
    return false;
  }

  /**
   * Called when the mouse is released to handle the end of a click and drag.
   * Called regardless of whether the mouse is in the module. If you need to ensure the mouse is in the module, use {@link #isMouseInModule(int, int)}.
   *
   * @param state  Mouse button using the 26.3 numbering ({@link com.mojang.blaze3d.platform.InputConstants#MOUSE_BUTTON_LEFT} is 1, right is 3)
   * @return True to prevent the main container handling the mouseclick
   */
  public boolean handleMouseReleased(double mouseX, double mouseY, int state) {
    return false;
  }

  /**
   * Custom mouse scrolled handling.
   *
   * @return True to prevent the main container handling the mouseclick
   */
  public boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
    return false;
  }
}
