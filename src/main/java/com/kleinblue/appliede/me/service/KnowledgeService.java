/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.service;

import ae2.api.crafting.IPatternDetails;
import ae2.api.networking.IGrid;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IGridService;
import ae2.api.networking.IGridServiceProvider;
import ae2.api.networking.IManagedGridNode;
import ae2.api.networking.crafting.ICraftingProvider;
import ae2.api.networking.security.IActionHost;
import ae2.api.stacks.AEItemKey;
import ae2.api.storage.IStorageProvider;
import com.kleinblue.appliede.me.crafting.TransmutationPattern;
import com.kleinblue.appliede.part.EMCModulePart;
import com.kleinblue.appliede.team.TeamManager;
import moze_intel.projecte.api.ProjectEAPI;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;

import net.minecraft.nbt.NBTTagCompound;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Grid-wide service that aggregates the EMC and transmutation knowledge of every player owning an EMC module on the
 * grid.
 */
public class KnowledgeService implements IGridService, IGridServiceProvider {

    private static final int TICKS_PER_SYNC = 20;

    private static final ae2.api.storage.MEStorageMonitor EMPTY_STORAGE = new EmptyStorageMonitor();

    final IGrid grid;

    private final List<IManagedGridNode> moduleNodes = new ArrayList<>();
    private final Set<UUID> trackedPlayers = new LinkedHashSet<>();
    private final Set<EMCItemView> views = Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private final Set<IPatternDetails> temporaryPatterns = new LinkedHashSet<>();
    private final EMCStorage storage = new EMCStorage(this);

    @Nullable private Set<AEItemKey> knownItemCache;

    private long knownItemCacheTime;

    @Nullable private BigInteger lastEmc;

    private int ticksSinceLastSync;
    private boolean needsSync;

    public KnowledgeService(IGrid grid) {
        this.grid = grid;
    }

    /** What a tracked player draws his EMC from: his team while it shares EMC, otherwise himself. */
    private static Object emcSourceOf(UUID player) {
        var team = TeamManager.isEnabled() ? TeamManager.teamOf(player) : null;
        return team != null && team.isSharingEmc() ? team.getId() : player;
    }

    @Override
    public void addNode(IGridNode gridNode, @Nullable NBTTagCompound savedData) {
        if (gridNode.getOwner() instanceof EMCModulePart module) {
            knownItemCache = null;
            // Upstream simply appends here. A part recreates its grid node whenever the chunk reloads, so the list may
            // hold more than one entry for the same module; adding the same node twice would be pointless though.
            if (!moduleNodes.contains(module.getMainNode())) {
                moduleNodes.add(module.getMainNode());
            }

            var uuid = gridNode.getOwningPlayerProfileId();
            if (uuid != null) {
                trackedPlayers.add(uuid);
            }

            com.kleinblue.appliede.AppliedE.LOGGER.info("[appliede] EMC module attached, owner={}, tracked={}", uuid,
                trackedPlayers.size()
            );

            updatePatterns();
        }
    }

    @Override
    public void removeNode(IGridNode gridNode) {
        if (gridNode.getOwner() instanceof EMCModulePart module) {
            knownItemCache = null;

            // If the part already re-created its node, this callback belongs to the node it replaced. Keeping the entry
            // then is essential: dropping it would leave the grid without any module, and with it without EMC.
            var mainNode = module.getMainNode();
            if (mainNode.getNode() == gridNode) {
                moduleNodes.remove(mainNode);
            }

            trackedPlayers.clear();

            for (var remaining : moduleNodes) {
                var node = remaining.getNode();
                if (node != null) {
                    var uuid = node.getOwningPlayerProfileId();
                    if (uuid != null) {
                        trackedPlayers.add(uuid);
                    }
                }
            }

            new ArrayList<>(moduleNodes).forEach(IStorageProvider::requestUpdate);
            updatePatterns();
        }
    }

