/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import ae2.api.client.AEKeyRenderHandler;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.AppliedEConfig;
import com.kleinblue.appliede.me.key.EMCKey;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.awt.Color;
import java.util.List;

/**
 * Lets AE terminals draw the {@code projecte:emc} key instead of crashing on a missing render handler.
 */
@SideOnly(Side.CLIENT)
public final class EMCKeyRenderHandler implements AEKeyRenderHandler<EMCKey> {

    private static final ResourceLocation ICON = new ResourceLocation(AppliedE.MOD_ID,
        "textures/item/dummy_emc_item.png"
    );

    @Override
    public void drawInGui(Minecraft minecraft, int x, int y, EMCKey stack) {
        var tier = Math.max(1, stack.getTier());
        var intervals = Math.max(1, AppliedEConfig.emcTierColours);
        var hue = ((tier - 1) * 360F / intervals) / 360F;
        var rgb = Color.HSBtoRGB(hue, tier == 1 ? 0F : 0.6F, 1F);

        GlStateManager.color(((rgb >> 16) & 0xFF) / 255F, ((rgb >> 8) & 0xFF) / 255F, (rgb & 0xFF) / 255F, 1F);
        minecraft.getTextureManager().bindTexture(ICON);
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, 16, 16, 16, 16);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @Override
    public void drawOnBlockFace(EMCKey what, float scale, int combinedLight, World level) {
        // EMC has no in-world representation.
    }

    @Override
    public ITextComponent getDisplayName(EMCKey stack) {
        return stack.getDisplayName();
    }

    @Override
    public List<ITextComponent> getTooltip(EMCKey stack) {
        return List.of(stack.getDisplayName(), new TextComponentTranslation("gui.appliede.emc_tier", stack.getTier()));
    }

}
