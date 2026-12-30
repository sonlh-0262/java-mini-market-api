package com.minimarket.web;

import com.minimarket.dto.CurrentUserResponse;
import com.minimarket.service.AuthService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class CurrentUserController {

    @GetMapping
    public CurrentUserResponse me(Authentication authentication) {
        return new CurrentUserResponse(authentication.getName(), AuthService.roleAuthorities(authentication));
    }
}
