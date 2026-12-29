package com.minimarket.exception;

import java.net.URI;

public final class ProblemTypes {

    private static final String BASE = "https://api.minimarket.example/problems/";

    public static final URI PRODUCT_NOT_FOUND = URI.create(BASE + "product-not-found");
    public static final URI INSUFFICIENT_STOCK = URI.create(BASE + "insufficient-stock");
    public static final URI VALIDATION = URI.create(BASE + "validation");

    private ProblemTypes() {
    }
}
