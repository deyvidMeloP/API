package com.Kabum.Kabum.Entity;

import jakarta.persistence.Entity;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;



@Entity
@Immutable
@Data
@Table(name = "product")
@NoArgsConstructor
@AllArgsConstructor

public class Product {

	@Id
	@Column(name = "id_product")
	private int id_Product;
	
	@Column(name = "name_product")
    private String name_Product;

    @Column(name = "price")
    private BigDecimal price;

    @Column(name = "stock_quantity")
    private Integer stock_Quantity;
    
    @Column(name = "discount")
    private BigDecimal discount;
    
    @Column(name = "maker")
    private String maker;
    
    @Column(name = "delivery")
    private String delivery;
    
    @Column(name = "imageUrl")
    private String imageUrl;
    
    @Column(name = "visits_product")
    private Long visits = 0L;
    
    @Column(name = "sc_id")
    private Integer scId;
    
    @Column(name = "sbc_id")
    private Integer sbcId;
    
    
    public int getIdProduct() {
    	return id_Product;
    }
    
    public String getName_Product() {
        return name_Product;
    }
    
    public BigDecimal getPrice() {
        return price;
    }
    
    public Integer getStock_Quantity() {
        return stock_Quantity;
    }

    public BigDecimal getDiscount() {
        return discount;
    }
    
    public String getMaker() {
        return maker;
    }
    
    public String getDelivery() {
        return delivery;
    }
    
    public String getImageUrl() {
        return imageUrl;
    }
    
    public long getVisits() {
        return visits == null ? 0 : visits;
    }
    
    public Integer getScId() {
    	return scId;
    }
    
    public Integer getSbcId() {
    	return sbcId;
    }
}
