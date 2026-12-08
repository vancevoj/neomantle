package slimeknights.mantle.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** @deprecated simple implementation that is unused */
public class OutSlot extends Slot {

  public OutSlot(Container inventoryIn, int index, int xPosition, int yPosition) {
    // since 26.4 slots belong to a section
    super(inventoryIn, index, xPosition, yPosition, Slot.Section.RESULT);
  }

  @Override
  public boolean mayPlace(ItemStack stack) {
    return false;
  }
}
