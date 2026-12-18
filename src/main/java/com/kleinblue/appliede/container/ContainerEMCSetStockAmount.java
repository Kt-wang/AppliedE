/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.container;

import ae2.api.stacks.AEKey;
import ae2.api.stacks.GenericStack;
import ae2.container.AEBaseContainer;
import ae2.container.SlotSemantics;
import ae2.container.guisync.GuiSync;
import ae2.container.slot.InaccessibleSlot;
import ae2.util.inv.AppEngInternalInventory;
import com.google.common.primitives.Ints;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogicHost;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Quantity editor for a single interface config slot. Mirrors AE2's own {@code ContainerSetStockAmount}, but writes into
 * the EMC interface's config instead of an {@code InterfaceLogic}.
 */
public class ContainerEMCSetStockAmount extends AEBaseContainer {

    public static final String ACTION_SET_STOCK_AMOUNT = "setStockAmount";

    private static final Map<UUID, PendingStockAmount> PENDING = new HashMap<>();

    private final Slot stockedItem;
    private final EMCInterfaceLogicHost host;

    private AEKey whatToStock;

    @GuiSync(1) private int initialAmount = -1;

    @GuiSync(2) private int maxAmount = -1;

    @GuiSync(3) private int slot = -1;

    public ContainerEMCSetStockAmount(InventoryPlayer ip, EMCInterfaceLogicHost host) {
        super(ip, host instanceof net.minecraft.tileentity.TileEntity ? host : null);
        registerClientAction(ACTION_SET_STOCK_AMOUNT, Integer.class, this::confirm);
        this.host = host;
        this.stockedItem = new InaccessibleSlot(new AppEngInternalInventory(1), 0);
        addSlotToContainer(this.stockedItem, SlotSemantics.MACHINE_OUTPUT);
    }

    public static void open(EntityPlayerMP player, EMCInterfaceLogicHost host, int slot, AEKey what, int initialAmount
    ) {
        var tile = host.getHostTile();

        if (tile == null || tile.getWorld() == null) {
            return;
        }

        PENDING.put(player.getUniqueID(), new PendingStockAmount(slot, what, initialAmount));
        player.openGui(AppliedE.INSTANCE, AppliedE.GUI_EMC_SET_STOCK, tile.getWorld(), tile.getPos().getX(),
            tile.getPos().getY(), tile.getPos().getZ()
        );
    }

    /**
     * Consumes the parameters stashed by {@link #open} once the server side container exists.
     */
    public void applyPending(EntityPlayerMP player) {
        var pending = PENDING.remove(player.getUniqueID());

        if (pending != null) {
            setWhatToStock(pending.slot(), pending.what(), pending.initialAmount());
            // The screen has already been built from the field defaults; push the real values right away.
            broadcastChanges();
        }
    }

    private void setWhatToStock(int newSlot, AEKey what, int amount) {
        this.slot = newSlot;
        this.whatToStock = Objects.requireNonNull(what, "whatToStock");
        this.initialAmount = amount;
        this.maxAmount = Math.max(1, Ints.saturatedCast(getConfig().getMaxAmount(what)));
        this.stockedItem.putStack(what.wrapForDisplayOrFilter());
    }

    private ae2.util.ConfigInventory getConfig() {
        return host.getInterfaceLogic().getConfig();
    }

    public int getMaxAmount() {
        return maxAmount;
    }

    public int getInitialAmount() {
        return initialAmount;
    }

    public AEKey getWhatToStock() {
        var stack = GenericStack.fromItemStack(stockedItem.getStack());
        return stack != null ? stack.what() : null;
    }

    public void confirm(int amount) {
        if (isClientSide()) {
            sendClientAction(ACTION_SET_STOCK_AMOUNT, amount);
            return;
        }

        var config = getConfig();

        if (slot < 0 || slot >= config.size() || !Objects.equals(config.getKey(slot), whatToStock)) {
            getPlayer().closeScreen();
            return;
        }

        var clamped = (int) Math.min(amount, config.getMaxAmount(whatToStock));
        config.setStack(slot, clamped <= 0 ? null : new GenericStack(whatToStock, clamped));
        getPlayer().closeScreen();
    }

    private record PendingStockAmount(int slot, AEKey what, int initialAmount) { }

}
