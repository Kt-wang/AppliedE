/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import org.junit.jupiter.api.BeforeAll;

import net.minecraft.init.Bootstrap;

/** Registers the vanilla blocks and items once, which the item stacks of the tests need. */
abstract class Booted {

    @BeforeAll
    static void registerVanilla() {
        Bootstrap.register();
    }

}
