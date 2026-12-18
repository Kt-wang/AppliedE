/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.item;

import ae2.api.implementations.items.WirelessTerminalDefinition;
import ae2.container.AEBaseContainer;
import ae2.helpers.WirelessTerminalGuiHost;
import ae2.items.tools.powered.WirelessTerminalItem;
import com.kleinblue.appliede.client.GuiTransmutationTerminal;
import com.kleinblue.appliede.container.ContainerTransmutationTerminal;
import com.kleinblue.appliede.me.misc.TransmutationTerminalHost;
import com.kleinblue.appliede.me.misc.WirelessTransmutationTerminalHost;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

/**
 * Wireless terminal that lists ProjectE knowledge and transmutes with the linked network's EMC.
 */
public final class WirelessTransmutationTerminalItem extends WirelessTerminalItem {

    public static final String TERMINAL_ID = "wireless_transmutation_terminal";
    private static final double POWER_CAPACITY = 1_600_000D;

    public WirelessTransmutationTerminalItem() {
        super(POWER_CAPACITY, TERMINAL_ID, WirelessTransmutationTerminalItem::icon,
            WirelessTransmutationTerminalHost::new, WirelessTransmutationTerminalItem::createContainer,
            WirelessTransmutationTerminalItem::createScreen, TERMINAL_ID, 2
        );
    }

    private static ItemStack icon(WirelessTerminalItem item) {
        return new ItemStack(item);
    }

    private static AEBaseContainer createContainer(WirelessTerminalDefinition definition, InventoryPlayer inventory,
        WirelessTerminalGuiHost<?> host
    ) {
        if (host instanceof TransmutationTerminalHost terminalHost) {
            return new ContainerTransmutationTerminal(inventory, terminalHost);
        }

        return null;
    }

    private static Object createScreen(WirelessTerminalDefinition definition, AEBaseContainer container,
        InventoryPlayer inventory
    ) {
        if (container instanceof ContainerTransmutationTerminal terminal) {
            return GuiTransmutationTerminal.wireless(terminal, inventory);
        }

        return null;
    }

}
