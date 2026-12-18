/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.misc;

import ae2.api.upgrades.IUpgradeInventory;
import ae2.api.upgrades.IUpgradeableObject;

import net.minecraft.tileentity.TileEntity;

import javax.annotation.Nullable;

public interface EMCInterfaceLogicHost extends IUpgradeableObject {

    EMCInterfaceLogic getInterfaceLogic();

    void saveChanges();

    @Nullable
    TileEntity getHostTile();

    @Override
    IUpgradeInventory getUpgrades();

}
