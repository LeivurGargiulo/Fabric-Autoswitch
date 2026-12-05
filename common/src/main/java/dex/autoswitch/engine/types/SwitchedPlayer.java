package dex.autoswitch.engine.types;

import dex.autoswitch.Constants;
import dex.autoswitch.compat.BackpackToolsCompat;
import dex.autoswitch.config.subentries.FeatureConfig;
import dex.autoswitch.engine.data.SelectionContext;
import dex.autoswitch.engine.data.extensible.PlayerInventory;
import dex.autoswitch.engine.state.SwitchContext;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public record SwitchedPlayer(Player player) implements PlayerInventory<ItemStack> {
    @Override
    public void selectSlot(int slot) {
        if (slot >= hotbarSlotCount()) {
            // Backpack tool slot: swap with the hand (calling again swaps back)
            BackpackToolsCompat.swap(slot - hotbarSlotCount());
            return;
        }
        player.getInventory().setSelectedSlot(slot);
        // Fixes cases of event trigger being run on the integrated server thread
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundSetHeldSlotPacket(slot));
        }
    }

    @Override
    public int currentSelectedSlot() {
        return player.getInventory().getSelectedSlot();
    }

    @Override
    public int slotCount() {
        return hotbarSlotCount() + backpackTools().size();
    }

    @Override
    public int hotbarSlotCount() {
        return Inventory.getSelectionSize();
    }

    /** Backpack tool slots to consider, empty unless enabled and a swap is currently possible. */
    private java.util.List<ItemStack> backpackTools() {
        if (!Constants.CONFIG.featureConfig.backpackTools) return java.util.List.of();
        if (player.isUsingItem() || !BackpackToolsCompat.canSwapInto(player.getMainHandItem())) return java.util.List.of();
        return BackpackToolsCompat.tools(player);
    }

    @Override
    public ItemStack getTool(int slot) {
        if (slot >= hotbarSlotCount()) {
            var tools = backpackTools();
            int i = slot - hotbarSlotCount();
            return i < tools.size() ? tools.get(i) : ItemStack.EMPTY;
        }
        return player.getInventory().getItem(slot);
    }

    @Override
    public boolean canSwitchBack(SwitchContext ctx) {
        var gm = Minecraft.getInstance().gameMode;
        if (gm == null) {
            return false;
        }

        return (!gm.isDestroying() && !player.isUsingItem()) && (!waitForAttackProgress(ctx) || player.getAttackStrengthScale(-20f) == 1.0f) && !player.isSwinging();
    }

    @Override
    public void moveOffhand() {
        var mc = Minecraft.getInstance();
        //noinspection ConstantValue
        if (mc != null) {
            var con = mc.getConnection();
            if (con != null) {
                con.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                        BlockPos.ZERO, Direction.DOWN));
            }
        }
    }

    private boolean waitForAttackProgress(SwitchContext ctx) {
        // If the hand is empty, attack progress does not progress
        if (player.getMainHandItem() == ItemStack.EMPTY) {
            return false;
        }

        for (FeatureConfig.SwitchbackSelector selector : ctx.config().featureConfig.switchbackWaitsForAttackProgress) {
            if (selector.action == ctx.action()) {
                var c = new SelectionContext(ctx.action(), ctx.target(), ctx.attachments());
                var m = selector.target.matches(0, c, ctx.target());
                if (m.matches()) {
                    return true;
                }
            }
        }

        return false;
    }
}
