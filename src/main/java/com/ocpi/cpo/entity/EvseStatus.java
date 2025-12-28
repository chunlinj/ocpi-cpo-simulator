package com.ocpi.cpo.entity;

/**
 * OCPI 2.2.1 EVSE Status values.
 * Represents the current status of an Electric Vehicle Supply Equipment.
 */
public enum EvseStatus {
    AVAILABLE,
    BLOCKED,
    CHARGING,
    INOPERATIVE,
    OUTOFORDER,
    PLANNED,
    REMOVED,
    RESERVED,
    UNKNOWN
}
