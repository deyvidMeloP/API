package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "product_metadata", schema = "catalog") @Getter @NoArgsConstructor public class CatalogProductMetadata {
    @Id private Integer id;
    @OneToOne(fetch = FetchType.LAZY) @MapsId @JoinColumn(name = "id") private com.Kabum.Kabum.Entity.Product product;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "manufacturer_id") private Manufacturer manufacturer;
    @Column(nullable = false) private boolean published;
    @Column(columnDefinition = "text") private String description;
}
