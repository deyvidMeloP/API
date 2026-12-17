package com.Kabum.Kabum.Service;

import com.Kabum.Kabum.Repository.ProductVisitRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductVisitService {
    private final ProductVisitRepository productRepo;

    public ProductVisitService(ProductVisitRepository productRepo) {
        this.productRepo = productRepo;
    }

    @Transactional
    public void registerProductVisit(int id) {
        if (productRepo.incrementVisits(id) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        }
    }
}
