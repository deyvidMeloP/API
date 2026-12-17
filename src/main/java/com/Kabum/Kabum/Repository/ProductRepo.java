package com.Kabum.Kabum.Repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import com.Kabum.Kabum.Entity.Product;


public interface ProductRepo extends JpaRepository<Product, Integer>{

    @Query(value = "SELECT catalog.increment_product_visits(:id)", nativeQuery = true)
    int incrementVisits(@Param("id") int id);
	 
}
