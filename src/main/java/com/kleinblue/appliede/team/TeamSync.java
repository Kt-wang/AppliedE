/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import com.kleinblue.appliede.AppliedE;
import moze_intel.projecte.api.ProjectEAPI;
import moze_intel.projecte.gameObjs.container.TransmutationContainer;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Pushes a team's EMC and knowledge to its online members a moment after they changed.
 * <p>
 * A member who spends EMC or learns an item changes what every other member sees. Only a player with a transmutation
 * table open displays the number, so the push is limited to them; the knowledge a terminal lists is read on the server
 * and needs no packet at all. EMC moves many times a second while a member transmutes or collects, so the changed
 * teams are collected here and sent at most once a second.
 */
@Mod.EventBusSubscriber(modid = AppliedE.MOD_ID)
public final class TeamSync {

    private static final int TICKS_PER_SYNC = 20;

    private static final Set<UUID> PENDING = new LinkedHashSet<>();

    private static int ticks;

    private TeamSync() { }

    /** Marks the team as changed; the members get the new state on the next push. */
    static void markDirty(Team team) {
        PENDING.add(team.getId());
    }

    /** Drops everything that is still waiting; called when the server stops. */
    public static void clear() {
        PENDING.clear();
        ticks = 0;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }

        if (++ticks < TICKS_PER_SYNC) {
            return;
        }

        ticks = 0;

        var server = FMLCommonHandler.instance().getMinecraftServerInstance();
        var manager = TeamManager.get();

        for (var id : new ArrayList<>(PENDING)) {
            var team = manager != null ? manager.getTeam(id) : null;
            if (team == null || server == null) {
                continue;
            }

            for (UUID member : team.getAll()) {
                var player = server.getPlayerList().getPlayerByUUID(member);
                if (player == null || !(player.openContainer instanceof TransmutationContainer)) {
                    continue;
                }

                var provider = player.getCapability(ProjectEAPI.KNOWLEDGE_CAPABILITY, null);
                if (provider instanceof TeamKnowledgeProvider teamProvider) {
                    teamProvider.sync(player);
                }
            }
        }

        PENDING.clear();
    }

}
