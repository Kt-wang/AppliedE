/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import moze_intel.projecte.api.ProjectEAPI;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;
import moze_intel.projecte.api.event.PlayerKnowledgeChangeEvent;
import moze_intel.projecte.gameObjs.ObjHandler;
import moze_intel.projecte.network.PacketHandler;
import moze_intel.projecte.network.packets.KnowledgeSyncPKT;
import moze_intel.projecte.playerData.Transmutation;
import moze_intel.projecte.utils.EMCHelper;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;

import java.math.BigInteger;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * The knowledge provider of a player on the server. EMC and transmutation knowledge are not stored on the player but
 * read from and written to his team, so members of a sharing team work with the same EMC and the same knowledge.
 * Only the locks of the transmutation table inputs stay with the player.
 * <p>
 * This is the part of the team sharing that stands in for what Team ProjectE does with its own provider.
 */
public class TeamKnowledgeProvider implements IKnowledgeProvider, ICapabilitySerializable<NBTTagCompound> {

    /** The key ProjectE No Limits keeps its past-long reserve under, both in player data and in a knowledge sync. */
    private static final String TAG_RESERVE = "pnl_reserve";

    @Nullable private final EntityPlayer player;
    private final Supplier<UUID> playerUUID;
    private final IItemHandlerModifiable inputLocks = new ItemStackHandler(9);

    public TeamKnowledgeProvider(EntityPlayer player) {
        this.player = player;
        this.playerUUID = player::getUniqueID;
    }

    /** A provider for a player who is not in the world, for example one who is looked up while offline. */
    public TeamKnowledgeProvider(UUID playerUUID) {
        this.player = null;
        this.playerUUID = () -> playerUUID;
    }

    /** The part of a total that fits into a long. */
    static long longPart(BigInteger total) {
        return total.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();
    }

    /** The part of a total that does not fit into a long. */
    static BigInteger reserveOf(BigInteger total) {
        return total.subtract(total.min(BigInteger.valueOf(Long.MAX_VALUE)));
    }

    /**
     * Sends every online member of the team his current EMC and knowledge. Used whenever something about the team
     * changed, so a member who shares his EMC with the others sees their spending right away.
     */
    static void syncTeam(Team team) {
        var server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return;
        }

