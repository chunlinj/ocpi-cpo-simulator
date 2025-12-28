package com.ocpi.cpo.entity;

import lombok.*;

import java.io.Serializable;

/**
 * Composite primary key for Connector entity.
 * Consists of connector id and evse uid.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ConnectorId implements Serializable {
    
    private String id;
    private String evseUid;
}
