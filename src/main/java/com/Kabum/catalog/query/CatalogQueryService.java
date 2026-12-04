package com.Kabum.catalog.query;

import com.Kabum.catalog.api.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.*;
import static com.Kabum.catalog.api.CatalogDtos.*;
import static com.Kabum.catalog.api.CatalogRequestException.*;

@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ) public class CatalogQueryService {
    private final CatalogQueryRepository repository;

    public CatalogQueryService(CatalogQueryRepository repository) {
        this.repository = repository;
    }

    public List<CategoryNode> tree() {
        List<CategorySummary> categories = repository.categories().stream().map(CatalogQueryRepository.CategoryRow::summary).toList();
        Map<Integer, List<CategorySummary>> children = categories.stream().filter(c -> c.parentId() != null).collect(Collectors.groupingBy(CategorySummary::parentId));
        return categories.stream().filter(c -> c.parentId() == null).map(c -> node(c, children)).toList();
    }

    private CategoryNode node(CategorySummary c, Map<Integer, List<CategorySummary>> children) {
        return new CategoryNode(c.id(), c.name(), c.slug(), c.parentId(), c.displayOrder(), c.imageUrl(), children.getOrDefault(c.id(), List.of()).stream().map(child -> node(child, children)).toList());
    }

    public CategoryDetail category(int id) {
        List<CatalogQueryRepository.CategoryRow> rows = repository.categories();
        CatalogQueryRepository.CategoryRow found = rows.stream().filter(c -> c.summary().id() == id).findFirst().orElseThrow(CatalogRequestException::missing);
        Map<Integer, CategorySummary> summaries = rows.stream().map(CatalogQueryRepository.CategoryRow::summary).collect(Collectors.toMap(CategorySummary::id, Function.identity()));
        CategorySummary c = found.summary();
        return new CategoryDetail(c.id(), c.name(), c.slug(), c.parentId(), c.displayOrder(), c.imageUrl(), found.path().stream().map(summaries::get).toList(), summaries.values().stream().filter(child -> Objects.equals(child.parentId(), id)).sorted(Comparator.comparingInt(CategorySummary::displayOrder).thenComparingInt(CategorySummary::id)).toList(), true);
    }

    public Page search(Search filter, boolean includeFacets) {
        List<CatalogQueryRepository.Definition> definitions = validate(filter);
        var result = repository.search(filter, definitions, includeFacets);
        var aggregate = result.aggregate();
        long total = aggregate.total();
        return new Page(result.products(), filter.page(), filter.size(), total, (int)((total + filter.size() - 1) / filter.size()), filter.sort(), "ADVERTISED_CASH", aggregate.bounds(), filter, includeFacets ? buildFacets(filter, definitions, aggregate.stats()) : null);
    }

    public List<ProductCard> suggestions(Search filter) {
        return repository.suggestions(filter);
    }

    public FacetResponse facets(Search filter) {
        List<CatalogQueryRepository.Definition> definitions = validate(filter);
        var aggregate = repository.aggregate(filter, definitions, true);
        return new FacetResponse(filter.categoryId(), aggregate.total(), "ADVERTISED_CASH", "DISJUNCTIVE", buildFacets(filter, definitions, aggregate.stats()));
    }

    private List<CatalogQueryRepository.Definition> validate(Search filter) {
        if (filter.categoryId() != null && !repository.categoryExists(filter.categoryId())) throw missing();
        List<CatalogQueryRepository.Definition> definitions = filter.q() != null && filter.categoryId() == null
            ? List.of() : repository.definitions(filter.categoryId(), filter.includeDescendants());
        Map<Integer, String> types = definitions.stream().collect(Collectors.toMap(CatalogQueryRepository.Definition::id, CatalogQueryRepository.Definition::type));
        filter.enumSelections().forEach((attribute, options) -> {
            if (!"enum".equals(types.get(attribute))) throw invalid("Faceta indisponível neste contexto");
        });
        filter.numericRanges().forEach((attribute, range) -> {
            if (!"number".equals(types.get(attribute))) throw invalid("Intervalo indisponível neste contexto");
        });
        if (!repository.optionsExist(filter.enumSelections())) throw invalid("Opção de faceta inválida");
        if (!repository.manufacturersExist(filter.manufacturerIds())) throw invalid("Fabricante inexistente");
        return definitions;
    }

    private List<Facet> buildFacets(Search filter, List<CatalogQueryRepository.Definition> definitions, List<CatalogQueryRepository.FacetStat> stats) {
        List<Facet> facets = new ArrayList<>();
        facets.add(new ManufacturerFacet("manufacturer", "Fabricante", stats.stream().filter(s -> s.kind().equals("manufacturer")).map(s -> new FacetOption(s.optionId(), s.label(), s.count(), filter.manufacturerIds().contains(s.optionId()))).toList()));
        for (CatalogQueryRepository.Definition definition : definitions) {
            List<CatalogQueryRepository.FacetStat> rows = stats.stream().filter(s -> s.attributeId() == definition.id()).toList();
            if (definition.type().equals("enum")) {
                facets.add(new EnumFacet("attribute", definition.id(), definition.code(), definition.name(), "enum", rows.stream().map(s -> new FacetOption(s.optionId(), s.label(), s.count(), filter.enumSelections().getOrDefault(definition.id(), List.of()).contains(s.optionId()))).toList()));
            }
            else {
                CatalogQueryRepository.FacetStat values = rows.get(0);
                NumericRange selected = filter.numericRanges().get(definition.id());
                facets.add(new NumberFacet("attribute", definition.id(), definition.code(), definition.name(), "number", definition.unit(), values.minimum(), values.maximum(), selected == null ? null : selected.min(), selected == null ? null : selected.max(), values.count()));
            }
        }
        return List.copyOf(facets);
    }

    public ProductDetail detail(int id) {
        ProductCard product = repository.product(id).orElseThrow(CatalogRequestException::missing);
        List<ProductImage> images = repository.images(id);
        if (images.isEmpty() && product.imageUrl() != null && !product.imageUrl().isBlank()) images = List.of(new ProductImage(null, product.imageUrl(), 0, "PRIMARY"));
        return new ProductDetail(product, images, repository.classifications(id), repository.attributes(id), repository.description(id));
    }

    public List<ProductCard> related(int id, int limit) {
        repository.product(id).orElseThrow(CatalogRequestException::missing);
        return repository.related(id, limit);
    }
}
