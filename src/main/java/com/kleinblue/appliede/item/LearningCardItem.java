/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.item;

import ae2.items.materials.UpgradeCardItem;

/**
 * Upgrade card that lets the ME Transmutation Interface learn items it transmutes back into EMC.
 */
public class LearningCardItem extends UpgradeCardItem {

    public LearningCardItem() {
        super();
        this.setMaxStackSize(1);
    }

}
