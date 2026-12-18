/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.misc;

import ae2.container.ISubGui;
import ae2.core.gui.locator.ItemGuiHostLocator;
import ae2.helpers.WirelessTerminalGuiHost;
import ae2.items.tools.powered.WirelessTerminalItem;
import com.kleinblue.appliede.item.WirelessTransmutationTerminalItem;

import net.minecraft.entity.player.EntityPlayer;

import java.util.function.BiConsumer;

/**
 * Wireless variant of the transmutation terminal. Like the wired part it is a plain ME terminal on the linked grid:
 * the item list comes from the grid storage, so everything stored in the network shows up and EMC arrives through the
 * transmutation interface.
 */
public final class WirelessTransmutationTerminalHost extends WirelessTerminalGuiHost<
        WirelessTransmutationTerminalItem> implements TransmutationTerminalHost {

    private boolean shiftToTransmute;

    public WirelessTransmutationTerminalHost(WirelessTerminalItem stackItem, WirelessTerminalItem terminalItem,
        EntityPlayer player, ItemGuiHostLocator locator, BiConsumer<EntityPlayer, ISubGui> returnToMainContainer
    ) {
        super((WirelessTransmutationTerminalItem) stackItem, (WirelessTransmutationTerminalItem) terminalItem, player,
            locator, returnToMainContainer
        );
    }

    @Override
    public boolean getShiftToTransmute() {
        return shiftToTransmute;
    }

    @Override
    public void setShiftToTransmute(boolean shift) {
        shiftToTransmute = shift;
    }

}
