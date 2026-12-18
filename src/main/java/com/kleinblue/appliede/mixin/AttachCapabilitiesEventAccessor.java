/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.AttachCapabilitiesEvent;

import java.util.Map;

/**
 * The capabilities an {@link AttachCapabilitiesEvent} has collected so far.
 */
@Mixin(AttachCapabilitiesEvent.class)
public interface AttachCapabilitiesEventAccessor {

    @Accessor("caps")
    Map<ResourceLocation, ICapabilityProvider> appliede$caps();

}
