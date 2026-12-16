package com.fintech.marketplace.product;

import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.Ids;
import com.fintech.marketplace.common.Timestamps;
import com.fintech.marketplace.seller.Seller;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository products;

    ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional
    public Product create(Seller seller, CreateProductRequest request, Audit audit) {
        Product product = new Product(Ids.newId(), seller.id(), seller.shopName(), request.title(),
                request.description(), request.price(), seller.currency(), request.stock(), Timestamps.now());
        products.insert(product, audit);
        return product;
    }

    public Product get(UUID id) {
        return products.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    public ProductPage page(UUID before, int limit) {
        return ProductPage.of(products.findPage(before, limit), limit);
    }

    public ProductPage pageOfSeller(Seller seller, UUID before, int limit) {
        return ProductPage.of(products.findPageOfSeller(seller.id(), before, limit), limit);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(UUID id, int quantity) {
        if (!products.reserve(id, quantity)) {
            throw new OutOfStockException(id);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(UUID id, int quantity) {
        products.release(id, quantity);
    }
}
