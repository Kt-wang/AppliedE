/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.block;

import ae2.api.AECapabilities;
import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IGridNodeListener;
import ae2.api.networking.IManagedGridNode;
import ae2.helpers.externalstorage.GenericStackItemStorage;
import ae2.tile.grid.AENetworkedTile;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogic;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogicHost;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;

import java.util.List;
import javax.annotation.Nullable;

public class TileEMCInterface extends AENetworkedTile implements EMCInterfaceLogicHost {

    private static final IGridNodeListener<TileEMCInterface> NODE_LISTENER = new IGridNodeListener<>() {

        @Override
        public void onSaveChanges(TileEMCInterface nodeOwner, IGridNode node) {
            nodeOwner.saveChanges();
        }

        @Override
        public void onGridChanged(TileEMCInterface nodeOwner, IGridNode node) {
            nodeOwner.logic.gridChanged();
        }

        @Override
        public void onStateChanged(TileEMCInterface nodeOwner, IGridNode node, State state) {
            if (state == State.GRID_BOOT) {
                nodeOwner.logic.gridChanged();
            }
        }

    };

    private final EMCInterfaceLogic logic = new EMCInterfaceLogic(this.getMainNode(), this, AppliedE.emcInterfaceItem);

    @Nullable private GenericStackItemStorage itemHandler;

    @Override
    protected IManagedGridNode createMainNode() {
        return GridHelper.createManagedNode(this, NODE_LISTENER);
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(AppliedE.emcInterfaceItem);
    }

    @Override
    public void saveAdditional(NBTTagCompound data) {
        super.saveAdditional(data);
        this.logic.writeToNBT(data);
    }

    @Override
    public void loadTag(NBTTagCompound data) {
        super.loadTag(data);
        this.logic.readFromNBT(data);
    }

    @Override
    public void addAdditionalDrops(List<ItemStack> drops) {
        super.addAdditionalDrops(drops);
        this.logic.addDrops(drops);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        this.logic.clearContent();
    }

    @Override
    public EMCInterfaceLogic getInterfaceLogic() {
        return this.logic;
    }

    @Override
    public net.minecraft.tileentity.TileEntity getHostTile() {
        return this;
    }

    @Override
    public ae2.api.upgrades.IUpgradeInventory getUpgrades() {
        return this.logic.getUpgrades();
    }

    /**
     * Upstream registers the interface logic's inventory as {@code AECapabilities.ME_STORAGE} and its stock-keeping
     * buffer as {@code Capabilities.ItemHandler.BLOCK}, which is what lets hoppers feed items in to be converted.
     */
    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY ||
            capability == AECapabilities.ME_STORAGE ||
            super.hasCapability(capability, facing);
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing facing) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            if (this.itemHandler == null) {
                this.itemHandler = new GenericStackItemStorage(this.logic.getStorage());
            }

            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this.itemHandler);
        }

        if (capability == AECapabilities.ME_STORAGE) {
            var inventory = this.logic.getInventory();
            return inventory != null ? AECapabilities.ME_STORAGE.cast(inventory) : null;
        }

        return super.getCapability(capability, facing);
    }

}
