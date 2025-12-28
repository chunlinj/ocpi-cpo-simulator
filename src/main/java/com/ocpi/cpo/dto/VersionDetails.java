package com.ocpi.cpo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * OCPI Version details with module endpoints.
 * Requirements: 2.2
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VersionDetails {
    private String version;
    private List<Endpoint> endpoints;
}
