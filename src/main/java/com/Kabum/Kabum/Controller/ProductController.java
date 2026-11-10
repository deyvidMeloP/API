package com.Kabum.Kabum.Controller;


import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import com.Kabum.Kabum.Service.ProductService;

import com.Kabum.Kabum.Entity.Product;
import com.Kabum.Kabum.Entity.Images;
import com.Kabum.Kabum.Entity.Brands;
import com.Kabum.Kabum.Entity.Departments;
import com.Kabum.Kabum.Entity.Section;
import com.Kabum.Kabum.Entity.Subsection;
import com.Kabum.Kabum.Entity.Categories;
import com.Kabum.Kabum.Entity.ProductCategory;

import java.util.List;

/*netstat -ano | findstr :8080*/
@RestController
@CrossOrigin(origins = "*") 
public class ProductController {

	@Autowired
	private ProductService productService;
	 	
    @GetMapping("/api/products")
    public List<Product> getAllProducts() {
        return productService.getAllProducts();
    }
    
    @GetMapping("/api/images")
    public List<Images> getAllImages(){
    	return productService.getAllImages();
    }
    
    @GetMapping("/api/brands")
    public List<Brands> getAllBrands(){
    	
    	return productService.getAllBrands();
    }
    
    @GetMapping("/api/departments")
    public List<Departments> getAllDepartments(){
    	return productService.getAllDepartments();
    }
    
    @GetMapping("/api/section")
    public List<Section> getAllSection(){
    	return productService.getAllSection();
    }
    
    @GetMapping("/api/subsection")
    public List<Subsection> getAllSubsection(){
    	return productService.getAllSubsection();
    }
    
    @GetMapping("/api/categories")
    public List<Categories> getAllCategories(){
    	return productService.getAllCategories();
    }
    
    @GetMapping("/api/productCategory")
    public List<ProductCategory> getAllProductCategory(){
    	return productService.getAllProductCategory();
    }
    
    @PostMapping("/api/products/{id}/visits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registerProductVisit(@PathVariable("id") int id) {
        productService.registerProductVisit(id);
    }
}




/*Host
ep-plain-sea-ayqiq8w9.c-5.us-east-2.aws.neon.tech
Database
neondb
Role
neondb_owner
Password
************
Pooler host
ep-plain-sea-ayqiq8w9-pooler.c-5.us-east-2.aws.neon.tech*/
