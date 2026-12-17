package com.Kabum.Kabum;

import com.Kabum.catalog.pricing.*;
import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import static org.junit.jupiter.api.Assertions.*;

class CatalogPaymentPolicyTests {
    private BigDecimal decimal(String value) { return new BigDecimal(value); }

    @Test void advertisedDiscountIsNotAppliedTwiceAndCardKeepsTheDefaultPrice() {
        var terms = CatalogPaymentPolicy.demo().quote(decimal("149.95"), decimal("134.96"), 5);
        assertEquals("149.95", terms.referencePrice().amount());
        assertEquals("10", terms.discountPercent());
        assertEquals("128.21", terms.pix().total().amount());
        assertEquals("5", terms.pix().discountPercent());
        assertEquals("134.96", terms.card().total().amount());
        var plan = terms.card().plans().get(9);
        assertEquals(10, plan.count());
        assertEquals(6, plan.groups().get(0).quantity());
        assertEquals("13.50", plan.groups().get(0).amount().amount());
        assertEquals(4, plan.groups().get(1).quantity());
        assertEquals("13.49", plan.groups().get(1).amount().amount());
    }

    @Test void everyOfferedPlanSumsExactlyToTheTotalAndMeetsTheMinimum() {
        for (String input : new String[]{"0.01", "4.99", "5.00", "9.99", "10.00", "10.01", "134.96", "999999999999.99"}) {
            var terms = CatalogPaymentPolicy.demo().quote(null, decimal(input), 1);
            for (var plan : terms.card().plans()) {
                BigDecimal sum = BigDecimal.ZERO;
                int count = 0;
                for (var group : plan.groups()) {
                    sum = sum.add(decimal(group.amount().amount()).multiply(BigDecimal.valueOf(group.quantity())));
                    count += group.quantity();
                    assertTrue(plan.count() == 1 || decimal(group.amount().amount()).compareTo(decimal("5.00")) >= 0);
                }
                assertEquals(0, sum.compareTo(decimal(input)));
                assertEquals(plan.count(), count);
            }
        }
    }

    @Test void smallAmountsDoNotInventEligibleInstallments() {
        assertEquals(1, CatalogPaymentPolicy.demo().quote(null, decimal("9.99"), 1).card().plans().size());
        assertEquals(2, CatalogPaymentPolicy.demo().quote(null, decimal("10.00"), 1).card().plans().size());
        assertEquals("0", CatalogPaymentPolicy.demo().quote(null, decimal("0.01"), 1).pix().discountPercent());
    }

    @Test void referenceIsRoundedToCurrencyAndOnlyComparedWhenStrictlyHigher() {
        assertNull(CatalogPaymentPolicy.demo().quote(decimal("1.005000"), decimal("1.01"), 1).referencePrice());
        assertNull(CatalogPaymentPolicy.demo().quote(decimal("1"), decimal("2.00"), 1).referencePrice());
        assertEquals("1.02", CatalogPaymentPolicy.demo().quote(decimal("1.015000"), decimal("1.01"), 1).referencePrice().amount());
    }

    @Test void referenceRoundingAtCapacityPreservesTheAllowedBase() {
        var terms = CatalogPaymentPolicy.demo().quote(decimal("999999999999.999999"), decimal("900000000000.00"), 1);
        assertEquals("1000000000000.00", terms.referencePrice().amount());
        assertEquals("900000000000.00", terms.card().total().amount());
    }

    @Test void pixRoundsOnceAfterTheAdditionalCondition() {
        var policy = new CatalogPaymentPolicy(new CatalogPaymentPolicy.Settings(true, true, decimal("50"), 3, decimal("1.00")));
        assertEquals("0.51", policy.quote(null, decimal("1.01"), 1).pix().total().amount());
        assertEquals("49.5", policy.quote(null, decimal("1.01"), 1).pix().discountPercent());
    }

    @Test void missingZeroAndStockStatesRemainDifferent() {
        var policy = CatalogPaymentPolicy.demo();
        assertEquals("NO_PRICE", policy.quote(null, null, 3).status());
        assertEquals("ZERO_PRICE", policy.quote(decimal("1"), decimal("0.00"), 3).status());
        assertEquals("UNKNOWN_STOCK", policy.quote(null, decimal("1.00"), null).status());
        assertEquals("OUT_OF_STOCK", policy.quote(null, decimal("1.00"), 0).status());
        assertNull(policy.quote(null, decimal("1.00"), 0).card());
        assertNull(policy.quote(null, null, 1).pix());
    }

    @Test void disabledConditionsDoNotAdvertiseAnUnavailablePlan() {
        var policy = new CatalogPaymentPolicy(new CatalogPaymentPolicy.Settings(false, false, decimal("0"), 1, decimal("1")));
        var terms = policy.quote(null, decimal("10.00"), 1);
        assertEquals("DISABLED", terms.status());
        assertNull(terms.pix());
        assertNull(terms.card());
    }

    @Test void pixRoundedToZeroIsNotOfferedAsAFreePayment() {
        var policy = new CatalogPaymentPolicy(new CatalogPaymentPolicy.Settings(true, true, decimal("99"), 1, decimal("1")));
        assertNull(policy.quote(null, decimal("0.01"), 1).pix());
        assertNotNull(policy.quote(null, decimal("0.01"), 1).card());
    }

    @ParameterizedTest @ValueSource(strings={"-0.01", "0.001", "1000000000000"})
    void refusesAnInvalidAdvertisedPrice(String input) {
        assertThrows(IllegalArgumentException.class, () -> CatalogPaymentPolicy.demo().quote(null, decimal(input), 1));
    }

    static Stream<Arguments> invalidSettings() {
        return Stream.of(Arguments.of("-1", 10, "5"), Arguments.of("100", 10, "5"),
            Arguments.of("1.0000001", 10, "5"), Arguments.of("5", 0, "5"), Arguments.of("5", 13, "5"),
            Arguments.of("5", 10, "0"), Arguments.of("5", 10, "1.001"), Arguments.of("5", 10, "1000000000000"));
    }

    @ParameterizedTest @MethodSource("invalidSettings")
    void refusesInvalidConfiguration(String discount, int count, String minimum) {
        assertThrows(IllegalArgumentException.class, () -> new CatalogPaymentPolicy.Settings(true, true, decimal(discount), count, decimal(minimum)));
    }

    @Test void configurationBindsExplicitGlobalConditions() {
        new ApplicationContextRunner().withUserConfiguration(CatalogPaymentConfiguration.class)
            .withPropertyValues("kabum.catalog.payment.pix-discount-percent=2.5", "kabum.catalog.payment.max-installments=3", "kabum.catalog.payment.minimum-installment=10")
            .run(context -> {
                assertNull(context.getStartupFailure());
                var terms = context.getBean(CatalogPaymentPolicy.class).quote(null, decimal("100.00"), 1);
                assertEquals("97.50", terms.pix().total().amount());
                assertEquals(3, terms.card().plans().size());
            });
    }

    @ParameterizedTest @ValueSource(strings={"max-installments=0", "pix-discount-percent=NaN", "minimum-installment=0", "pix-enabled=maybe"})
    void invalidPropertiesFailStartup(String property) {
        new ApplicationContextRunner().withUserConfiguration(CatalogPaymentConfiguration.class)
            .withPropertyValues("kabum.catalog.payment." + property)
            .run(context -> assertNotNull(context.getStartupFailure()));
    }
}
