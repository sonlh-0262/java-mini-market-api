package com.minimarket.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
