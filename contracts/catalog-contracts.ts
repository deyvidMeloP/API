export type Decimal = string;
export interface CategorySummary { id: number; name: string; slug: string; parentId: number | null; displayOrder: number; imageUrl?: string | null; }
export interface CategoryNode extends CategorySummary { children: CategoryNode[]; }
export interface CategoryDetail extends CategorySummary { breadcrumbs: CategorySummary[]; children: CategorySummary[]; includeDescendantsDefault: boolean; }
export interface Price { amount: Decimal | null; currency: 'BRL'; basis: 'BASE' | 'ADVERTISED_CASH'; discountPercent: Decimal | null; }
export type Availability = 'in-stock' | 'out-of-stock' | 'unknown';
export interface Manufacturer { id: number; name: string; slug: string; logoUrl: string | null; secondaryLogoUrl: string | null; }
export interface PaymentAmount { amount: Decimal; currency: 'BRL'; }
export interface InstallmentGroup { quantity: number; amount: PaymentAmount; }
export interface InstallmentPlan { count: number; groups: InstallmentGroup[]; }
export interface CommercialTerms {
  demonstrative: true;
  status: 'AVAILABLE' | 'NO_PRICE' | 'ZERO_PRICE' | 'OUT_OF_STOCK' | 'UNKNOWN_STOCK' | 'DISABLED';
  referencePrice: PaymentAmount | null;
  discountPercent: Decimal | null;
  pix: { total: PaymentAmount; discountPercent: Decimal } | null;
  card: { total: PaymentAmount; plans: InstallmentPlan[] } | null;
}
export interface ProductCard { id: number; name: string; canonicalSlug: string; imageUrl: string | null; basePrice: Price; advertisedPrice: Price; availability: Availability; stockQuantity: number | null; manufacturer: Manufacturer | null; visits: number; primaryCategory: CategorySummary; commercial: CommercialTerms; }
export interface ProductImage { id: number | null; url: string; order: number; source: 'PRIMARY' | 'COLLECTION'; }
export type ProductAttribute = { attributeId: number; code: string; name: string; type: 'enum'; values: { optionId: number; label: string }[] } | { attributeId: number; code: string; name: string; type: 'number'; value: Decimal; unit: string | null } | { attributeId: number; code: string; name: string; type: 'text'; value: string };
export interface ProductDetail { product: ProductCard; images: ProductImage[]; categories: CategorySummary[]; attributes: ProductAttribute[]; description: string | null; }
export interface FacetOption { id: number; label: string; count: number; selected: boolean; }
export type Facet = { source: 'manufacturer'; name: string; options: FacetOption[] } | { source: 'attribute'; attributeId: number; code: string; name: string; type: 'enum'; options: FacetOption[] } | { source: 'attribute'; attributeId: number; code: string; name: string; type: 'number'; unit: string | null; minimum: Decimal | null; maximum: Decimal | null; selectedMinimum: Decimal | null; selectedMaximum: Decimal | null; count: number; };
export interface FilterState { q?: string; categoryId: number | null; includeDescendants: boolean; manufacturerIds: readonly number[]; enumSelections: Readonly<Record<string, readonly number[]>>; numericRanges: Readonly<Record<string, { min?: Decimal; max?: Decimal }>>; minPrice?: Decimal; maxPrice?: Decimal; availability?: 'in-stock' | 'out-of-stock' | 'unknown'; sort: 'id' | 'price_asc' | 'price_desc' | 'visits_desc' | 'relevance'; page: number; size: number; }
export interface ProductPage { content: ProductCard[]; page: number; size: number; totalElements: number; totalPages: number; sort: FilterState['sort']; priceBasis: 'ADVERTISED_CASH'; priceBounds: { minimum: Decimal | null; maximum: Decimal | null }; appliedFilters: FilterState; facets?: Facet[] | null; }
export interface FacetResponse { categoryId: number; totalElements: number; priceBasis: 'ADVERTISED_CASH'; countsMode: 'DISJUNCTIVE'; facets: Facet[]; }
export interface ApiProblem { type: string; title: string; status: number; detail: string; instance: string; errors?: { field: string; code: string; message: string }[]; }
export interface Showcase { key: string; title: string; selection: 'editorial' | 'visits_desc'; categoryId: number | null; limit: number; products: ProductCard[]; }
