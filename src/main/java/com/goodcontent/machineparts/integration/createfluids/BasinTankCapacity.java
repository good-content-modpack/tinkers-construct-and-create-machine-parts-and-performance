// SPDX-License-Identifier: AGPL-3.0-or-later
package com.goodcontent.machineparts.integration.createfluids;

/** Implemented by Create tank segments at runtime; must be loadable outside the mixin package. */
public interface BasinTankCapacity {
    void manufacturing$resize(Integer capacity);
}
