package slimeknights.mantle.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** @deprecated not difficult to implement, and most implementations will want {@link SmartItemHandlerSlot} */
@Deprecated(forRemoval = true)
public class RestrictedItemSlot extends Slot {

  private final Item allowedItem;

  public RestrictedItemSlot(Item item, Container inventoryIn, int index, int xPosition, int yPosition, Slot.Section section) {
    super(inventoryIn, index, xPosition, yPosition, section);
    this.allowedItem = item;
  }

  /** Creates a container slot, since 26.4 slots belong to a section */
  public RestrictedItemSlot(Item item, Container inventoryIn, int index, int xPosition, int yPosition) {
    this(item, inventoryIn, index, xPosition, yPosition, Slot.Section.CONTAINER);
  }

  @Override
  public boolean mayPlace(ItemStack stack) {
    return !stack.isEmpty() && stack.getItem() == this.allowedItem;
  }
}
