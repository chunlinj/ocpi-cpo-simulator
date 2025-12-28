package com.ocpi.cpo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OCPI Version information.
 * Requirements: 2.1
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Version {
    private String version;
    private String url;
}
