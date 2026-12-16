package com.priyanka.recon.service.model;

public enum BreakType {
    /** Trade arrived but no settlement within the timeout. */
    MISSING_SETTLEMENT,
    /** Settlement arrived but no matching trade within the timeout. */
    ORPHAN_SETTLEMENT,
    /** Settled quantity differs from traded quantity. */
    QUANTITY_MISMATCH,
    /** Settled amount differs from quantity x price. */
    AMOUNT_MISMATCH
}
