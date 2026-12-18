package com.Kabum.catalog.pricing;

import com.Kabum.catalog.api.CatalogDtos.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class CatalogPaymentPolicy {
    public record Settings(boolean pixEnabled, boolean cardEnabled, BigDecimal pixDiscountPercent, int maxInstallments, BigDecimal minimumInstallment) {
        public Settings {
            if (pixDiscountPercent == null || pixDiscountPercent.signum() < 0 || pixDiscountPercent.compareTo(new BigDecimal("100")) >= 0
                || pixDiscountPercent.stripTrailingZeros().scale() > 6 || maxInstallments < 1 || maxInstallments > 12
                || minimumInstallment == null || minimumInstallment.signum() <= 0 || minimumInstallment.compareTo(new BigDecimal("1000000000000")) >= 0
                || minimumInstallment.stripTrailingZeros().scale() > 2) throw new IllegalArgumentException("Configuração demonstrativa de pagamento inválida");
        }
    }

    private final Settings settings;

    public CatalogPaymentPolicy(Settings settings) { this.settings = settings; }

    public static CatalogPaymentPolicy demo() {
        return new CatalogPaymentPolicy(new Settings(true, true, new BigDecimal("5"), 10, new BigDecimal("5.00")));
    }

    public CommercialTerms quote(BigDecimal base, BigDecimal advertised, Integer stock) {
        if (advertised == null) return unavailable("NO_PRICE", null, null);
        if (advertised.signum() < 0 || advertised.compareTo(new BigDecimal("1000000000000")) >= 0 || advertised.stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException("Preço anunciado inválido");
        BigDecimal reference = base == null ? null : base.setScale(2, RoundingMode.HALF_UP);
        if (reference != null && reference.compareTo(advertised) <= 0) reference = null;
        String discount = reference == null ? null : percentage(reference, advertised);
        if (advertised.signum() == 0) return unavailable("ZERO_PRICE", reference, discount);
        if (stock == null) return unavailable("UNKNOWN_STOCK", reference, discount);
        if (stock <= 0) return unavailable("OUT_OF_STOCK", reference, discount);
        PixPayment pix = null;
        if (settings.pixEnabled()) {
            BigDecimal total = advertised.multiply(BigDecimal.ONE.subtract(settings.pixDiscountPercent().movePointLeft(2))).setScale(2, RoundingMode.HALF_UP);
            if (total.signum() > 0) pix = new PixPayment(money(total), percentage(advertised, total));
        }
        CardPayment card = settings.cardEnabled() ? cardTotal(advertised) : null;
        return new CommercialTerms(true, pix == null && card == null ? "DISABLED" : "AVAILABLE", reference == null ? null : money(reference), discount, pix, card);
    }

    private CommercialTerms unavailable(String status, BigDecimal reference, String discount) {
        return new CommercialTerms(true, status, reference == null ? null : money(reference), discount, null, null);
    }

    public CardPayment cardTotal(BigDecimal total) {
        if (total == null || total.signum() <= 0 || total.compareTo(new BigDecimal("2000000000000000")) >= 0 || total.stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException("Total do cartão inválido");
        return new CardPayment(money(total), plans(total));
    }

    private List<InstallmentPlan> plans(BigDecimal total) {
        long cents = total.movePointRight(2).longValueExact();
        long minimum = settings.minimumInstallment().movePointRight(2).longValueExact();
        List<InstallmentPlan> plans = new ArrayList<>();
        for (int count = 1; count <= settings.maxInstallments(); count++) {
            long each = cents / count;
            int remainder = (int) (cents % count);
            if (count > 1 && each < minimum) break;
            List<InstallmentGroup> groups = new ArrayList<>();
            if (remainder > 0) groups.add(new InstallmentGroup(remainder, money(BigDecimal.valueOf(each + 1, 2))));
            if (count > remainder) groups.add(new InstallmentGroup(count - remainder, money(BigDecimal.valueOf(each, 2))));
            plans.add(new InstallmentPlan(count, List.copyOf(groups)));
        }
        return List.copyOf(plans);
    }

    private static PaymentAmount money(BigDecimal value) {
        return new PaymentAmount(value.setScale(2, RoundingMode.UNNECESSARY).toPlainString(), "BRL");
    }

    private static String percentage(BigDecimal reference, BigDecimal total) {
        return reference.subtract(total).multiply(new BigDecimal("100")).divide(reference, 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
