/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Every team of the save, stored with the overworld the way Team ProjectE stores its teams.
 */
public final class TeamManager extends WorldSavedData {

    private static final String DATA_NAME = "appliede_teams";
    private static final String TAG_TEAMS = "Teams";

    private final Map<UUID, Team> teams = new HashMap<>();

    /** Player to team, rebuilt from the teams themselves whenever it turns out to be stale. */
    private final Map<UUID, UUID> playerTeams = new HashMap<>();

    public TeamManager() {
        super(DATA_NAME);
    }

    public TeamManager(String name) {
        super(name);
    }

    /**
     * Teams are handled here unless another mod already ties ProjectE to teams; then that mod stays in charge and
     * nothing of this package is used.
     */
    public static boolean isEnabled() {
        return !Loader.isModLoaded("peteams") && !Loader.isModLoaded("blet");
    }

    /** The teams of the running server, or {@code null} while no server world is loaded. */
    @Nullable
    public static TeamManager get() {
        var server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return null;
        }

        var world = server.getWorld(0);
        if (world == null) {
            return null;
        }

        MapStorage storage = world.getMapStorage();
        var manager = (TeamManager) storage.getOrLoadData(TeamManager.class, DATA_NAME);
        if (manager == null) {
            manager = new TeamManager(DATA_NAME);
            storage.setData(DATA_NAME, manager);
        }
        return manager;
    }

    /** The team the player belongs to, or {@code null}. */
    @Nullable
    public static Team teamOf(UUID player) {
        var manager = get();
        return manager != null ? manager.getTeamByMember(player) : null;
    }

    @Nullable
    Team getTeam(UUID id) {
        return teams.get(id);
    }

    @Nullable
    Team getTeamByMember(UUID player) {
        UUID teamId = playerTeams.get(player);
        if (teamId != null) {
            return teams.get(teamId);
        }

        for (var team : teams.values()) {
            if (team.isMember(player)) {
                playerTeams.put(player, team.getId());
                return team;
            }
        }
        return null;
    }

    /** The team the player belongs to, creating a team of just this player when there is none. */
    @Nullable
    Team getOrCreateTeam(UUID player) {
        var team = getTeamByMember(player);
        if (team == null) {
            team = new Team(UUID.randomUUID(), player, this);
            teams.put(team.getId(), team);
            playerTeams.put(player, team.getId());
            markDirty();
        }
        return team;
    }

    Collection<Team> getTeams() {
        return teams.values();
    }

    void removeTeam(UUID id) {
        var team = teams.remove(id);
        if (team != null) {
            for (var member : team.getAll()) {
                playerTeams.remove(member);
            }
            markDirty();
        }
    }

    void invalidate(UUID player) {
        playerTeams.remove(player);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        teams.clear();
        playerTeams.clear();

        NBTTagList list = tag.getTagList(TAG_TEAMS, Constants.NBT.TAG_COMPOUND);
        for (var i = 0; i < list.tagCount(); i++) {
            var team = new Team(list.getCompoundTagAt(i), this);
            teams.put(team.getId(), team);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        var list = new NBTTagList();
        for (var team : new ArrayList<>(teams.values())) {
            list.appendTag(team.write());
        }
        tag.setTag(TAG_TEAMS, list);
        return tag;
    }

}
