package com.Kabum.catalog.cart;

import com.Kabum.catalog.api.CatalogRequestException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.*;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import static com.Kabum.catalog.cart.CartDtos.*;

@RestController
@RequestMapping("/api/catalog/cart")
public class CartController {
    private final CartService service;
    private final ObjectMapper mapper;
    public CartController(CartService service,ObjectMapper mapper) { this.service=service; this.mapper=mapper; }
    @PostMapping(value="/quote",consumes=MediaType.APPLICATION_JSON_VALUE)
    public Quote quote(HttpServletRequest request) throws IOException {
        byte[] body=request.getInputStream().readNBytes(8193);
        if(body.length>8192) throw CatalogRequestException.invalid("Consulta do carrinho excede 8192 bytes");
        JsonNode node;
        try { node=mapper.reader().with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body); }
        catch(IOException e) { throw CatalogRequestException.invalid("JSON do carrinho inválido"); }
        if(node==null || !node.isObject() || node.size()!=1 || !node.has("items") || !node.get("items").isArray() || node.get("items").size()>CartService.MAX_ITEMS)
            throw CatalogRequestException.invalid("Informe somente a lista items, com até 20 produtos");
        List<Item> items=new ArrayList<>();
        for(JsonNode row:node.get("items")) {
            if(!row.isObject() || row.size()!=2 || !integer(row.get("productId")) || !integer(row.get("quantity")))
                throw CatalogRequestException.invalid("Informe somente productId e quantity inteiros");
            items.add(new Item(row.get("productId").intValue(),row.get("quantity").intValue()));
        }
        return service.quote(items);
    }
    private boolean integer(JsonNode value) { return value!=null && value.isIntegralNumber() && value.canConvertToInt(); }
}
