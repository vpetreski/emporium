package io.emporium.catalog.web;

import io.emporium.catalog.application.ProductService;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductFilter;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.web.EntityTags;
import io.emporium.shared.web.PageResponse;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/products")
class ProductController {

    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    PageResponse<ProductResponse> list(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "ALL") ProductFilter.StatusFilter status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(
                products.list(new ProductFilter(q, status), new PageQuery(page, size)), ProductResponse::from);
    }

    @GetMapping("/{id}")
    ResponseEntity<ProductResponse> get(@PathVariable UUID id) {
        return withEntityTag(ResponseEntity.ok(), products.get(id));
    }

    @PostMapping
    ResponseEntity<ProductResponse> create(@RequestBody ProductRequest request) {
        Product created = products.create(request.toDraft());
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return withEntityTag(ResponseEntity.created(location), created);
    }

    @PutMapping("/{id}")
    ResponseEntity<ProductResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) @Nullable String ifMatch,
            @RequestBody ProductRequest request) {
        return withEntityTag(
                ResponseEntity.ok(), products.update(id, EntityTags.requiredVersion(ifMatch), request.toDraft()));
    }

    @PostMapping("/{id}/archive")
    ResponseEntity<ProductResponse> archive(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) @Nullable String ifMatch) {
        return withEntityTag(ResponseEntity.ok(), products.archive(id, EntityTags.requiredVersion(ifMatch)));
    }

    @PostMapping("/{id}/restore")
    ResponseEntity<ProductResponse> restore(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) @Nullable String ifMatch) {
        return withEntityTag(ResponseEntity.ok(), products.restore(id, EntityTags.requiredVersion(ifMatch)));
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) @Nullable String ifMatch) {
        products.delete(id, EntityTags.requiredVersion(ifMatch));
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<ProductResponse> withEntityTag(ResponseEntity.BodyBuilder builder, Product product) {
        return builder.eTag(EntityTags.of(product.version())).body(ProductResponse.from(product));
    }
}
