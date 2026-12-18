/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.mixin.AttachCapabilitiesEventAccessor;
import moze_intel.projecte.impl.KnowledgeImpl;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Puts the team provider in place of the provider ProjectE attaches to a player.
 */
@Mod.EventBusSubscriber(modid = AppliedE.MOD_ID)
public final class TeamCapabilityHandler {

    private static boolean reportedMissingMixin;

    private TeamCapabilityHandler() { }

    /**
     * Runs after ProjectE has attached its own provider and replaces it. Fake players keep the ProjectE provider:
     * they belong to machines and are not part of any team.
     * <p>
     * The type parameter has to be {@link Entity}: Forge fires this event as {@code AttachCapabilitiesEvent<Entity>}
     * whatever the entity really is, and the event bus drops a listener whose type parameter does not match the one the
     * event was created with. Declaring it as {@code EntityPlayer} makes the listener never run.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (!TeamManager.isEnabled() ||
            !(event.getObject() instanceof EntityPlayerMP player) ||
            player instanceof FakePlayer) {
            return;
        }

        if (!(event instanceof AttachCapabilitiesEventAccessor accessor)) {
            // Only reachable when the mixin config did not load: without the accessor there is no way to replace the
            // provider ProjectE already put in. Say so once instead of failing every login with a class cast.
            if (!reportedMissingMixin) {
                reportedMissingMixin = true;
                AppliedE.LOGGER.error("[appliede] Mixin AttachCapabilitiesEventAccessor is not applied, team sharing stays off. " +
                        "Start the game with '--mixin.config mixins.appliede.json'."
                );
            }
            return;
        }

        accessor.appliede$caps().put(KnowledgeImpl.Provider.NAME, TeamProviderFactory.create(player));
    }

}
