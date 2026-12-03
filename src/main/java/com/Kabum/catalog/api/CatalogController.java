package com.Kabum.catalog.api;

import com.Kabum.catalog.query.CatalogQueryService;
import java.util.List;
import org.springframework.util.*;
import org.springframework.web.bind.annotation.*;
import static com.Kabum.catalog.api.CatalogDtos.*;

@RestController @RequestMapping("/api/catalog") public class CatalogController {
    private final CatalogQueryService service;
    private final CatalogFilterParser parser;

    public CatalogController(CatalogQueryService service, CatalogFilterParser parser) {
        this.service = service;
        this.parser = parser;
    }
    @GetMapping("/categories") public List<CategoryNode> categories() {
        return service.tree();
    }
    @GetMapping("/categories/{id}") public CategoryDetail category(@PathVariable String id) {
        return service.category(parser.id(id));
    }
    @GetMapping("/products") public Page products(@RequestParam MultiValueMap < String, String> parameters) {
        return service.search(parser.parse(parameters), parser.includeFacets(parameters));
    }
    @GetMapping("/products/suggestions") public List<ProductCard> suggestions(@RequestParam MultiValueMap<String, String> parameters) {
        return service.suggestions(parser.suggestions(parameters));
    }
    @GetMapping("/products/{id}") public ProductDetail product(@PathVariable String id) {
        return service.detail(parser.id(id));
    }
    @GetMapping("/products/{id}/related") public List<ProductCard> related(@PathVariable String id, @RequestParam(defaultValue = "8") String limit) {
        int size = parser.id(limit);
        if (size> 24) throw CatalogRequestException.invalid("Limite de relacionados inválido");
        return service.related(parser.id(id), size);
    }
    @GetMapping("/categories/{id}/facets") public FacetResponse facets(@PathVariable String id, @RequestParam MultiValueMap < String, String> parameters) {
        int category = parser.id(id);
        MultiValueMap < String, String> p = new LinkedMultiValueMap<>(parameters);
        if (p.containsKey("categoryId")) throw CatalogRequestException.invalid("Categoria deve ser informada pelo caminho");
        p.set("categoryId", String.valueOf(category));
        return service.facets(parser.parse(p));
    }
}
