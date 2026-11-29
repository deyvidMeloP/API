package com.Kabum.catalog.model;

import jakarta.persistence.*;
import java.io.Serializable;
import lombok.*;

@Entity @Table(name = "product_attribute_number", schema = "catalog") @Getter @NoArgsConstructor public class ProductNumberValue {
    @EmbeddedId private Key id;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("productId") @JoinColumn(name = "product_id") private com.Kabum.Kabum.Entity.Product product;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("attributeId") @JoinColumn(name = "attribute_id") private AttributeDefinition attribute;
    @Column(nullable = false) private java.math.BigDecimal value;
    @Embeddable @Data @NoArgsConstructor @AllArgsConstructor public static class Key implements Serializable {
        @Column(name = "product_id") private Integer productId;
        @Column(name = "attribute_id") private Integer attributeId;
    }
}
