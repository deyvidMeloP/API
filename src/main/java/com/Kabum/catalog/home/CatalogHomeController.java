package com.Kabum.catalog.home;

import com.Kabum.catalog.api.*;
import com.Kabum.catalog.api.CatalogDtos.Manufacturer;
import java.util.*;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import static com.Kabum.catalog.api.CatalogRequestException.invalid;
import static com.Kabum.catalog.home.CatalogHomeDtos.*;

@RestController
@RequestMapping("/api/catalog")
public class CatalogHomeController {
    private final CatalogHomeService service;
    private final CatalogFilterParser parser;

    public CatalogHomeController(CatalogHomeService service, CatalogFilterParser parser) {
        this.service = service;
        this.parser = parser;
    }

    @GetMapping("/showcases/{key}")
    public Showcase showcase(@PathVariable String key, @RequestParam MultiValueMap<String, String> parameters) {
        validate(parameters, Set.of("categoryId", "limit"));
        if (!key.matches("[a-z][a-z0-9-]{0,63}")) throw invalid("Coleção inválida");
        Integer category = parameters.containsKey("categoryId") ? parser.id(parameters.getFirst("categoryId")) : null;
        return service.showcase(key, category, limit(parameters));
    }

    @GetMapping("/manufacturers")
    public List<Manufacturer> manufacturers(@RequestParam MultiValueMap<String, String> parameters) {
        validate(parameters, Set.of("limit"));
        return service.manufacturers(limit(parameters));
    }

    private int limit(MultiValueMap<String, String> parameters) {
        int limit = parameters.containsKey("limit") ? parser.id(parameters.getFirst("limit")) : 12;
        if (limit > 24) throw invalid("Limite de vitrine inválido");
        return limit;
    }

    private void validate(MultiValueMap<String, String> parameters, Set<String> allowed) {
        if (!allowed.containsAll(parameters.keySet()) || parameters.values().stream().anyMatch(values -> values.size() != 1))
            throw invalid("Parâmetros de vitrine inválidos");
    }
}
