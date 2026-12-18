/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.block;

import ae2.block.AEBaseTileBlock;
import com.kleinblue.appliede.AppliedE;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class EMCInterfaceBlock extends AEBaseTileBlock<TileEMCInterface> {

    public EMCInterfaceBlock() {
        super(Material.IRON);
        this.setHardness(2.2F);
        this.setResistance(11F);
        this.setTileEntity(TileEMCInterface.class);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
        EnumFacing side, float hitX, float hitY, float hitZ
    ) {
        if (super.onBlockActivated(world, pos, state, player, hand, side, hitX, hitY, hitZ)) {
            return true;
        }

        if (!world.isRemote) {
            player.openGui(AppliedE.INSTANCE, AppliedE.GUI_EMC_INTERFACE, world, pos.getX(), pos.getY(), pos.getZ());
        }

        return true;
    }

}
