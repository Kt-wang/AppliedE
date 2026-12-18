/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import ae2.client.gui.AEBaseGui;
import ae2.client.gui.NumberEntryType;
import ae2.client.gui.style.GuiStyle;
import ae2.client.gui.widgets.NumberEntryWidget;
import com.kleinblue.appliede.container.ContainerEMCSetStockAmount;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Stock amount editor, laid out by AE2's own {@code screens/set_stock_amount.json} (craft amount background).
 */
public class GuiEMCSetStockAmount extends AEBaseGui<ContainerEMCSetStockAmount> {

    private final NumberEntryWidget amount;

    private boolean initialized;

    public GuiEMCSetStockAmount(ContainerEMCSetStockAmount container, InventoryPlayer playerInventory, GuiStyle style) {
        super(container, playerInventory, style);

        widgets.addButton("save", new TextComponentTranslation("gui.ae2.Set"), this::confirm);

        this.amount = widgets.addNumberEntryWidget("amountToStock", NumberEntryType.UNITLESS);
        this.amount.setTextFieldStyle(style.getWidget("amountToStockInput"));
        this.amount.setPreviewFieldStyle(style.getWidget("amountToStockPreview"));
        this.amount.setLongValue(1);
        this.amount.setMinValue(0);
        this.amount.setOnConfirm(this::confirm);
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();

        var maxAmount = container.getMaxAmount();

        if (maxAmount > 0) {
            // The synced maximum arrives one tick after the screen is built; never leave the entry rejecting everything.
            amount.setMaxValue(maxAmount);
        }

        if (!initialized) {
            var whatToStock = container.getWhatToStock();

            if (whatToStock != null) {
                amount.setType(NumberEntryType.of(whatToStock));
                amount.setLongValue(container.getInitialAmount());
                initialized = true;
            }
        }
    }

    private void confirm() {
        amount.getIntValue().ifPresent(container::confirm);
    }

}
