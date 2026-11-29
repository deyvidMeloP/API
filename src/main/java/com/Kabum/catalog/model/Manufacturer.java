package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "manufacturer", schema = "catalog") @Getter @NoArgsConstructor public class Manufacturer {
    @Id private Integer id;
    @Column(nullable = false) private String name;
    @Column(nullable = false, unique = true) private String slug;
    @Column(name = "logo_url") private String logoUrl;
    @Column(name = "secondary_logo_url") private String secondaryLogoUrl;
}
