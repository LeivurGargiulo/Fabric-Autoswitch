package dex.autoswitch.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import dex.autoswitch.Constants;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Traveler's Backpack tool slot support, by reflection (no compile dependency). Reads the worn backpack's tool slots
 * and swaps one into the main hand through the mod's own "swap tool" packet. If anything about the mod's classes is
 * not as expected the compat disables itself instead of guessing.
 */
public final class BackpackToolsCompat {
    private static final String ATTACHMENTS = "com.tiviacz.travelersbackpack.attachment.AttachmentUtils";
    private static final String WRAPPER = "com.tiviacz.travelersbackpack.inventory.BackpackWrapper";
    private static final String TOOL_SLOT = "com.tiviacz.travelersbackpack.inventory.menu.slot.ToolSlotItemHandler";
    private static final String PACKET = "com.tiviacz.travelersbackpack.network.ServerboundActionTagPacket";
    private static final int SWAP_TOOL = 6;

    private static boolean failed;
    private static Method isWearing, getWrapper, getTools, isValid, send, getSlots, getStack;
    private static Supplier<?> toolsOnly;
    private static boolean initialised;

    // The wrapper lookup is not free; the engine asks for every slot, so keep one snapshot per tick.
    private static Player cachedPlayer;
    private static int cachedTick = -1;
    private static List<ItemStack> cachedTools = List.of();

    private BackpackToolsCompat() {}

    private static boolean ready() {
        if (failed) return false;
        if (initialised) return true;
        try {
            Class<?> att = Class.forName(ATTACHMENTS);
            isWearing = att.getMethod("isWearingBackpack", Player.class);
            getWrapper = att.getMethod("getBackpackWrapper", Player.class, int[].class);
            toolsOnly = (Supplier<?>) att.getField("TOOLS_ONLY").get(null);
            getTools = Class.forName(WRAPPER).getMethod("getTools");
            Class<?> handler = getTools.getReturnType();
            getSlots = handler.getMethod("getSlots");
            getStack = handler.getMethod("getStackInSlot", int.class);
            isValid = Class.forName(TOOL_SLOT).getMethod("isValid", ItemStack.class);
            send = Class.forName(PACKET).getMethod("create", int.class, Object[].class);
            initialised = true;
            return true;
        } catch (ClassNotFoundException e) {
            failed = true; // mod not installed
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            Constants.LOG.warn("Traveler's Backpack changed internally; backpack tool switching is disabled", e);
            return false;
        }
    }

    /** The worn backpack's tool slots, empty if none, disabled, or unreadable. Index is the backpack's own slot. */
    public static List<ItemStack> tools(Player player) {
        if (!ready()) return List.of();
        if (player == cachedPlayer && player.tickCount == cachedTick) return cachedTools;
        List<ItemStack> out = List.of();
        try {
            if ((Boolean) isWearing.invoke(null, player)) {
                Object wrapper = getWrapper.invoke(null, player, toolsOnly.get());
                if (wrapper != null) {
                    Object handler = getTools.invoke(wrapper);
                    int n = (Integer) getSlots.invoke(handler);
                    out = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) out.add((ItemStack) getStack.invoke(handler, i));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
        cachedPlayer = player;
        cachedTick = player.tickCount;
        cachedTools = out;
        return out;
    }

    /** Whether the held stack may go into a tool slot (it is swapped out of the hand into the slot). */
    public static boolean canSwapInto(ItemStack held) {
        if (held.isEmpty()) return true;
        if (!ready()) return false;
        try {
            return (Boolean) isValid.invoke(null, held);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
            return false;
        }
    }

    /** Swaps the given backpack tool slot with the main hand. Calling it again with the same slot swaps back. */
    public static void swap(int toolSlot) {
        if (!ready()) return;
        try {
            send.invoke(null, SWAP_TOOL, new Object[]{toolSlot, 0});
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
    }

    private static void disable(Throwable e) {
        failed = true;
        Constants.LOG.warn("Traveler's Backpack tool switching failed and is disabled", e);
    }
}
