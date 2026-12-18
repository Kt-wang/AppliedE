/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.integration.jei;

import com.kleinblue.appliede.AppliedE;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeWrapper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

/**
 * One "EMC -> item" row of the transmutation catalogue: the EMC price on the left, the transmutable stack on the right.
 */
public final class TransmutationRecipeWrapper implements IRecipeWrapper {

    private static final String EMC_KEY = "jei.appliede.transmutation.emc";
    private static final int TEXT_X = 33;
    private static final int TEXT_Y = 37;
    private static final int TEXT_COLOR = 0x404040;

    private final ItemStack output;
    private final long emc;

    public TransmutationRecipeWrapper(ItemStack output, long emc) {
        this.output = output;
        this.emc = emc;
    }

    public ItemStack getOutput() {
        return output;
    }

    public long getEmc() {
        return emc;
    }

    @Override
    public void getIngredients(IIngredients ingredients) {
        ingredients.setInput(VanillaTypes.ITEM, new ItemStack(AppliedE.dummyEmcItem));
        ingredients.setOutput(VanillaTypes.ITEM, output);
    }

    @Override
    public void drawInfo(Minecraft minecraft, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        var text = I18n.format(EMC_KEY, String.format("%,d", emc));
        minecraft.fontRenderer.drawString(text, TEXT_X, TEXT_Y, TEXT_COLOR);
    }

}
