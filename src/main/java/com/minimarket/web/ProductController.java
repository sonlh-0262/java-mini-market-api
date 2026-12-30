package com.minimarket.web;

import com.minimarket.dto.ProductFilter;
import com.minimarket.dto.ProductRequest;
import com.minimarket.dto.ProductResponse;
import com.minimarket.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.net.URI;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ExtendedServletRequestDataBinder;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @InitBinder("productFilter")
    void ignoreRequestHeaders(ExtendedServletRequestDataBinder binder) {
        binder.setHeaderPredicate(name -> false);
    }

    @GetMapping
    public PagedModel<ProductResponse> search(@ModelAttribute ProductFilter filter,
                                              @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                              @RequestParam(defaultValue = "20")
                                              @Positive @Max(ProductService.MAX_PAGE_SIZE) int size,
                                              @SortDefault("name") Sort sort) {
        return new PagedModel<>(productService.search(filter, PageRequest.of(page, size, sort)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> get(@PathVariable Long id) {
        return okWithEtag(productService.findById(id));
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).eTag(etag(created)).body(created);
    }

    @PutMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> update(@PathVariable Long id, @Valid @RequestBody ProductRequest request,
                                                  ServletWebRequest webRequest) {
        if (webRequest.getHeader(HttpHeaders.IF_MATCH) == null) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "product.if-match.required");
        }
        return okWithEtag(productService.update(id, request, matchedVersion(id, webRequest)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, ServletWebRequest webRequest) {
        if (webRequest.getHeader(HttpHeaders.IF_MATCH) == null) {
            productService.delete(id);
        } else {
            productService.delete(id, matchedVersion(id, webRequest));
        }
    }

    private long matchedVersion(Long id, ServletWebRequest webRequest) {
        ProductResponse current = productService.findById(id);
        if (webRequest.checkNotModified(etag(current))) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED, "product.version.stale");
        }
        return current.version();
    }

    private static ResponseEntity<ProductResponse> okWithEtag(ProductResponse product) {
        return ResponseEntity.ok().eTag(etag(product)).body(product);
    }

    private static String etag(ProductResponse product) {
        return "\"%d-%s\"".formatted(product.version(), product.vatRate().toPlainString());
    }
}
