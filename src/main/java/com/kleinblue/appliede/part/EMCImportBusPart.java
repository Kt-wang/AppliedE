/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.part;

import ae2.api.networking.IGrid;
import ae2.api.parts.IPartCollisionHelper;
import ae2.api.parts.IPartItem;
import ae2.api.parts.IPartModel;
import ae2.api.stacks.AEItemKey;
import ae2.core.AppEng;
import ae2.core.definitions.AEItems;
import ae2.items.parts.PartModels;
import ae2.parts.PartModel;
import ae2.parts.automation.ImportBusPart;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.key.EMCKey;
import com.kleinblue.appliede.me.key.EMCKeyType;
import com.kleinblue.appliede.me.service.KnowledgeService;
import moze_intel.projecte.api.tile.IEmcProvider;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Pulls EMC (and optionally items) from an adjacent ProjectE EMC provider into the network.
 */
public final class EMCImportBusPart extends ImportBusPart {

    private static final ResourceLocation MODEL_BASE = AppliedE.id("part/emc_import_bus");

    @PartModels private static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE,
        AppEng.makeId("part/import_bus_off")
    );

    @PartModels private static final IPartModel MODELS_ON = new PartModel(MODEL_BASE,
        AppEng.makeId("part/import_bus_on")
    );

    @PartModels private static final IPartModel MODELS_HAS_CHANNEL = new PartModel(MODEL_BASE,
        AppEng.makeId("part/import_bus_has_channel")
    );

    public EMCImportBusPart(IPartItem<?> partItem) {
        super(partItem);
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

        var remaining = getOperationsPerTick();
        var didWork = false;

        if (adjacent instanceof IEmcProvider provider && wantsEmc()) {
            var emcPerOperation = EMCKeyType.TYPE.getAmountPerOperation();
            var available = Math.min((long) remaining * emcPerOperation, provider.getStoredEmc());

            if (available > 0) {
                var extracted = provider.provideEMC(side.getOpposite(), available);
                if (extracted > 0) {
                    storage.insert(EMCKey.BASE, extracted, ae2.api.config.Actionable.MODULATE, source);
                    remaining -= (int) Math.max(1, extracted / emcPerOperation);
                    didWork = true;
                }
            }
        }

        var handler = adjacent.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side.getOpposite());
        if (handler != null && remaining > 0) {
            didWork |= importItems(handler, storage, remaining);
        }

        return didWork;
    }

    private boolean importItems(IItemHandler handler, com.kleinblue.appliede.me.service.EMCStorage storage, int budget
    ) {
        var mayLearn = getUpgrades().isInstalled(AppliedE.learningCard);
        var didWork = false;

        for (var slot = 0; slot < handler.getSlots() && budget > 0; slot++) {
            var stack = handler.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }

            var key = AEItemKey.of(stack);
            if (key == null || !allows(key)) {
                continue;
            }

            var available = handler.extractItem(slot, Math.min(budget, stack.getCount()), true).getCount();
            if (available <= 0) {
                continue;
            }

            var inserted = storage.insertItem(key, available, ae2.api.config.Actionable.MODULATE, source, mayLearn);
            if (inserted > 0) {
                handler.extractItem(slot, (int) inserted, false);
                budget -= (int) inserted;
                didWork = true;
            }
        }

        return didWork;
    }

    private boolean wantsEmc() {
        var filter = getFilter();
        if (filter.isEmpty()) {
            return true;
        }
        return (filter.isListed(EMCKey.BASE) || configHasEmcMarker()) !=
            getUpgrades().isInstalled(AEItems.INVERTER_CARD.asItem());
    }

    private boolean configHasEmcMarker() {
        for (var key : getConfig().keySet()) {
            if (key instanceof AEItemKey item && item.getItem() == AppliedE.dummyEmcItem) {
                return true;
            }
        }
        return false;
    }

    private boolean allows(AEItemKey key) {
        var filter = getFilter();
        if (filter.isEmpty()) {
            return true;
        }
        return filter.isListed(key) != getUpgrades().isInstalled(AEItems.INVERTER_CARD.asItem());
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        bch.addBox(6, 6, 11, 10, 10, 13);
        bch.addBox(5, 5, 13, 11, 11, 14);
        bch.addBox(4, 4, 14, 12, 12, 16);
    }

    @Override
    public IPartModel getStaticModels() {
        return isActive() ? MODELS_HAS_CHANNEL : isPowered() ? MODELS_ON : MODELS_OFF;
    }

}
