/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.mixin;

import ae2.api.parts.IPart;
import ae2.container.AEBaseContainer;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.container.ContainerEMCSetStockAmount;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

/**
 * Gives the screens of this mod the title of their own item instead of the one AE2 baked into the reuse of its style
 * documents: the import/export bus and interface styles hard-code {@code gui.ae2.ImportBus} and friends. AE2 only uses
 * a container-provided title when the host has a custom name, so every other screen falls back to that hard-coded text.
 */
@Mixin(AEBaseContainer.class)
public abstract class ContainerTitleMixin {

    @Shadow @Final private IPart partHost;

    @Shadow @Final private TileEntity tileEntityHost;

    @Inject(method = "getGuiTitle", at = @At("RETURN"), cancellable = true)
    private void appliede$ownTitle(CallbackInfoReturnable<ITextComponent> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }

        // The stock amount editor reuses the interface host but has its own "Select amount" title.
        if ((Object) this instanceof ContainerEMCSetStockAmount) {
            return;
        }

        ItemStack icon = AppliedE.getGuiTitleIcon(this.partHost, this.tileEntityHost);

        if (icon != null && !icon.isEmpty()) {
            cir.setReturnValue(new TextComponentString(icon.getDisplayName()));
        }
    }

}
