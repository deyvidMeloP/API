package com.Kabum.catalog.home;

import com.Kabum.catalog.api.CatalogDtos.Manufacturer;
import com.Kabum.catalog.query.CatalogQueryRepository;
import java.util.List;
import org.springframework.transaction.annotation.*;
import static com.Kabum.catalog.api.CatalogRequestException.missing;
import static com.Kabum.catalog.home.CatalogHomeDtos.*;

@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class CatalogHomeService {
    private final CatalogHomeRepository home;
    private final CatalogQueryRepository products;

    public CatalogHomeService(CatalogHomeRepository home, CatalogQueryRepository products) {
        this.home = home;
        this.products = products;
    }

    public Showcase showcase(String key, Integer category, int limit) {
        if (category != null && !products.categoryExists(category)) throw missing();
        return home.showcase(key, category, limit);
    }

    public List<Manufacturer> manufacturers(int limit) {
        return home.manufacturers(limit);
    }
}
