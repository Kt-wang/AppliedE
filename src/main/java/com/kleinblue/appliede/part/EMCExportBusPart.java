/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.part;

import ae2.api.config.Actionable;
import ae2.api.config.SchedulingMode;
import ae2.api.config.Settings;
import ae2.api.networking.IGrid;
import ae2.api.parts.IPartCollisionHelper;
import ae2.api.parts.IPartItem;
import ae2.api.parts.IPartModel;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKeyType;
import ae2.api.util.IConfigManagerBuilder;
import ae2.container.GuiIds;
import ae2.core.AppEng;
import ae2.core.settings.TickRates;
import ae2.items.parts.PartModels;
import ae2.parts.PartModel;
import ae2.parts.automation.IOBusPart;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.key.EMCKey;
import com.kleinblue.appliede.me.key.EMCKeyType;
import com.kleinblue.appliede.me.service.EMCStorage;
import com.kleinblue.appliede.me.service.KnowledgeService;
import moze_intel.projecte.api.tile.IEmcAcceptor;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Set;

/**
 * Pushes EMC (and optionally items) from the network into an adjacent ProjectE EMC acceptor or item inventory.
 */
public final class EMCExportBusPart extends IOBusPart {

    private static final ResourceLocation MODEL_BASE = AppliedE.id("part/emc_export_bus");

    @PartModels private static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE,
        AppEng.makeId("part/export_bus_off")
    );

    @PartModels private static final IPartModel MODELS_ON = new PartModel(MODEL_BASE,
        AppEng.makeId("part/export_bus_on")
    );

    @PartModels private static final IPartModel MODELS_HAS_CHANNEL = new PartModel(MODEL_BASE,
        AppEng.makeId("part/export_bus_has_channel")
    );

    private int nextSlot;

    public EMCExportBusPart(IPartItem<?> partItem) {
        super(TickRates.ExportBus, Set.of(AEKeyType.items(), EMCKeyType.TYPE), partItem);
    }

    @Override
    public void readFromNBT(net.minecraft.nbt.NBTTagCompound extra) {
        super.readFromNBT(extra);
        nextSlot = extra.getInteger("nextSlot");
    }

    @Override
    public void writeToNBT(net.minecraft.nbt.NBTTagCompound extra) {
        super.writeToNBT(extra);
        extra.setInteger("nextSlot", nextSlot);
    }

    @Override
    protected void registerSettings(IConfigManagerBuilder builder) {
        super.registerSettings(builder);
        builder.registerSetting(Settings.SCHEDULING_MODE, SchedulingMode.DEFAULT);
    }

    @Override
    protected GuiIds.GuiKey getGuiKey() {
        return GuiIds.GuiKey.EXPORT_BUS;
    }

    @Override
    protected boolean doBusWork(IGrid grid) {
        var knowledge = grid.getService(KnowledgeService.class);
        if (knowledge == null) {
            return false;
        }

        var storage = knowledge.getStorage();
        var side = getSide();
        if (side == null) {
            return false;
        }

        var adjacent = getLevel().getTileEntity(getHost().getTileEntity().getPos().offset(side));
        if (adjacent == null) {
            return false;
        }

        var acceptor = adjacent instanceof IEmcAcceptor emcAcceptor ? emcAcceptor : null;
        var handler = adjacent.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side.getOpposite());

        var schedulingMode = getConfigManager().getSetting(Settings.SCHEDULING_MODE);
        var remaining = getOperationsPerTick();
        var slots = availableSlots();
        var didWork = false;

        var slot = 0;
        for (; slot < slots && remaining > 0; slot++) {
            var startingSlot = resolveSlot(schedulingMode, slot, slots);
            var what = getConfig().getKey(startingSlot);
            if (what == null) {
                continue;
            }

            // The EMC marker item stands in for "this bus moves EMC".
            if (what instanceof AEItemKey marker && marker.getItem() == AppliedE.dummyEmcItem) {
                what = EMCKey.BASE;
            }

            if (what instanceof EMCKey emc && acceptor != null && emc.getTier() == 1) {
                var requested = (long) remaining * EMCKeyType.TYPE.getAmountPerOperation();
                var room = Math.min(requested, Math.max(0L, acceptor.getMaximumEmc() - acceptor.getStoredEmc()));
                if (room <= 0) {
                    continue;
                }

                var extracted = storage.extract(EMCKey.BASE, room, Actionable.MODULATE, source);
                if (extracted > 0) {
                    var accepted = acceptor.acceptEMC(side.getOpposite(), extracted);
                    if (accepted < extracted) {
                        storage.insert(EMCKey.BASE, extracted - accepted, Actionable.MODULATE, source);
                    }
                    remaining -= (int) Math.max(1, accepted / EMCKeyType.TYPE.getAmountPerOperation());
                    didWork = true;
                }
            } else if (what instanceof AEItemKey item && handler != null) {
                // One configured slot moves up to the whole per-tick budget in a single stack, which is what lets the
                // speed card raise throughput instead of being capped by the number of configured slots.
                var moved = exportItem(storage, handler, item, remaining);
                if (moved > 0) {
                    remaining -= moved;
                    didWork = true;
                }
            }
        }

        if (remaining < getOperationsPerTick()) {
            if (schedulingMode == SchedulingMode.ROUNDROBIN && slots > 0) {
                nextSlot = (nextSlot + slot) % slots;
            }
            didWork = true;
        }

        return didWork;
    }

    private int resolveSlot(SchedulingMode schedulingMode, int offset, int slots) {
        if (schedulingMode == SchedulingMode.RANDOM) {
            return getLevel().rand.nextInt(slots);
        }
        if (schedulingMode == SchedulingMode.ROUNDROBIN) {
            return (nextSlot + offset) % slots;
        }
        return offset;
    }

    private int exportItem(EMCStorage storage, IItemHandler handler, AEItemKey item, int budget) {
        var stack = item.getReadOnlyStack();
        if (stack.isEmpty()) {
            return 0;
        }

        var prototype = stack.copy();
        prototype.setCount(budget);
        var leftover = ItemHandlerHelper.insertItemStacked(handler, prototype, true).getCount();
        var accepted = budget - leftover;
        if (accepted <= 0) {
            return 0;
        }

        var extracted = storage.extractItem(item, accepted, Actionable.MODULATE, source);
        if (extracted <= 0) {
            return 0;
        }

        prototype.setCount((int) extracted);
        var rejected = ItemHandlerHelper.insertItemStacked(handler, prototype, false);
        if (!rejected.isEmpty()) {
            storage.insertItem(item, rejected.getCount(), Actionable.MODULATE, source, false);
        }

        return (int) (extracted - rejected.getCount());
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        bch.addBox(4, 4, 12, 12, 12, 14);
        bch.addBox(5, 5, 14, 11, 11, 15);
        bch.addBox(6, 6, 15, 10, 10, 16);
        bch.addBox(6, 6, 11, 10, 10, 12);
    }

    @Override
    public IPartModel getStaticModels() {
        return isActive() ? MODELS_HAS_CHANNEL : isPowered() ? MODELS_ON : MODELS_OFF;
    }

}
