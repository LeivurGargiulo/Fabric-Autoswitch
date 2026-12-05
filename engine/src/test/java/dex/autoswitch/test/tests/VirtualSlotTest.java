package dex.autoswitch.test.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import dex.autoswitch.config.AutoSwitchConfig;
import dex.autoswitch.engine.Action;
import dex.autoswitch.engine.SelectionEngine;
import dex.autoswitch.engine.data.extensible.PlayerInventory;
import dex.autoswitch.engine.events.Scheduler;
import dex.autoswitch.engine.state.SwitchContext;
import dex.autoswitch.engine.state.SwitchState;
import dex.autoswitch.harness.DummyTypes;
import dex.autoswitch.harness.DummyTypes.DummyTool;
import dex.autoswitch.test.util.AbstractSelectionTest;
import dex.autoswitch.harness.DummyInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Virtual slots (e.g. backpack tool slots) sit after the hotbar. Selecting one swaps it with the hand.
 */
public class VirtualSlotTest extends AbstractSelectionTest {
    private final AutoSwitchConfig config = loadConfig("emptySelector");

    /** 3 hotbar slots + virtual slots; selecting a virtual slot swaps it with the selected hotbar slot. */
    static class BackpackInventory implements PlayerInventory<DummyTool> {
        final List<DummyTool> items = new ArrayList<>();
        final int hotbar;
        int selected;

        BackpackInventory(int hotbar, String... ids) {
            this.hotbar = hotbar;
            for (String id : ids) items.add(DummyTypes.createTool(id));
        }

        @Override public void selectSlot(int slot) {
            if (slot >= hotbar) {
                var t = items.get(selected);
                items.set(selected, items.get(slot));
                items.set(slot, t);
            } else {
                selected = slot;
            }
        }
        @Override public int currentSelectedSlot() { return selected; }
        @Override public int slotCount() { return items.size(); }
        @Override public int hotbarSlotCount() { return hotbar; }
        @Override public DummyTool getTool(int slot) { return items.get(slot); }
        @Override public boolean canSwitchBack(SwitchContext ctx) { return true; }
        @Override public void moveOffhand() {}
    }

    @Override public DummyInventory createInventory() { return new DummyInventory("air"); }
    @Override public SelectionEngine getEngine() { return config.getEngine(); }

    private SwitchContext ctx(BackpackInventory inv, SwitchState state, DummyTypes.DummyTarget target) {
        return new SwitchContext(inv, config, Action.ATTACK, target, state, new Scheduler());
    }

    private final DummyTypes.DummyTarget blackStone = DummyTypes.createTarget("black_stone", DummyTypes.Type.BLOCK);

    private BackpackInventory inv;
    private SwitchState state;

    @BeforeEach
    void setupInv() {
        inv = new BackpackInventory(3, "air", "ax", "shovel", "pickaxe"); // pickaxe only in the backpack
        state = new SwitchState();
    }

    @Test
    void picksBackpackToolAndSwapsBack() {
        var c = ctx(inv, state, blackStone);
        assertTrue(c.findSlot().orElseThrow());
        assertEquals("pickaxe", inv.getTool(inv.currentSelectedSlot()).id());
        assertEquals(3, state.backpackSlot());

        assertTrue(c.swapBack());
        assertEquals("air", inv.getTool(inv.currentSelectedSlot()).id());
        assertEquals("pickaxe", inv.getTool(3).id());
        assertEquals(-1, state.backpackSlot());
        assertFalse(c.swapBack());
    }

    @Test
    void alreadyHoldingBackpackToolDoesNothing() {
        var c = ctx(inv, state, blackStone);
        c.findSlot();
        assertFalse(c.findSlot().orElseThrow());
        assertEquals("pickaxe", inv.getTool(inv.currentSelectedSlot()).id());
    }

    @Test
    void hotbarWinsTies() {
        inv = new BackpackInventory(3, "air", "pickaxe", "shovel", "pickaxe");
        var c = ctx(inv, state, blackStone);
        c.findSlot();
        assertEquals(1, inv.currentSelectedSlot());
        assertEquals(-1, state.backpackSlot());
    }

    @Test
    void movingToHotbarSlotRestoresPendingSwapFirst() {
        var c = ctx(inv, state, blackStone);
        c.findSlot();
        assertTrue(c.switchSlot(1));
        assertEquals("ax", inv.getTool(inv.currentSelectedSlot()).id());
        assertEquals("pickaxe", inv.getTool(3).id());
        assertEquals(-1, state.backpackSlot());
    }

    @Test
    void fallbackNeverUsesBackpack() {
        var stone = DummyTypes.createTarget("stone", DummyTypes.Type.BLOCK);
        inv = new BackpackInventory(3, "air", "ax", "shovel", "shears");
        var slot = engine.findSlot(inv, Action.ATTACK, stone);
        assertTrue(slot.isEmpty() || slot.getAsInt() < 3);
    }
}
