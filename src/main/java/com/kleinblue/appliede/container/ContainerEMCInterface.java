/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.container;

import ae2.container.SlotSemantics;
import ae2.container.implementations.UpgradeableContainer;
import ae2.container.slot.AppEngSlot;
import ae2.container.slot.FakeSlot;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogicHost;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;

/**
 * Interface container based on AE2's own {@code ContainerInterface}: 18 config slots above 18 storage slots, an upgrade
 * slot and the per-slot stock amount editor.
 */
public class ContainerEMCInterface extends UpgradeableContainer<EMCInterfaceLogicHost> {

    public static final String ACTION_OPEN_SET_AMOUNT = "openSetAmount";

    public ContainerEMCInterface(InventoryPlayer ip, EMCInterfaceLogicHost host) {
        super(ip, host);
        registerClientAction(ACTION_OPEN_SET_AMOUNT, Integer.class, this::openSetAmountGui);
    }

    @Override
    protected void setupInventorySlots() {
        var logic = getHost().getInterfaceLogic();
        var config = logic.getConfig().createGuiWrapper();

        for (var i = 0; i < logic.getConfig().size(); i++) {
            addSlotToContainer(new FakeSlot(config, i, 0, 0), SlotSemantics.CONFIG);
        }

        var storage = logic.getStorage().createGuiWrapper();

        for (var i = 0; i < logic.getStorage().size(); i++) {
            addSlotToContainer(new AppEngSlot(storage, i, 0, 0), SlotSemantics.STORAGE);
        }
    }

    @Override
    protected int getPlayerInventoryTop() {
        return 169;
    }

    public void openSetAmountGui(int configSlot) {
        if (isClientSide()) {
            sendClientAction(ACTION_OPEN_SET_AMOUNT, configSlot);
            return;
        }

        var config = getHost().getInterfaceLogic().getConfig();

        if (configSlot < 0 || configSlot >= config.size()) {
            return;
        }

        var stack = config.getStack(configSlot);

        if (stack != null) {
            ContainerEMCSetStockAmount.open((EntityPlayerMP) getPlayer(), getHost(), configSlot, stack.what(),
                (int) stack.amount()
            );
        }
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);

        if (!player.world.isRemote) {
            getHost().getInterfaceLogic().notifyNeighbours();
        }
    }

}
