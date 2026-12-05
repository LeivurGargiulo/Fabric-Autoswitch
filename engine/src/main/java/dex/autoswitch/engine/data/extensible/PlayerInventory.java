package dex.autoswitch.engine.data.extensible;

import dex.autoswitch.engine.state.SwitchContext;

public interface PlayerInventory<ITEM> {
    void selectSlot(int slot);

    int currentSelectedSlot();

    /**
     * @return the maximum number of slots to search
     */
    int slotCount();

    ITEM getTool(int slot);

    /**
     * Slots {@code >= hotbarSlotCount()} (up to {@link #slotCount()}) are "virtual" slots, such as a backpack's
     * tool slots. Selecting one swaps its tool into the hand instead of changing the selected hotbar slot, and
     * selecting the same virtual slot again swaps back. Virtual slots are never used as a fallback.
     *
     * @return the number of real, directly selectable hotbar slots
     */
    default int hotbarSlotCount() {
        return slotCount();
    }

    boolean canSwitchBack(SwitchContext ctx);

    void moveOffhand();
}
