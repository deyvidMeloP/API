package com.Kabum.catalog.home;

import com.Kabum.catalog.api.CatalogDtos.ProductCard;
import java.util.List;

public final class CatalogHomeDtos {
    private CatalogHomeDtos() {}

    public record Showcase(String key, String title, String selection, Integer categoryId,
                           int limit, List<ProductCard> products) {}
}
