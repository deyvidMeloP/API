package com.Kabum.catalog.model;

import jakarta.persistence.*;
import java.io.Serializable;
import lombok.*;

@Entity @Table(name = "category_attribute", schema = "catalog") @Getter @NoArgsConstructor public class CategoryAttribute {
    @EmbeddedId private Key id;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("categoryId") @JoinColumn(name = "category_id") private Category category;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("attributeId") @JoinColumn(name = "attribute_id") private AttributeDefinition attribute;
    @Column(name = "display_order", nullable = false) private int displayOrder;
    @Embeddable @Data @NoArgsConstructor @AllArgsConstructor public static class Key implements Serializable {
        @Column(name = "category_id") private Integer categoryId;
        @Column(name = "attribute_id") private Integer attributeId;
    }
}
