package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

/**
 * OCPI 2.2.1 LocationReferences object.
 * References to location objects for authorization.
 * Requirements: 7.3
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LocationReferences {

    /**
     * Location ID.
     */
    @JsonProperty("location_id")
    private String locationId;

    /**
     * List of EVSE UIDs at the location.
     */
    @JsonProperty("evse_uids")
    private List<String> evseUids;
}
