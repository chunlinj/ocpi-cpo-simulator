package com.ocpi.cpo.entity;

/**
 * OCPI 2.2.1 TariffType enum.
 * Defines the type of tariff.
 * Requirements: 5.5.1
 */
public enum TariffType {
    /**
     * Used to describe that a Tariff is valid when ad-hoc payment is used at the Charge Point.
     */
    AD_HOC_PAYMENT,
    
    /**
     * Used to describe that a Tariff is valid when Charging Preference: CHEAP is set for the session.
     */
    PROFILE_CHEAP,
    
    /**
     * Used to describe that a Tariff is valid when Charging Preference: FAST is set for the session.
     */
    PROFILE_FAST,
    
    /**
     * Used to describe that a Tariff is valid when Charging Preference: GREEN is set for the session.
     */
    PROFILE_GREEN,
    
    /**
     * Used to describe that a Tariff is valid when using an idenitification that is valid for a specific user contract.
     */
    REGULAR
}
