/*
 * Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.misc;

import ae2.api.networking.security.IActionHost;
import ae2.api.storage.ITerminalHost;

/**
 * Host of the transmutation terminal, carrying the "shift means transmute instead of store" toggle.
 */
public interface TransmutationTerminalHost extends ITerminalHost, IActionHost {

    boolean getShiftToTransmute();

    void setShiftToTransmute(boolean shift);

}
