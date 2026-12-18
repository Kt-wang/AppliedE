/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.part;

import ae2.api.config.Actionable;
import ae2.api.crafting.IPatternDetails;
import ae2.api.networking.GridFlags;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IGridNodeListener;
import ae2.api.networking.crafting.ICraftingProvider;
import ae2.api.networking.security.IActionSource;
import ae2.api.networking.ticking.IGridTickable;
import ae2.api.networking.ticking.TickRateModulation;
import ae2.api.networking.ticking.TickingRequest;
import ae2.api.parts.IPartCollisionHelper;
import ae2.api.parts.IPartItem;
import ae2.api.parts.IPartModel;
import ae2.api.stacks.AEKey;
import ae2.api.stacks.KeyCounter;
import ae2.api.storage.IStorageMounts;
import ae2.api.storage.IStorageProvider;
import ae2.container.GuiIds;
import ae2.core.gui.locator.GuiHostLocators;
import ae2.core.network.serverbound.SwitchGuisPacket;
import ae2.helpers.IPriorityHost;
import ae2.items.parts.PartModels;
import ae2.parts.AEBasePart;
import ae2.parts.PartModel;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.AppliedEConfig;
import com.kleinblue.appliede.me.crafting.TransmutationPattern;
import com.kleinblue.appliede.me.service.KnowledgeService;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Exposes the EMC of every player owning an EMC module on the grid as a grid-wide storage, and offers one
 * "EMC to item" pattern per learned item so the crafting engine can cover missing ingredients.
 */
public final class EMCModulePart extends AEBasePart implements IStorageProvider, ICraftingProvider, IGridTickable, IPriorityHost {

    @PartModels private static final IPartModel MODEL = new PartModel(AppliedE.id("part/emc_module"));

    private final Object2LongMap<AEKey> pendingOutputs = new Object2LongOpenHashMap<>();

    private int priority;

    public EMCModulePart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode()
            .setFlags(GridFlags.REQUIRE_CHANNEL)
            .addService(IStorageProvider.class, this)
            .addService(ICraftingProvider.class, this)
            .addService(IGridTickable.class, this)
            .setIdlePowerUsage(AppliedEConfig.moduleEnergyUsage);
    }

    @Override
    public void writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setInteger("priority", this.priority);
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.priority = data.getInteger("priority");
    }

    @Override
    protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        IStorageProvider.requestUpdate(getMainNode());
        ICraftingProvider.requestUpdate(getMainNode());
    }

    @Override
    public void mountInventories(IStorageMounts mounts) {
        var grid = getMainNode().getGrid();

        if (grid != null) {
            var knowledge = grid.getService(KnowledgeService.class);

            if (knowledge != null) {
                mounts.mount(knowledge.getStorageForModule(getMainNode()));
            }
        }
    }

    @Override
    public List<? extends IPatternDetails> getAvailablePatterns() {
        var grid = getMainNode().getGrid();
        return grid != null ? grid.getService(KnowledgeService.class).getPatterns(getMainNode()) : List.of();
    }

    @Override
    public int getPatternPriority() {
        return priority;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder, int multiplier) {
        if (!getMainNode().isActive() || !(patternDetails instanceof TransmutationPattern pattern)) {
            return false;
        }

        var output = pattern.getPrimaryOutput();
        var what = output.what();
        pendingOutputs.put(what, pendingOutputs.getLong(what) + output.amount() * multiplier);
        getMainNode().ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
        return true;
    }

    @Override
    public boolean isBusy() {
        // Upstream never blocks on its own pending output queue: the CPU has already accounted for the push, so
        // reporting busy here would throttle the module to one pattern per tick regardless of parallelism.
        return false;
    }

    /**
     * EMC patterns are produced instantly and cost only EMC, so there is nothing to wait for between pushes. Letting
     * the CPU merge an entire parallel batch into one {@code pushPattern} call is what makes a 96 unit CPU actually
     * consume all 96 units per tick instead of being limited by tick rate.
     */
    @Override
    public boolean canMergePatternPush(IPatternDetails patternDetails) {
        return patternDetails instanceof TransmutationPattern;
    }

    @Override
    public int getMaxPatternPushMultiplier(IPatternDetails patternDetails, int maxMultiplier) {
        return patternDetails instanceof TransmutationPattern ? maxMultiplier : 0;
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 1, pendingOutputs.isEmpty());
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        // Learning and spending EMC happen in ProjectE's transmutation table, not through this part, so poll the
        // knowledge service here. Terminals only see new items or EMC totals after the service tells the grid.
        var knowledge = node.grid().getService(KnowledgeService.class);
        if (knowledge != null) {
            knowledge.onServerStartTick();
        }

        if (pendingOutputs.isEmpty()) {
            return TickRateModulation.SAME;
        }

        var storage = node.grid().getStorageService().getInventory();
        var source = IActionSource.ofMachine(this);

        for (var entry : new Object2LongOpenHashMap<>(pendingOutputs).object2LongEntrySet()) {
            var what = entry.getKey();
            var amount = entry.getLongValue();
            var inserted = storage.insert(what, amount, Actionable.MODULATE, source);

            if (inserted >= amount) {
                pendingOutputs.removeLong(what);
            } else if (inserted > 0) {
                pendingOutputs.put(what, amount - inserted);
            }
        }

        return pendingOutputs.isEmpty() ? TickRateModulation.SLEEP : TickRateModulation.URGENT;
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        bch.addBox(3, 3, 12, 13, 13, 16);
        bch.addBox(5, 5, 11, 11, 11, 12);
    }

    @Override
    public IPartModel getStaticModels() {
        return MODEL;
    }

    /**
     * Upstream opens {@code PriorityMenu} here, which is the only GUI this part has: it lets the player set the
     * priority this module advertises its patterns and storage with. AE2's sub-GUI is the 1.12.2 equivalent of that
     * menu, and it resolves the host through the locator, so the part only has to implement {@link IPriorityHost}.
     */
    @Override
    public boolean onUseWithoutItem(EntityPlayer player, Vec3d pos) {
        if (!player.world.isRemote) {
            SwitchGuisPacket.openSubGui(player, GuiHostLocators.forPart(this), GuiIds.GuiKey.PRIORITY);
        }

        return true;
    }

    @Override
    public ItemStack getMainContainerIcon() {
        return new ItemStack(AppliedE.emcModule);
    }

    @Override
    public void returnToMainContainer(net.minecraft.entity.player.EntityPlayer player, ae2.container.ISubGui subGui) {
        player.closeScreen();
    }

    @Override
    public int getPriority() {
        return this.priority;
    }

    @Override
    public void setPriority(int newPriority) {
        this.priority = newPriority;
        getHost().markForSave();
        IStorageProvider.requestUpdate(getMainNode());
        ICraftingProvider.requestUpdate(getMainNode());
    }

}
