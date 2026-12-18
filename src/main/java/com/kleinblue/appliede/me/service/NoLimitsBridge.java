/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.service;

import moze_intel.projecte.api.capabilities.IKnowledgeProvider;

import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Method;
import java.math.BigInteger;

/**
 * Optional bridge to ProjectE No Limits.
 * <p>
 * That mod keeps {@code IKnowledgeProvider.getEmc()} as a plain {@code long} and parks everything past
 * {@link Long#MAX_VALUE} in a BigInteger reserve carried by the provider. When it is installed the network has to read
 * and write through it: {@link EMCStorage} keeps its own overflow as well, and letting both track the same EMC makes
 * them drift apart as soon as a player spends anything outside this terminal.
 * <p>
 * The mod is an optional dependency, so its classes are reached reflectively and only when it is actually loaded.
 */
public final class NoLimitsBridge {

    private static final String MOD_ID = "projecte_no_limits";
    private static final String BIG_EMC = "com.lord.projecte_no_limits.bigemc.BigEmc";

    private static Method getTotal;
    private static Method addBig;
    private static Method removeBig;
    private static boolean resolved;

    private NoLimitsBridge() { }

    private static synchronized void resolve() {
        if (resolved) {
            return;
        }

        resolved = true;

        if (!Loader.isModLoaded(MOD_ID)) {
            return;
        }

        try {
            var bigEmc = Class.forName(BIG_EMC);
            getTotal = bigEmc.getMethod("getTotal", IKnowledgeProvider.class);
            addBig = bigEmc.getMethod("addBig", IKnowledgeProvider.class, BigInteger.class);
            removeBig = bigEmc.getMethod("removeBig", IKnowledgeProvider.class, BigInteger.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            getTotal = null;
            addBig = null;
            removeBig = null;
        }
    }

    public static boolean isAvailable() {
        resolve();
        return getTotal != null;
    }

    /**
     * Total EMC held by the provider, including the reserve that past-long amounts live in.
     */
    public static BigInteger getTotal(IKnowledgeProvider provider) {
        resolve();

        if (getTotal == null) {
            return BigInteger.valueOf(provider.getEmc());
        }

        try {
            return (BigInteger) getTotal.invoke(null, provider);
        } catch (ReflectiveOperationException e) {
            return BigInteger.valueOf(provider.getEmc());
        }
    }

    /**
     * Adds EMC, handing the past-long part over to the mod's reserve. Only called once {@link #isAvailable()}.
     */
    public static void add(IKnowledgeProvider provider, BigInteger amount) {
        if (amount.signum() <= 0) {
            return;
        }

        resolve();

        if (addBig == null) {
            return;
        }

        try {
            addBig.invoke(null, provider, amount);
        } catch (ReflectiveOperationException ignored) {
            // Optional feature: fall back to leaving the amount where it was rather than corrupting the balance.
        }
    }

    /**
     * Removes up to {@code amount} EMC and reports what was actually taken. Only called once {@link #isAvailable()}.
     */
    public static BigInteger remove(IKnowledgeProvider provider, BigInteger amount) {
        if (amount.signum() <= 0) {
            return BigInteger.ZERO;
        }

        var taken = getTotal(provider).min(amount);

        if (taken.signum() <= 0) {
            return BigInteger.ZERO;
        }

        resolve();

        if (removeBig == null) {
            return BigInteger.ZERO;
        }

        try {
            removeBig.invoke(null, provider, taken);
            return taken;
        } catch (ReflectiveOperationException e) {
            return BigInteger.ZERO;
        }
    }

}
