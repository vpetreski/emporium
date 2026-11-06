package io.emporium.security;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    @GetMapping("/session")
    SessionResponse session(@Nullable Authentication authentication, CsrfToken csrfToken) {
        csrfToken.getToken();
        return SessionResponse.of(authentication);
    }
}
