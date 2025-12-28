package com.ocpi.cpo.entity;

/**
 * OCPI 2.2.1 TariffDimensionType enum.
 * Defines the type of price component.
 * Requirements: 5.5.1
 */
public enum TariffDimensionType {
    /**
     * Defined in kWh, step_size multiplier: 1 Wh
     */
    ENERGY,
    
    /**
     * Flat fee without unit for step_size
     */
    FLAT,
    
    /**
     * Time not charging: defined in hours, step_size multiplier: 1 second
     */
    PARKING_TIME,
    
    /**
     * Time charging: defined in hours, step_size multiplier: 1 second
     */
    TIME
}
