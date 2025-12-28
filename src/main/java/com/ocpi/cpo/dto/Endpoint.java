package com.ocpi.cpo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OCPI Module Endpoint information.
 * Requirements: 2.2
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Endpoint {
    private String identifier;
    private String role;
    private String url;
}