        for (UUID member : team.getAll()) {
            var player = server.getPlayerList().getPlayerByUUID(member);
            if (player != null) {
                var provider = player.getCapability(ProjectEAPI.KNOWLEDGE_CAPABILITY, null);
                if (provider instanceof TeamKnowledgeProvider teamProvider) {
                    teamProvider.sync(player);
                }
            }
        }
    }

    /** The team of this player, created on first use, or {@code null} while no world is loaded. */
    @Nullable
    protected Team team() {
        var manager = TeamManager.get();
        return manager != null ? manager.getOrCreateTeam(playerUUID.get()) : null;
    }

    protected final UUID playerId() {
        return playerUUID.get();
    }

    private void fireChanged() {
        if (player != null) {
            MinecraftForge.EVENT_BUS.post(new PlayerKnowledgeChangeEvent(player));
        }
    }

    @Override
    public boolean hasFullKnowledge() {
        var team = team();
        return team != null && team.hasFullKnowledge(playerUUID.get());
    }

    @Override
    public void setFullKnowledge(boolean fullKnowledge) {
        var team = team();
        if (team == null) {
            return;
        }

        UUID player = playerUUID.get();
        if (team.hasFullKnowledge(player) != fullKnowledge) {
            team.setFullKnowledge(fullKnowledge, player);
            fireChanged();
        }
    }

    @Override
    public boolean hasKnowledge(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }

        var team = team();
        return team != null && team.hasKnowledge(playerUUID.get(), stack);
    }

    @Override
    public boolean addKnowledge(ItemStack stack) {
        var team = team();
        if (team == null || hasFullKnowledge()) {
            return false;
        }

        UUID player = playerUUID.get();
        if (stack.getItem() == ObjHandler.tome) {
            team.addKnowledge(player, stack);
            team.setFullKnowledge(true, player);
            fireChanged();
            return true;
        }

        if (team.addKnowledge(player, stack)) {
            fireChanged();
            return true;
        }
        return false;
    }

    @Override
    public boolean removeKnowledge(ItemStack stack) {
        var team = team();
        if (team == null) {
            return false;
        }

        UUID player = playerUUID.get();
        boolean removed = false;
        if (stack.getItem() == ObjHandler.tome && team.hasFullKnowledge(player)) {
            team.setFullKnowledge(false, player);
            removed = true;
        }
        if (!team.hasFullKnowledge(player) && team.removeKnowledge(player, stack)) {
            removed = true;
        }
        if (removed) {
            fireChanged();
        }
        return removed;
    }

    @Override
    public void clearKnowledge() {
        var team = team();
        if (team == null) {
            return;
        }

        UUID player = playerUUID.get();
        boolean had = team.hasFullKnowledge(player) || !team.getOwnKnowledge(player).isEmpty();
        team.setFullKnowledge(false, player);
        team.clearKnowledge(player);
        if (had) {
            fireChanged();
        }
    }

    @Override
    public List<ItemStack> getKnowledge() {
        if (hasFullKnowledge()) {
            return Transmutation.getCachedTomeKnowledge();
        }

        var team = team();
        return team != null ? team.getOwnKnowledge(playerUUID.get()) : Collections.emptyList();
    }

    @Override
    public IItemHandlerModifiable getInputAndLocks() {
        return inputLocks;
    }

    /** The part of the team EMC that fits into a long; the rest is kept as the reserve, see the big EMC subclass. */
    @Override
    public long getEmc() {
        var team = team();
        if (team == null) {
            return 0;
        }
        return longPart(team.getEmc(playerUUID.get()));
    }

    @Override
    public void setEmc(long emc) {
        var team = team();
        if (team == null) {
            return;
        }

        UUID player = playerUUID.get();
        team.setEmc(BigInteger.valueOf(Math.max(0, emc)).add(reserveOf(team.getEmc(player))), player);
    }

    /** Sends this player his current EMC and knowledge. */
    @Override
    public void sync(EntityPlayerMP player) {
        PacketHandler.sendTo(new KnowledgeSyncPKT(syncTag()), player);
    }

    /** The tag the client reads its EMC and knowledge from; the format is the one of ProjectE's own provider. */
    protected NBTTagCompound syncTag() {
        var team = team();
        var total = team != null ? team.getEmc(playerUUID.get()) : BigInteger.ZERO;

        var tag = new NBTTagCompound();
        tag.setLong("transmutationEmc", longPart(total));
        // The part of the team EMC past a long. ProjectE No Limits reads this key on the client; without that mod the
        // key is ignored.
        tag.setString(TAG_RESERVE, reserveOf(total).toString());
        tag.setBoolean("fullknowledge", hasFullKnowledge());
        tag.setTag("inputlock", CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.writeNBT(inputLocks, null));

        var knowledge = new NBTTagList();
        for (var stack : getKnowledge()) {
            knowledge.appendTag(stack.writeToNBT(new NBTTagCompound()));
        }
        tag.setTag("knowledge", knowledge);
        return tag;
    }

    @Override
    public NBTTagCompound serializeNBT() {
        var tag = new NBTTagCompound();
        tag.setTag("inputlock", CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.writeNBT(inputLocks, null));
        return tag;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        var locks = nbt.getTag("inputlock");
        if (locks instanceof NBTTagList list) {
            CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.readNBT(inputLocks, null, list);
        }
        importLegacy(nbt);
    }

    /**
     * Takes over what the player earned before this provider was in place. ProjectE stored his EMC and knowledge in the
     * same capability data, which is now read by this provider; without this the player would start over at zero.
     * Only a player who is alone in his team and has nothing there yet is taken over, so it happens once and never
     * writes over the progress of a team.
     */
    private void importLegacy(NBTTagCompound nbt) {
        if (!nbt.hasKey("transmutationEmc")) {
            return;
        }

        var team = team();
        if (team == null) {
            return;
        }

        UUID player = playerUUID.get();
        if (team.getAll().size() != 1 ||
            !team.isMember(player) ||
            team.getEmc(player).signum() != 0 ||
            team.hasFullKnowledge(player) ||
            !team.getOwnKnowledge(player).isEmpty()) {
            return;
        }

        var emc = BigInteger.valueOf(Math.max(0L, nbt.getLong("transmutationEmc")));
        var reserve = nbt.getString(TAG_RESERVE);
        if (!reserve.isEmpty()) {
            try {
                emc = emc.add(new BigInteger(reserve));
            } catch (NumberFormatException ignored) {
                // A damaged tag only costs the past-long part, the rest is still taken over.
            }
        }
        if (emc.signum() > 0) {
            team.setEmc(emc, player);
        }

        if (nbt.getBoolean("fullknowledge")) {
            team.setFullKnowledge(true, player);
        }

        var list = nbt.getTagList("knowledge", Constants.NBT.TAG_COMPOUND);
        for (var i = 0; i < list.tagCount(); i++) {
            var stack = new ItemStack(list.getCompoundTagAt(i));
            if (!stack.isEmpty() && EMCHelper.doesItemHaveEmc(stack)) {
                team.addKnowledge(player, stack);
            }
        }
    }

    @Override
    public boolean hasCapability(@Nonnull Capability<?> capability, @Nullable EnumFacing facing) {
        return capability == ProjectEAPI.KNOWLEDGE_CAPABILITY;
    }

    @Nullable
    @Override
    public <T> T getCapability(@Nonnull Capability<T> capability, @Nullable EnumFacing facing) {
        return capability == ProjectEAPI.KNOWLEDGE_CAPABILITY ? ProjectEAPI.KNOWLEDGE_CAPABILITY.cast(this) : null;
    }

}
