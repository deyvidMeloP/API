package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "attribute_definition", schema = "catalog") @Getter @NoArgsConstructor public class AttributeDefinition {
    @Id private Integer id;
    @Column(nullable = false, unique = true) private String code;
    @Column(nullable = false) private String name;
    @Column(name = "value_type", nullable = false) private String valueType;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "unit_id") private MeasurementUnit unit;
    @Column(nullable = false) private boolean multivalued;
    @Column(name = "numeric_scale") private Integer numericScale;
    @Column(name = "minimum_value") private java.math.BigDecimal minimumValue;
    @Column(name = "maximum_value") private java.math.BigDecimal maximumValue;
    @Column(nullable = false) private boolean filterable;
    @Column(nullable = false) private boolean active;
}
