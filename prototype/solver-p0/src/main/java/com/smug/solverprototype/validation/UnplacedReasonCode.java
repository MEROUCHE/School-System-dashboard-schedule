package com.smug.solverprototype.validation;

/**
 * Stable unplaced reason categories from docs/design.md Section 7.3.5.
 */
public enum UnplacedReasonCode {
    TEACHER_UNAVAILABLE,
    DAILY_LIMIT,
    CLASS_SLOT_SHORTAGE,
    ROOM_TYPE_UNAVAILABLE,
    LOCKED_CONFLICT,
    NO_COMMON_SLOT
}
