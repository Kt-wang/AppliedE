/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.integration;

import ae2.api.AECapabilities;
import ae2.api.parts.RegisterPartCapabilitiesEvent;
import ae2.helpers.externalstorage.GenericStackItemStorage;
import com.kleinblue.appliede.part.EMCInterfacePart;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.CapabilityItemHandler;

/**
 * Exposes the two capabilities the upstream interface block entity registers through NeoForge: the EMC-backed ME
 * storage (which turns whatever is inserted into EMC) and a plain item handler over its stock-keeping buffer.
 * <p>
 * AE2 posts {@link RegisterPartCapabilitiesEvent} on the Forge event bus before a cable part can be looked up by
 * capability, which is the 1.12.2 equivalent of {@code event.register(AECapabilities.ME_STORAGE, ..., Part.class)}.
 */
public final class PartCapabilityHandler {

    @SubscribeEvent
    public void registerPartCapabilities(RegisterPartCapabilitiesEvent event) {
        event.register(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
            (part, side) -> new GenericStackItemStorage(part.getInterfaceLogic().getStorage()), EMCInterfacePart.class
        );

        event.register(AECapabilities.ME_STORAGE, (part, side) -> part.getInterfaceLogic().getInventory(),
            EMCInterfacePart.class
        );
    }

}
