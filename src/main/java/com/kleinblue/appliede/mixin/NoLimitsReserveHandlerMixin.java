/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.mixin;

import com.kleinblue.appliede.compat.NoLimitsReserveSync;
import com.lord.projecte_no_limits.net.PacketReserve;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.math.BigInteger;

/**
 * Makes ProjectE No Limits start on a dedicated server.
 * <p>
 * Version 1.3.0 reads the synced reserve straight out of {@code Minecraft} and {@code EntityPlayerSP}:
 * <pre>
 * Handler.onMessage -> Minecraft.func_71410_x()
 *                   -> Minecraft.field_71439_g (EntityPlayerSP)
 * </pre>
 * Forge strips the client classes on a dedicated server, so merely loading that class throws
 * {@code NoClassDefFoundError: net/minecraft/client/entity/EntityPlayerSP} and the mod fails during
 * {@code POSTINITIALIZATION}, taking the server down with it.
 * <p>
 * The packet only ever travels server to client ({@code ServerEvents} calls
 * {@code SimpleNetworkWrapper.sendTo(packet, EntityPlayerMP)} and nothing sends it upwards), so the server never has a
 * packet to handle and the body is reduced to a side check. The client keeps the original behaviour, routed through
 * {@link NoLimitsReserveSync} so that verifying this method never resolves a client class on the server.
 * <p>
 * The compiler generated lambda has to be blanked as well: the JVM verifies every method of a class when it is loaded,
 * and that one reads {@code Minecraft.player}, so leaving it in place brings the crash straight back.
 * <p>
 * {@link Pseudo} keeps the mixin silent when the mod is not installed.
 */
@Pseudo
@Mixin(targets = "com.lord.projecte_no_limits.net.PacketReserve$Handler", remap = false)
public abstract class NoLimitsReserveHandlerMixin {

    /**
     * Dead code once {@link #onMessage} is replaced; blanked only so the server can load the class at all.
     * The name is the compiler generated one and cannot be renamed, hence the checkstyle suppression.
     */
    // CHECKSTYLE:OFF
    @Overwrite(remap = false)
    private static void lambda$onMessage$0(BigInteger reserve) {
        // Replaced together with the handler body.
    }

    // CHECKSTYLE:ON

    /**
     * Replaces the handler body, which cannot be loaded on the server as it stands.
     */
    @Overwrite(remap = false)
    public IMessage onMessage(PacketReserve message, MessageContext ctx) {
        // Physical side, not logical: only a process that really has the client classes may touch them, and a
        // dedicated server is exactly the side this mixin exists for.
        if (FMLCommonHandler.instance().getSide().isClient()) {
            NoLimitsReserveSync.apply(message);
        }

        return null;
    }

}
