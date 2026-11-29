package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "unit", schema = "catalog") @Getter @NoArgsConstructor public class MeasurementUnit {
    @Id private Integer id;
    @Column(nullable = false, unique = true) private String code;
    @Column(nullable = false) private String symbol;
    @Column(nullable = false) private String quantity;
}
