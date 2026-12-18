package com.Kabum.catalog.cart;

import com.Kabum.catalog.api.CatalogDtos.*;
import com.Kabum.catalog.api.CatalogRequestException;
import com.Kabum.catalog.pricing.CatalogPaymentPolicy;
import com.Kabum.catalog.query.CatalogQueryRepository;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.transaction.annotation.*;
import static com.Kabum.catalog.cart.CartDtos.*;

public class CartService {
    public static final int MAX_ITEMS = 20;
    public static final int MAX_QUANTITY = 99;
    private final CatalogQueryRepository products;
    private final CatalogPaymentPolicy payments;
    public CartService(CatalogQueryRepository products, CatalogPaymentPolicy payments) { this.products=products; this.payments=payments; }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Quote quote(List<Item> items) {
        if(items==null || items.size()>MAX_ITEMS) throw CatalogRequestException.invalid("Use até 20 produtos no carrinho");
        Set<Integer> ids=new HashSet<>();
        for(Item item:items) if(item==null || item.productId()<1 || item.quantity()<1 || item.quantity()>MAX_QUANTITY || !ids.add(item.productId()))
            throw CatalogRequestException.invalid("Produtos e quantidades devem ser válidos e sem duplicatas");
        if(items.isEmpty()) return new Quote("EMPTY",List.of(),null,MAX_ITEMS,MAX_QUANTITY);
        Map<Integer,ProductCard> current=new HashMap<>();
        products.cartProducts(items.stream().map(Item::productId).toList()).forEach(p->current.put(p.id(),p));
        List<Line> lines=new ArrayList<>();
        for(Item item:items) {
            ProductCard p=current.get(item.productId());
            if(p==null) { lines.add(new Line(item.productId(),item.quantity(),"UNAVAILABLE",null,null,null,null,null)); continue; }
            String status=p.commercial().status();
            if(status.equals("AVAILABLE")) status=item.quantity()>p.stockQuantity()?"QUANTITY_EXCEEDS_STOCK":"READY";
            boolean ready=status.equals("READY");
            lines.add(new Line(item.productId(),item.quantity(),status,p,p.stockQuantity()==null?0:Math.min(MAX_QUANTITY,p.stockQuantity()),
                ready?multiply(p.advertisedPrice().amount(),item.quantity()):null,
                ready&&p.commercial().pix()!=null?multiply(p.commercial().pix().total().amount(),item.quantity()):null,
                ready&&p.commercial().card()!=null?multiply(p.commercial().card().total().amount(),item.quantity()):null));
        }
        boolean complete=lines.stream().allMatch(x->x.status().equals("READY"));
        Totals totals=complete?new Totals(sum(lines.stream().map(Line::advertisedTotal).toList()),
            lines.stream().allMatch(x->x.pixTotal()!=null)?sum(lines.stream().map(Line::pixTotal).toList()):null,
            lines.stream().allMatch(x->x.cardTotal()!=null)?payments.cardTotal(new BigDecimal(sum(lines.stream().map(Line::cardTotal).toList()).amount())):null):null;
        return new Quote(complete?"COMPLETE":"BLOCKED",List.copyOf(lines),totals,MAX_ITEMS,MAX_QUANTITY);
    }
    private PaymentAmount multiply(String amount,int quantity) { return money(new BigDecimal(amount).multiply(BigDecimal.valueOf(quantity))); }
    private PaymentAmount sum(List<PaymentAmount> amounts) { return money(amounts.stream().map(x->new BigDecimal(x.amount())).reduce(BigDecimal.ZERO,BigDecimal::add)); }
    private PaymentAmount money(BigDecimal value) { return new PaymentAmount(value.setScale(2,java.math.RoundingMode.UNNECESSARY).toPlainString(),"BRL"); }
}
