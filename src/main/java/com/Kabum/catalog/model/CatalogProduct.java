package com.Kabum.catalog.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Table(name = "product", schema = "catalog")
@Getter
@NoArgsConstructor
@Immutable
public class CatalogProduct {
    @Id private Integer id;
    @Column(columnDefinition = "text") private String name;
    @Column(columnDefinition = "text") private String sku;
    @Column(nullable = false, columnDefinition = "text") private String slug;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "manufacturer_id") private Manufacturer manufacturer;
    @Column(columnDefinition = "text") private String description;
    @Column(name = "base_price", precision = 18, scale = 6) private BigDecimal basePrice;
    @Column(name = "discount_percent", precision = 9, scale = 6) private BigDecimal discountPercent;
    @Column(name = "advertised_price", precision = 18, scale = 2, insertable = false, updatable = false) private BigDecimal advertisedPrice;
    @Column(name = "stock_quantity") private Integer stockQuantity;
    @Column(nullable = false) private boolean published;
    @Column(nullable = false) private long visits;
}
