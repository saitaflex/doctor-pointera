package com.doctorpointera.model;

/**
 * Appointment life-cycle:
 * PENDING -> CONFIRMED -> COMPLETED, and PENDING/CONFIRMED -> CANCELLED.
 */
public enum AppointmentStatus {
    PENDING, CONFIRMED, COMPLETED, CANCELLED;

    public boolean canMoveTo(AppointmentStatus next) {
        return switch (this) {
            case PENDING -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    public boolean isActive() {
        return this == PENDING || this == CONFIRMED;
    }
}
