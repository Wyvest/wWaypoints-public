package com.wwaypoints.client.screen;

/** A control's own default, restored through its normal change handler. */
interface DefaultSetting {
    boolean differsFromDefault();
    void revertToDefault();
    default boolean hasDefault() { return true; }
}
