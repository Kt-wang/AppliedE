/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.part;

import ae2.api.config.Actionable;
import ae2.api.config.PowerMultiplier;
import ae2.api.networking.energy.IEnergySource;
import ae2.api.parts.IPartItem;
import ae2.api.parts.IPartModel;
import ae2.api.storage.ILinkStatus;
import ae2.items.parts.PartModels;
import ae2.parts.PartModel;
import ae2.parts.reporting.AbstractTerminalPart;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.misc.TransmutationTerminalHost;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;

/**
 * A regular ME terminal that can also pay for crafting with the network's EMC. The item list is the grid storage
 * itself, exactly like the upstream part: everything stored in the network shows up here, and EMC reaches the list
 * through the transmutation interface that publishes it as a storage.
 */
public final class TransmutationTerminalPart extends AbstractTerminalPart implements TransmutationTerminalHost, IEnergySource {

    @PartModels public static final ResourceLocation MODEL_OFF = AppliedE.id("part/transmutation_terminal_off");

    @PartModels public static final ResourceLocation MODEL_ON = AppliedE.id("part/transmutation_terminal_on");

    public static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE, MODEL_OFF, MODEL_STATUS_OFF);
    public static final IPartModel MODELS_ON = new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_ON);
    public static final IPartModel MODELS_HAS_CHANNEL = new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_HAS_CHANNEL);

    private boolean shiftToTransmute;

    public TransmutationTerminalPart(IPartItem<?> partItem) {
        super(partItem);
    }

    /**
     * Transmutation is paid for in EMC, so the terminal never consumes AE power when moving items in or out.
     */
    @Override
    public double extractAEPower(double amt, Actionable mode, PowerMultiplier usePowerMultiplier) {
        return amt;
    }

    /**
     * The terminal stays usable on a grid without a power source, because it only needs EMC.
     */
    @Override
    public ILinkStatus getLinkStatus() {
        return getMainNode().getNode() != null ? ILinkStatus.ofConnected() : super.getLinkStatus();
    }

    @Override
    public boolean getShiftToTransmute() {
        return shiftToTransmute;
    }

    @Override
    public void setShiftToTransmute(boolean shift) {
        shiftToTransmute = shift;
        saveChanges();
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        shiftToTransmute = data.getBoolean("shiftToTransmute");
    }

    @Override
    public void writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setBoolean("shiftToTransmute", shiftToTransmute);
    }

    @Override
    public IPartModel getStaticModels() {
        return selectModel(MODELS_OFF, MODELS_ON, MODELS_HAS_CHANNEL);
    }

    @Override
    public boolean onUseWithoutItem(EntityPlayer player, Vec3d pos) {
        if (!player.world.isRemote) {
            openTerminal(player);
        }

        return true;
    }

    /**
     * AE2's default sub-screen return reopens the terminal through its own GUI handler, which would drop the player
     * into a plain ME storage terminal. This part is opened through AppliedE's handler instead, so returning from a
     * crafting sub-screen has to go back through the same route.
     */
    @Override
    public void returnToMainContainer(EntityPlayer player, ae2.container.ISubGui subGui) {
        if (!player.world.isRemote) {
            openTerminal(player);
        }
    }

    private void openTerminal(EntityPlayer player) {
        var tile = getHost().getTileEntity();

        if (tile != null) {
            player.openGui(AppliedE.INSTANCE, AppliedE.GUI_TRANSMUTATION_TERMINAL, player.world, tile.getPos().getX(),
                tile.getPos().getY(), tile.getPos().getZ()
            );
        }
    }

}
