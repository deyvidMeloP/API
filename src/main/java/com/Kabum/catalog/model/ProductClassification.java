package com.Kabum.catalog.model;

import jakarta.persistence.*;
import java.io.Serializable;
import lombok.*;

@Entity @Table(name = "product_category", schema = "catalog") @Getter @NoArgsConstructor public class ProductClassification {
    @EmbeddedId private Key id;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("productId") @JoinColumn(name = "product_id") private com.Kabum.Kabum.Entity.Product product;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("categoryId") @JoinColumn(name = "category_id") private Category category;
    @Column(name = "is_primary", nullable = false) private boolean primaryClassification;
    @Embeddable @Data @NoArgsConstructor @AllArgsConstructor public static class Key implements Serializable {
        @Column(name = "product_id") private Integer productId;
        @Column(name = "category_id") private Integer categoryId;
    }
}
