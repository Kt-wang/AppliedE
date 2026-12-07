/*
 * Copyright (c) 2026 KleinBlue_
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
