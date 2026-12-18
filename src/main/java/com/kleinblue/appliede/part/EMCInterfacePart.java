/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.part;

import ae2.api.parts.IPartCollisionHelper;
import ae2.api.parts.IPartItem;
import ae2.api.parts.IPartModel;
import ae2.core.AppEng;
import ae2.items.parts.PartModels;
import ae2.parts.AEBasePart;
import ae2.parts.PartModel;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogic;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogicHost;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import javax.annotation.Nullable;

public class EMCInterfacePart extends AEBasePart implements EMCInterfaceLogicHost {

    private static final ResourceLocation MODEL_BASE = AppliedE.id("part/emc_interface");

    @PartModels private static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE,
        AppEng.makeId("part/interface_off")
    );

    @PartModels private static final IPartModel MODELS_ON = new PartModel(MODEL_BASE, AppEng.makeId("part/interface_on")
    );

    @PartModels private static final IPartModel MODELS_HAS_CHANNEL = new PartModel(MODEL_BASE,
        AppEng.makeId("part/interface_has_channel")
    );

    private final EMCInterfaceLogic logic = new EMCInterfaceLogic(this.getMainNode(), this, AppliedE.cableEmcInterface);

    public EMCInterfacePart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().setIdlePowerUsage(3);
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        bch.addBox(2, 2, 14, 14, 14, 16);
        bch.addBox(5, 5, 12, 11, 11, 14);
    }

    @Override
    public IPartModel getStaticModels() {
        return isActive() ? MODELS_HAS_CHANNEL : isPowered() ? MODELS_ON : MODELS_OFF;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.logic.readFromNBT(data);
    }

    @Override
    public void writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        this.logic.writeToNBT(data);
    }

    @Override
    public void addAdditionalDrops(List<ItemStack> drops, boolean wrenched) {
        this.logic.addDrops(drops);
    }

    @Override
    public boolean onUseWithoutItem(EntityPlayer player, Vec3d pos) {
        if (!player.world.isRemote) {
            openInterface(player);
        }

        return true;
    }

    /**
     * AE2's own interface part forwards a click with an item in hand to {@link #onUseWithoutItem}, and players routinely
     * keep the part stack in hand right after placing one. Without the same fallback the part looks like it has no GUI.
     */
    @Override
    public boolean onUseItemOn(ItemStack heldItem, EntityPlayer player, EnumHand hand, Vec3d pos) {
        if (super.onUseItemOn(heldItem, player, hand, pos)) {
            return true;
        }

        return onUseWithoutItem(player, pos);
    }

    private void openInterface(EntityPlayer player) {
        var host = getHost();
        var tile = host == null ? null : host.getTileEntity();

        if (tile == null) {
            AppliedE.LOGGER.warn("EMC interface part ({}) at {} has no host tile, its GUI cannot be opened", getSide(),
                player.getPosition()
            );
            return;
        }

        player.openGui(AppliedE.INSTANCE, AppliedE.GUI_EMC_INTERFACE, player.world, tile.getPos().getX(),
            tile.getPos().getY(), tile.getPos().getZ()
        );
    }

    @Override
    public EMCInterfaceLogic getInterfaceLogic() {
        return this.logic;
    }

    @Override
    public void saveChanges() {
        getHost().markForSave();
    }

    @Nullable
    @Override
    public TileEntity getHostTile() {
        return getHost().getTileEntity();
    }

    @Override
    public ae2.api.upgrades.IUpgradeInventory getUpgrades() {
        return this.logic.getUpgrades();
    }

}
