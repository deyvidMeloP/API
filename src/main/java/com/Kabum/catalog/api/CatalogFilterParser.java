package com.Kabum.catalog.api;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.util.MultiValueMap;
import static com.Kabum.catalog.api.CatalogDtos.*;
import static com.Kabum.catalog.api.CatalogRequestException.invalid;

public class CatalogFilterParser {
    private static final Set<String> PARAMETERS = Set.of("categoryId", "includeDescendants",
        "manufacturerId", "facets", "ranges", "minPrice", "maxPrice", "availability",
        "sort", "page", "size", "includeFacets", "q");
    private final ObjectMapper mapper;

    public CatalogFilterParser(ObjectMapper mapper) {
        this.mapper = mapper.copy().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    public Search parse(MultiValueMap<String, String> parameters) {
        validateParameters(parameters, PARAMETERS);
        Integer category = parameters.containsKey("categoryId") ? id(parameters.getFirst("categoryId")) : null;
        boolean descendants = bool(parameters, "includeDescendants", true);
        bool(parameters, "includeFacets", false);
        SortedSet<Integer> manufacturers = new TreeSet<>();
        for (String value : parameters.getOrDefault("manufacturerId", List.of())) manufacturers.add(id(value));
        if (manufacturers.size() > 100) throw invalid("Fabricantes em excesso");
        Map<Integer, List<Integer>> enums = enumSelections(json(parameters.getFirst("facets")));
        Map<Integer, NumericRange> ranges = numericRanges(json(parameters.getFirst("ranges")));
        if (enums.size() + ranges.size() > 50 || enums.keySet().stream().anyMatch(ranges::containsKey)) {
            throw invalid("Dimensões de filtro inválidas");
        }
        String min = decimal(parameters.getFirst("minPrice"), 2, true);
        String max = decimal(parameters.getFirst("maxPrice"), 2, true);
        ordered(min, max);
        String availability = parameters.getFirst("availability");
        if (availability != null && !Set.of("in-stock", "out-of-stock", "unknown").contains(availability)) {
            throw invalid("Disponibilidade inválida");
        }
        String q = CatalogSearchText.normalize(parameters.getFirst("q"));
        String sort = parameters.getFirst("sort");
        if (sort == null) sort = q == null ? "id" : "relevance";
        if (!Set.of("id", "price_asc", "price_desc", "visits_desc", "relevance").contains(sort) || sort.equals("relevance") && q == null) throw invalid("Ordenação inválida");
        return new Search(category, descendants, List.copyOf(manufacturers), enums, ranges, min, max,
            availability, sort, integer(parameters.getFirst("page"), 0, 0, Integer.MAX_VALUE),
            integer(parameters.getFirst("size"), 24, 1, 100), q);
    }

    public Search suggestions(MultiValueMap<String, String> parameters) {
        validateParameters(parameters, Set.of("q", "limit"));
        String q = CatalogSearchText.normalize(parameters.getFirst("q"));
        if (q == null || q.codePointCount(0, q.length()) < 2) throw invalid("Sugestões exigem pelo menos dois caracteres");
        MultiValueMap<String, String> search = new org.springframework.util.LinkedMultiValueMap<>();
        search.set("q", q);
        search.set("size", String.valueOf(integer(parameters.getFirst("limit"), 6, 1, 8)));
        return parse(search);
    }

    private void validateParameters(MultiValueMap<String, String> parameters, Set<String> allowed) {
        if (!allowed.containsAll(parameters.keySet())) throw invalid("Parâmetro de filtro desconhecido");
        if (parameters.values().stream().flatMap(Collection::stream).mapToInt(String::length).sum() > 16384) {
            throw invalid("Filtros excedem o tamanho permitido");
        }
        for (String name : parameters.keySet()) {
            if (!name.equals("manufacturerId") && parameters.get(name).size() != 1) throw invalid("Parâmetro repetido: " + name);
        }
    }

    private Map<Integer, List<Integer>> enumSelections(JsonNode object) {
        Map<Integer, List<Integer>> selections = new TreeMap<>();
        object.fields().forEachRemaining(entry -> {
            int attribute = id(entry.getKey());
            JsonNode values = entry.getValue();
            if (!values.isArray() || values.isEmpty() || values.size() > 100) throw invalid("Seleção de faceta inválida");
            SortedSet<Integer> options = new TreeSet<>();
            for (JsonNode value : values) {
                if (!value.isIntegralNumber() || !value.canConvertToInt()) throw invalid("ID de opção inválido");
                options.add(id(value.asText()));
            }
            selections.put(attribute, List.copyOf(options));
        });
        return Collections.unmodifiableMap(selections);
    }

    private Map<Integer, NumericRange> numericRanges(JsonNode object) {
        Map<Integer, NumericRange> ranges = new TreeMap<>();
        object.fields().forEachRemaining(entry -> {
            JsonNode range = entry.getValue();
            if (!range.isObject() || range.isEmpty() || range.size() > 2) throw invalid("Intervalo inválido");
            range.fieldNames().forEachRemaining(key -> {
                if (!Set.of("min", "max").contains(key) || !range.get(key).isTextual()) {
                    throw invalid("Limites devem ser strings decimais");
                }
            });
            String min = decimal(range.has("min") ? range.get("min").asText() : null, 6, false);
            String max = decimal(range.has("max") ? range.get("max").asText() : null, 6, false);
            ordered(min, max);
            ranges.put(id(entry.getKey()), new NumericRange(min, max));
        });
        return Collections.unmodifiableMap(ranges);
    }

    public boolean includeFacets(MultiValueMap<String, String> parameters) {
        return bool(parameters, "includeFacets", false);
    }

    public int id(String value) {
        return integer(value, -1, 1, Integer.MAX_VALUE);
    }

    private int integer(String value, int fallback, int min, int max) {
        if (value == null) {
            if (fallback < min) throw invalid("Identificador obrigatório");
            return fallback;
        }
        try {
            if (!value.matches("0|[1-9][0-9]{0,9}")) throw new NumberFormatException();
            int number = Integer.parseInt(value);
            if (number < min || number > max) throw new NumberFormatException();
            return number;
        } catch (NumberFormatException exception) {
            throw invalid("Inteiro fora do intervalo permitido");
        }
    }

    private boolean bool(MultiValueMap<String, String> parameters, String name, boolean fallback) {
        String value = parameters.getFirst(name);
        if (value == null) return fallback;
        if (!Set.of("true", "false").contains(value)) throw invalid("Booleano inválido: " + name);
        return Boolean.parseBoolean(value);
    }

    private JsonNode json(String value) {
        if (value == null) return mapper.createObjectNode();
        try {
            JsonNode node = mapper.readTree(value);
            if (node == null || !node.isObject() || node.size() > 50) throw invalid("Objeto de filtros inválido");
            return node;
        } catch (JsonProcessingException exception) {
            throw invalid("JSON de filtros inválido");
        }
    }

    private String decimal(String value, int scale, boolean nonnegative) {
        if (value == null) return null;
        try {
            if (value.length() > 30 || !value.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?")) throw new NumberFormatException();
            BigDecimal number = new BigDecimal(value);
            if (number.scale() > scale || number.abs().compareTo(new BigDecimal("1000000000000")) >= 0
                || nonnegative && number.signum() < 0) throw new NumberFormatException();
            return number.toPlainString();
        } catch (NumberFormatException exception) {
            throw invalid("Decimal fora dos limites permitidos");
        }
    }

    private void ordered(String min, String max) {
        if (min != null && max != null && new BigDecimal(min).compareTo(new BigDecimal(max)) > 0) {
            throw invalid("Intervalo invertido");
        }
    }
}
