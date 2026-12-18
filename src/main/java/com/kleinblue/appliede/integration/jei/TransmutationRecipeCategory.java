/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.integration.jei;

import com.kleinblue.appliede.AppliedE;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.recipe.IRecipeCategory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/**
 * Catalogue page of the EMC transmutation: every stack ProjectE assigns a value to, with its price.
 * <p>
 * Background comes from AE2's own {@code guis/background.png} and the slot/arrow sprites from {@code guis/jei.png},
 * so no new texture has to be drawn.
 */
public final class TransmutationRecipeCategory implements IRecipeCategory<TransmutationRecipeWrapper> {

    public static final String UID = AppliedE.MOD_ID + ".transmutation";

    private static final int WIDTH = 130;
    private static final int HEIGHT = 50;
    private static final int SLOT_SIZE = 18;

    private final IDrawable background;
    private final IDrawable slot;
    private final IDrawable arrow;

    public TransmutationRecipeCategory(IGuiHelper guiHelper) {
        var backgroundTexture = new ResourceLocation("ae2", "textures/guis/background.png");
        var spriteSheet = new ResourceLocation("ae2", "textures/guis/jei.png");

        this.background = guiHelper.createDrawable(backgroundTexture, 0, 0, WIDTH, HEIGHT);
        this.slot = guiHelper.createDrawable(spriteSheet, 0, 34, SLOT_SIZE, SLOT_SIZE);
        this.arrow = guiHelper.createDrawable(spriteSheet, 0, 0, 24, 17);
    }

    @Override
    public String getUid() {
        return UID;
    }

    @Override
    public String getTitle() {
        return I18n.format("jei.appliede.transmutation");
    }

    @Override
    public String getModName() {
        return AppliedE.MOD_NAME;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public void drawExtras(Minecraft minecraft) {
        arrow.draw(minecraft, 52, 17);
    }

    @Override
    public void setRecipe(IRecipeLayout recipeLayout, TransmutationRecipeWrapper wrapper, IIngredients ingredients) {
        IGuiItemStackGroup itemStacks = recipeLayout.getItemStacks();
        itemStacks.init(0, true, 9, 17);
        itemStacks.init(1, false, 84, 17);
        itemStacks.setBackground(0, slot);
        itemStacks.setBackground(1, slot);
        itemStacks.set(ingredients);
    }

}
