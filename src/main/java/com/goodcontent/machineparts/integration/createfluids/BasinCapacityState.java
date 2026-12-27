package com.goodcontent.machineparts.integration.createfluids;

/** Keep excess drainable when a rating disappears: Forge fill would truncate an overfull tank. */
public final class BasinCapacityState {
    private final int nativeCapacity;
    private Integer rating;

    public BasinCapacityState(int nativeCapacity) {
        this.nativeCapacity = nativeCapacity;
    }

    public void setRatedCapacity(Integer rating) { this.rating = rating; }
    public int capacity(int stored) { return Math.max(rating == null ? nativeCapacity : rating, stored); }
    public boolean settled(int stored) { return rating == null && stored <= nativeCapacity; }
}
