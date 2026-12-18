/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/**
 * Forge config for the EMC storage integration.
 */
public final class AppliedEConfig {

    private static final String CATEGORY = "general";

    public static int emcPerByte = 1000;
    public static int emcPerOperation = 2000;
    public static double moduleEnergyUsage = 8.0;
    /** AE power spent per {@link #emcPerOperation} worth of EMC bought with EMC. 0 turns the cost off. */
    public static double transmutationPowerMultiplier = 1.0;
    public static boolean terminalExtractFromOwnEmcOnly = false;
    /** Upstream allows buying with EMC only from the transmutation terminal, not from any ME terminal. */
    public static boolean terminalExtractFromAnyContainer = false;
    public static int emcTierColours = 10;

    private AppliedEConfig() { }

    public static void load(File file) {
        var config = new Configuration(file);
        config.load();

        emcPerByte = config.getInt("emcPerByte", CATEGORY, emcPerByte, 1, 1_000_000_000,
            "How much EMC fits into a single byte of storage cells"
        );
        emcPerOperation = config.getInt("emcPerOperation", CATEGORY, emcPerOperation, 1, 1_000_000_000,
            "How much EMC is moved per bus operation"
        );
        moduleEnergyUsage = config.getFloat("moduleEnergyUsage", CATEGORY, (float) moduleEnergyUsage, 0F, 10_000F,
            "Idle AE power usage of the ME Transmutation Module"
        );
        transmutationPowerMultiplier = config.getFloat("transmutationPowerMultiplier", CATEGORY,
            (float) transmutationPowerMultiplier, 0F, 10_000F,
            "AE power used to transmute items, per emcPerOperation worth of EMC. 0 disables the power cost"
        );
        terminalExtractFromOwnEmcOnly = config.getBoolean("terminalExtractFromOwnEmcOnly", CATEGORY,
            terminalExtractFromOwnEmcOnly,
            "Whether a player may only spend his own EMC when buying items or crafting. Off by default, as upstream: " +
                "everything the modules on the network hold is one pool, so any player on the network can spend it."
        );
        emcTierColours = config.getInt("emcTierColours", "client", emcTierColours, 1, Integer.MAX_VALUE,
            "How many different colours are used to tint the higher tiers of EMC in terminals"
        );

        terminalExtractFromAnyContainer = config.getBoolean("terminalExtractFromAnyContainer", CATEGORY,
            terminalExtractFromAnyContainer,
            "Allow buying items with EMC from any ME terminal instead of only from the transmutation terminal. " +
                "Off by default, as upstream: elsewhere only stored items are served, never bought with EMC."
        );

        if (config.hasChanged()) {
            config.save();
        }
    }

}