    @Override
    public void onServerStartTick() {
        if (ticksSinceLastSync < TICKS_PER_SYNC) {
            ticksSinceLastSync++;
            return;
        }

        ticksSinceLastSync = 0;

        // Learning happens in ProjectE's transmutation table as well, so poll knowledge and EMC once per second and
        // push the result to every open terminal instead of only reacting to our own changes.
        var previousKnowledge = knownItemCache;
        var previousEmc = lastEmc;
        knownItemCache = null;

        var knowledge = getKnownItems();
        var emc = getEmc();
        lastEmc = emc;

        var knowledgeChanged = previousKnowledge == null || !previousKnowledge.equals(knowledge);
        var emcChanged = previousEmc == null || !previousEmc.equals(emc);

        if (knowledgeChanged) {
            views.forEach(EMCItemView::refreshList);
            new ArrayList<>(moduleNodes).forEach(ICraftingProvider::requestUpdate);
        }

        if (emcChanged) {
            // ProjectE changes EMC outside our storage (transmutation table), so the network cache would otherwise keep
            // whatever it enumerated last. Remounting the storage would briefly remove it from the network, so only
            // tell the mounted storage view that its contents changed.
            storage.onEmcChanged();
        }

        if (needsSync) {
            needsSync = false;
            syncAllEmc();
        }
    }

    void addView(EMCItemView view) {
        views.add(view);
    }

    void removeView(EMCItemView view) {
        views.remove(view);
    }

    /**
     * Pushes the new EMC totals to every tracked player so their transmutation table shows the same number the
     * network just used.
     */
    private void syncAllEmc() {
        var server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return;
        }

