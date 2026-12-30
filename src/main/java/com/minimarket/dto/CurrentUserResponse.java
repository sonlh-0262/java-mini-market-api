package com.minimarket.dto;

import java.util.List;

public record CurrentUserResponse(String username, List<String> authorities) {
}
