package com.Kabum.catalog.cart;

import com.Kabum.catalog.api.CatalogDtos.*;
import java.util.List;

public final class CartDtos {
    public record Item(int productId, int quantity) {}
    public record Line(int productId, int quantity, String status, ProductCard product, Integer maxQuantity,
        PaymentAmount advertisedTotal, PaymentAmount pixTotal, PaymentAmount cardTotal) {}
    public record Totals(PaymentAmount advertised, PaymentAmount pix, CardPayment card) {}
    public record Quote(String status, List<Line> items, Totals totals, int maxItems, int maxQuantity) {}
}