        for (var player : server.getPlayerList().getPlayers()) {
            // ProjectE only displays this value in its own transmutation table, which syncs itself when opened. Pushing
            // the full knowledge NBT to every player once per second while the network moves EMC just floods the
            // network and ProjectE's log.
            if (!(player.openContainer instanceof moze_intel.projecte.gameObjs.container.TransmutationContainer)) {
                continue;
            }

            var provider = getProvider(player.getUniqueID());
            if (provider != null) {
                provider.sync(player);
            }
        }
    }

    void invalidateKnownItems() {
        knownItemCache = null;
    }

    @Nullable
    public IKnowledgeProvider getProvider(UUID uuid) {
        return ProjectEAPI.getTransmutationProxy().getKnowledgeProviderFor(uuid);
    }

    @Nullable
    public IKnowledgeProvider getProviderFor(IActionHost host) {
        var node = host.getActionableNode();
        return node != null && node.getOwningPlayerProfileId() != null
            ? getProvider(node.getOwningPlayerProfileId())
            : null;
    }

    /**
     * The knowledge providers of every tracked player, one per source of EMC: members of a team that shares its EMC
     * all read the same pool, so only the first of them is listed. This is what keeps the pool from being counted
     * once per member when the EMC of the network is added up or split up.
     */
    public List<IKnowledgeProvider> getProviders() {
        Map<Object, IKnowledgeProvider> providers = new LinkedHashMap<>();

        for (var uuid : new ArrayList<>(trackedPlayers)) {
            var provider = getProvider(uuid);
            if (provider != null) {
                providers.putIfAbsent(emcSourceOf(uuid), provider);
            }
        }

        return new ArrayList<>(providers.values());
    }

    /** The first tracked player whose EMC pool the player shares, or {@code null}. */
    @Nullable
    private UUID trackedTeammate(UUID player) {
        if (!TeamManager.isEnabled()) {
            return null;
        }

        for (var tracked : new ArrayList<>(trackedPlayers)) {
            var team = TeamManager.teamOf(tracked);
            if (team != null && team.isSharingEmc() && team.isMember(player)) {
                return tracked;
            }
        }
        return null;
    }

    public EMCStorage getStorage() {
        return storage;
    }

    /**
     * Upstream layout: only the first active module advertises patterns, EMC tiers above one get a downgrade pattern,
     * every learned item gets one pattern, and patterns created during a crafting calculation are included as well.
     */
    public List<IPatternDetails> getPatterns(IManagedGridNode node) {
        var first = isFirstActiveModule(node);

        if (first && node.isActive()) {
            var patterns = new ArrayList<IPatternDetails>();

            for (var tier = storage.getHighestTier(); tier > 1; tier--) {
                patterns.add(new TransmutationPattern(tier));
            }

            for (var item : getKnownItems()) {
                if (ProjectEAPI.getEMCProxy().getValue(item.getReadOnlyStack()) > 0) {
                    patterns.add(new TransmutationPattern(item, 1, 0));
                }
            }

            patterns.addAll(temporaryPatterns);
            return patterns;
        }

        return List.of();
    }

    public void addTemporaryPattern(IPatternDetails pattern) {
        if (temporaryPatterns.add(pattern)) {
            updatePatterns();
        }
    }

    public void removeTemporaryPattern(IPatternDetails pattern) {
        if (temporaryPatterns.remove(pattern)) {
            updatePatterns();
        }
    }

    void updatePatterns() {
        new ArrayList<>(moduleNodes).forEach(ICraftingProvider::requestUpdate);
    }

    /**
     * Returns the EMC storage exposed by the given module node, or an empty storage if the node is not the first
     * active module on the grid (only one module advertises the aggregated EMC at a time).
     */
    public ae2.api.storage.MEStorageMonitor getStorageForModule(IManagedGridNode node) {
        return isFirstActiveModule(node) ? storage : EMPTY_STORAGE;
    }

    /**
     * True when {@code node} is the first module on the grid that is currently connected. A part recreates its grid
     * node on chunk reload, so the stale nodes that stayed in {@link #moduleNodes} must not win this lookup.
     */
    private boolean isFirstActiveModule(IManagedGridNode node) {
        if (!node.isActive()) {
            return false;
        }

        for (var mainNode : moduleNodes) {
            if (mainNode == node) {
                return true;
            }

            if (mainNode.isActive()) {
                return false;
            }
        }

        return false;
    }

    /** Whether the player owns a module on this network or shares the EMC of a team that has one. */
    public boolean isTrackingPlayer(UUID uuid) {
        return trackedPlayers.contains(uuid) || trackedTeammate(uuid) != null;
    }

    public Set<AEItemKey> getKnownItems() {
        var now = System.currentTimeMillis();

        if (knownItemCache != null && now - knownItemCacheTime < 1000) {
            return knownItemCache;
        }

        knownItemCache = new LinkedHashSet<>();
        knownItemCacheTime = now;

        // Snapshot both collections: ProjectE rewrites a player's knowledge right after login, and the grid tick may
        // run while that list is being replaced. Iterating the live views throws ConcurrentModificationException.
        for (var provider : new ArrayList<>(getProviders())) {
            for (var stack : new ArrayList<>(provider.getKnowledge())) {
                if (stack.isEmpty() || !ProjectEAPI.getEMCProxy().hasValue(stack)) {
                    continue;
                }

                var key = AEItemKey.of(stack);
                if (key != null) {
                    knownItemCache.add(key);
                }
            }
        }

        return knownItemCache;
    }

    BigInteger getEmc() {
        var emc = BigInteger.ZERO;

        for (var provider : getProviders()) {
            emc = emc.add(NoLimitsBridge.getTotal(provider));
        }

        return emc;
    }

    void syncEmc() {
        needsSync = true;
    }

    List<IManagedGridNode> getModuleNodes() {
        return moduleNodes;
    }

    private static final class EmptyStorageMonitor implements ae2.api.storage.MEStorageMonitor {

        @Override
        public void addListener(ae2.api.storage.MEStorageChangeListener listener, Object verificationToken) { }

        @Override
        public void removeListener(ae2.api.storage.MEStorageChangeListener listener) { }

        @Override
        public void getAvailableStacks(ae2.api.stacks.KeyCounter out) { }

        @Override
        public net.minecraft.util.text.ITextComponent getDescription() {
            return new net.minecraft.util.text.TextComponentString("EMC");
        }

    }

}
