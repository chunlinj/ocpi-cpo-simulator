package com.ocpi.cpo.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * OCPI Credentials object.
 * Requirements: 1.1
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Credentials {
    
    /**
     * The token for the other party to authenticate in requests to this party's endpoints.
     */
    private String token;
    
    /**
     * URL to the versions endpoint of this party.
     */
    private String url;
    
    /**
     * List of roles this party provides.
     */
    private List<CredentialsRole> roles;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CredentialsRole {
        private String role;
        
        @JsonProperty("business_details")
        private BusinessDetails businessDetails;
        
        @JsonProperty("party_id")
        private String partyId;
        
        @JsonProperty("country_code")
        private String countryCode;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BusinessDetails {
        private String name;
        private String website;
        private Image logo;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Image {
        private String url;
        private String thumbnail;
        private String category;
        private String type;
        private Integer width;
        private Integer height;
    }
}
