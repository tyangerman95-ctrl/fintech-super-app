package com.fintech.marketplace.product;

import com.fintech.idempotency.IdempotentExecutor;
import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.IdempotencyKeys;
import com.fintech.marketplace.seller.Seller;
import com.fintech.marketplace.seller.SellerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProductController {

    private final ProductService products;
    private final SellerService sellers;
    private final IdempotentExecutor idempotent;

    ProductController(ProductService products, SellerService sellers, IdempotentExecutor idempotent) {
        this.products = products;
        this.sellers = sellers;
        this.idempotent = idempotent;
    }

    @PostMapping("/v1/products")
    @ResponseStatus(HttpStatus.CREATED)
    Product create(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @Valid @RequestBody CreateProductRequest request) {
        String userId = jwt.getSubject();
        Seller seller = sellers.requireByUser(userId);
        return idempotent.execute(IdempotencyKeys.scoped(userId, idempotencyKey), request, Product.class,
                () -> products.create(seller, request, new Audit(idempotencyKey, userId)));
    }

    @GetMapping("/v1/products")
    ProductPage page(@RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return products.page(before, limit);
    }

    @GetMapping("/v1/products/{id}")
    Product get(@PathVariable UUID id) {
        return products.get(id);
    }

    @GetMapping("/v1/sellers/me/products")
    ProductPage ofSeller(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return products.pageOfSeller(sellers.requireByUser(jwt.getSubject()), before, limit);
    }
}
