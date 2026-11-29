package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "attribute_option", schema = "catalog") @Getter @NoArgsConstructor public class AttributeOption {
    @Id private Integer id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "attribute_id", nullable = false) private AttributeDefinition attribute;
    @Column(nullable = false) private String code;
    @Column(nullable = false) private String label;
    @Column(name = "display_order", nullable = false) private int displayOrder;
    @Column(nullable = false) private boolean active;
}
