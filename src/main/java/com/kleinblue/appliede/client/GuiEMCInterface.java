/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import ae2.client.gui.Icon;
import ae2.client.gui.implementations.GuiUpgradeable;
import ae2.client.gui.style.GuiStyleManager;
import ae2.client.gui.widgets.IconButton;
import ae2.container.SlotSemantics;
import ae2.container.slot.AppEngSlot;
import ae2.core.localization.ButtonToolTips;
import com.kleinblue.appliede.container.ContainerEMCInterface;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;

import java.util.List;

/**
 * EMC interface screen driven by AE2's {@code screens/interface.json}: AE2's own background, slot grid and the cog
 * button per config slot that opens the stock amount editor.
 */
public class GuiEMCInterface extends GuiUpgradeable<ContainerEMCInterface> {

    private final ObjectArrayList<SetAmountButton> amountButtons = new ObjectArrayList<>();

    public GuiEMCInterface(ContainerEMCInterface container, InventoryPlayer playerInventory) {
        super(container, playerInventory, GuiStyleManager.loadStyleDoc("/screens/interface.json"));

        var configSlots = container.getSlots(SlotSemantics.CONFIG);

        for (var i = 0; i < configSlots.size(); i++) {
            var slotIndex = i;
            var button = new SetAmountButton(() -> {
                var configSlot = (AppEngSlot) container.getSlots(SlotSemantics.CONFIG).get(slotIndex);
                container.openSetAmountGui(configSlot.getSlotIndex());
            });

            button.setDisableBackground(true);
            button.setMessage(ButtonToolTips.InterfaceSetStockAmount.text());
            widgets.add("amtButton" + (i + 1), button);
            amountButtons.add(button);
        }
    }

    private static void repositionRowPair(List<Slot> slots, int firstRowY, int secondRowY) {
        for (var i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            var row = i / 9;
            var col = i % 9;
            slot.xPos = 8 + col * 18;
            slot.yPos = row == 0 ? firstRowY : secondRowY;
        }
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        repositionInterfaceSlots();

        var configSlots = container.getSlots(SlotSemantics.CONFIG);

        for (var i = 0; i < amountButtons.size(); i++) {
            amountButtons.get(i).setVisibility(!configSlots.get(i).getStack().isEmpty());
        }
    }

    private void repositionInterfaceSlots() {
        repositionRowPair(container.getSlots(SlotSemantics.CONFIG), 53, 113);
        repositionRowPair(container.getSlots(SlotSemantics.STORAGE), 71, 131);
    }

    private static final class SetAmountButton extends IconButton {

        private SetAmountButton(Runnable onPress) {
            super(onPress);
        }

        @Override
        protected Icon getIcon() {
            return this.hovered ? Icon.COG : Icon.COG_DISABLED;
        }

    }

}
