/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.compat;

import com.lord.projecte_no_limits.net.PacketReserve;

import java.lang.reflect.Field;

/**
 * Server safe entry point for the reserve ProjectE No Limits syncs to the client.
 * <p>
 * The actual work needs {@code Minecraft} and {@code EntityPlayerSP}, which do not exist on a dedicated server. Calling
 * that class statically from a method the server also verifies would drag the client classes back in and reproduce the
 * very crash this is here to fix, so the class name is a string and the applier is only ever loaded on the client.
 */
public final class NoLimitsReserveSync {

    private static final String CLIENT_APPLIER = "com.kleinblue.appliede.compat.ClientReserveApplier";

    private static Field valueField;

    private NoLimitsReserveSync() { }

    /**
     * Reads the serialized reserve off the packet and hands it to the client side, doing nothing on the server.
     */
    public static void apply(PacketReserve message) {
        try {
            Class.forName(CLIENT_APPLIER).getMethod("apply", String.class).invoke(null, readValue(message));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Only ever reached off the client, where there is no reserve to write back.
        }
    }

    /**
     * The packet keeps its payload in a private field with only a synthetic accessor, so read it reflectively.
     */
    private static String readValue(PacketReserve message) throws ReflectiveOperationException {
        if (valueField == null) {
            var field = PacketReserve.class.getDeclaredField("value");
            field.setAccessible(true);
            valueField = field;
        }

        return (String) valueField.get(message);
    }

}
