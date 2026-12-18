/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import ae2.client.gui.AEBaseGui;
import ae2.container.AEBaseContainer;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.container.ContainerEMCSetStockAmount;

import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Fallback for the title override that {@code ContainerTitleMixin} performs on the container itself: when the mixin
 * configuration is not loaded (development workspaces load classes from directories, whose classpath entries carry no
 * {@code MixinConfigs} manifest attribute) this event still replaces the AE2 style document's hard-coded caption.
 */
@Mod.EventBusSubscriber(modid = AppliedE.MOD_ID, value = Side.CLIENT)
public final class GuiTitleHandler {

    private GuiTitleHandler() { }

    @SubscribeEvent
    public static void onGuiOpen(GuiOpenEvent event) {
        if (!(event.getGui() instanceof AEBaseGui<?> gui)) {
            return;
        }

        AEBaseContainer container = gui.getContainer();

        if (container == null || container.getGuiTitle() != null || container instanceof ContainerEMCSetStockAmount) {
            return;
        }

        ItemStack icon = AppliedE.getGuiTitleIcon(readHost(container, "partHost"), readHost(container, "tileEntityHost")
        );

        if (icon == null || icon.isEmpty()) {
            return;
        }

        setDialogTitle(gui, new TextComponentString(icon.getDisplayName()));
    }

    private static Object readHost(AEBaseContainer container, String fieldName) {
        try {
            Field field = AEBaseContainer.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(container);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static void setDialogTitle(AEBaseGui<?> gui, ITextComponent title) {
        try {
            Method method = AEBaseGui.class.getDeclaredMethod("setTextContent", String.class, ITextComponent.class);
            method.setAccessible(true);
            method.invoke(gui, "dialog_title", title);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

}
