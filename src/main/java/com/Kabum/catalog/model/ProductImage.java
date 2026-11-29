package com.Kabum.catalog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name = "product_image", schema = "catalog") @Getter @NoArgsConstructor public class ProductImage {
    @Id private Integer id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_id", nullable = false) private com.Kabum.Kabum.Entity.Product product;
    @Column(nullable = false) private String url;
    @Column(name = "display_order", nullable = false) private int displayOrder;
}
