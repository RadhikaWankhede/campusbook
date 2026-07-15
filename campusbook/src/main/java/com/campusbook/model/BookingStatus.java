package com.campusbook.model;

/**
 * Derived, read-only view of a booking, computed from the two approval fields.
 * Never persisted - it exists so clients don't have to re-implement the rules.
 */
public enum BookingStatus {
    AWAITING_MENTOR,
    AWAITING_ADMIN,
    CONFIRMED,
    REJECTED,
    CANCELLED
}
