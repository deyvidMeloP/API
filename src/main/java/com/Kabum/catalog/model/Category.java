package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "category", schema = "catalog") @Getter @NoArgsConstructor public class Category {
    @Id private Integer id;
    @Column(nullable = false) private String name;
    @Column(nullable = false, unique = true) private String slug;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "parent_id") private Category parent;
    @Column(name = "display_order", nullable = false) private int displayOrder;
    @Column(name = "image_url") private String imageUrl;
    @Column(nullable = false) private boolean active;
}
