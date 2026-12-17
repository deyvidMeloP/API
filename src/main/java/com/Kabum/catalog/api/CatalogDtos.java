package com.Kabum.catalog.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

public final class CatalogDtos {

    public record CategorySummary(int id, String name, String slug, Integer parentId, int displayOrder, String imageUrl) {
    }

    public record CategoryNode(int id, String name, String slug, Integer parentId, int displayOrder, String imageUrl, List<CategoryNode> children) {
    }

    public record CategoryDetail(int id, String name, String slug, Integer parentId, int displayOrder, String imageUrl, List<CategorySummary> breadcrumbs, List<CategorySummary> children, boolean includeDescendantsDefault) {
    }

    public record Price(String amount, String currency, String basis, String discountPercent) {
    }

    public record PaymentAmount(String amount, String currency) {}
    public record PixPayment(PaymentAmount total, String discountPercent) {}
    public record InstallmentGroup(int quantity, PaymentAmount amount) {}
    public record InstallmentPlan(int count, List<InstallmentGroup> groups) {}
    public record CardPayment(PaymentAmount total, List<InstallmentPlan> plans) {}
    public record CommercialTerms(boolean demonstrative, String status, PaymentAmount referencePrice, String discountPercent, PixPayment pix, CardPayment card) {}

    public record Manufacturer(int id, String name, String slug, String logoUrl, String secondaryLogoUrl) {
    }

    public record ProductCard(int id, String name, String canonicalSlug, String imageUrl, Price basePrice, Price advertisedPrice, String availability, Integer stockQuantity, Manufacturer manufacturer, long visits, CategorySummary primaryCategory, CommercialTerms commercial) {
    }

    public record ProductImage(Integer id, String url, int order, String source) {
    }
    public sealed interface ProductAttribute permits EnumAttribute, NumberAttribute, TextAttribute {
    }

    public record Option(int optionId, String label) {
    }
    public record EnumAttribute(int attributeId, String code, String name, String type, List<Option> values) implements ProductAttribute {
    }
    public record NumberAttribute(int attributeId, String code, String name, String type, String value, String unit) implements ProductAttribute {
    }
    public record TextAttribute(int attributeId, String code, String name, String type, String value) implements ProductAttribute {
    }

    public record ProductDetail(ProductCard product, List<ProductImage> images, List<CategorySummary> categories, List<ProductAttribute> attributes, String description) {
    }
    public sealed interface Facet permits ManufacturerFacet, EnumFacet, NumberFacet {
    }

    public record FacetOption(int id, String label, long count, boolean selected) {
    }
    public record ManufacturerFacet(String source, String name, List<FacetOption> options) implements Facet {
    }
    public record EnumFacet(String source, int attributeId, String code, String name, String type, List<FacetOption> options) implements Facet {
    }
    public record NumberFacet(String source, int attributeId, String code, String name, String type, String unit, String minimum, String maximum, String selectedMinimum, String selectedMaximum, long count) implements Facet {
    }

    public record NumericRange(@JsonInclude(JsonInclude.Include.NON_NULL) String min, @JsonInclude(JsonInclude.Include.NON_NULL) String max) {
    }

    public record Search(Integer categoryId, boolean includeDescendants, List<Integer> manufacturerIds, Map<Integer, List<Integer>> enumSelections, Map<Integer, NumericRange> numericRanges, @JsonInclude(JsonInclude.Include.NON_NULL) String minPrice, @JsonInclude(JsonInclude.Include.NON_NULL) String maxPrice, @JsonInclude(JsonInclude.Include.NON_NULL) String availability, String sort, int page, int size, @JsonInclude(JsonInclude.Include.NON_NULL) String q) {
    }

    public record PriceBounds(String minimum, String maximum) {
    }

    public record Page(List<ProductCard> content, int page, int size, long totalElements, int totalPages, String sort, String priceBasis, PriceBounds priceBounds, Search appliedFilters, @JsonInclude(JsonInclude.Include.NON_NULL) List<Facet> facets) {
    }

    public record FacetResponse(int categoryId, long totalElements, String priceBasis, String countsMode, List<Facet> facets) {
    }

    public record FieldError(String field, String code, String message) {
    }

    public record ApiProblem(String type, String title, int status, String detail, String instance, @JsonInclude(JsonInclude.Include.NON_NULL) List<FieldError> errors) {
    }
}
