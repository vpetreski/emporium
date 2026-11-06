package io.emporium.catalog.web;

import io.emporium.catalog.application.ProductService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CategoryController {

    private final ProductService products;

    CategoryController(ProductService products) {
        this.products = products;
    }

    @GetMapping("/api/v1/categories")
    List<CategoryResponse> categories() {
        return products.categories().stream()
                .map(category -> new CategoryResponse(category.name(), category.productCount()))
                .toList();
    }

    record CategoryResponse(String name, long productCount) {}
}
