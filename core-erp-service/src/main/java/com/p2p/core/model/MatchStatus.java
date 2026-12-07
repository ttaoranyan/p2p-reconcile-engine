package com.p2p.core.model;

/**
 * Outcome of a 3-way invoice reconciliation.
 *
 * <ul>
 *   <li>{@code AUTO_APPROVED}   - all tolerances met, no anomalies; invoice can be paid</li>
 *   <li>{@code PARTIAL_HOLD}    - minor variance beyond tolerance; held for human review</li>
 *   <li>{@code EXCEPTION_FLAGGED} - major variance or surcharge; routed to AI sidecar for audit brief</li>
 * </ul>
 */
public enum MatchStatus {
    AUTO_APPROVED,
    PARTIAL_HOLD,
    EXCEPTION_FLAGGED
}
