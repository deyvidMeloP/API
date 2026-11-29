package com.Kabum.catalog.model;

import jakarta.persistence.*;
import java.io.Serializable;
import lombok.*;

@Entity @Table(name = "product_attribute_enum", schema = "catalog") @Getter @NoArgsConstructor public class ProductEnumValue {
    @EmbeddedId private Key id;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("productId") @JoinColumn(name = "product_id") private com.Kabum.Kabum.Entity.Product product;
    @ManyToOne(fetch = FetchType.LAZY) @MapsId("attributeId") @JoinColumn(name = "attribute_id") private AttributeDefinition attribute;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumns( {
        @JoinColumn(name = "attribute_id", referencedColumnName = "attribute_id", insertable = false, updatable = false), @JoinColumn(name = "option_id", referencedColumnName = "id", insertable = false, updatable = false)
    }) private AttributeOption option;
    @Embeddable @Data @NoArgsConstructor @AllArgsConstructor public static class Key implements Serializable {
        @Column(name = "product_id") private Integer productId;
        @Column(name = "attribute_id") private Integer attributeId;
        @Column(name = "option_id") private Integer optionId;
    }
}
