package com.Kabum.Kabum.Controller;

import com.Kabum.Kabum.Service.ProductVisitService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProductVisitController {
    private final ProductVisitService productVisitService;

    public ProductVisitController(ProductVisitService productVisitService) {
        this.productVisitService = productVisitService;
    }

    @PostMapping("/api/products/{id}/visits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registerProductVisit(@PathVariable("id") int id) {
        productVisitService.registerProductVisit(id);
    }
}
