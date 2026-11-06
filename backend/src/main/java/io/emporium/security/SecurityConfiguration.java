package io.emporium.security;

import io.emporium.shared.domain.ErrorCode;
import io.emporium.shared.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LocalUsersProperties.class)
public class SecurityConfiguration {

    public static final String CONTENT_SECURITY_POLICY = "default-src 'self'; script-src 'self'; "
            + "style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:; connect-src 'self'; "
            + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper) {
        JsonResponses responses = new JsonResponses(jsonMapper);
        http.authorizeHttpRequests(auth -> auth.requestMatchers(
                                "/actuator/health/**", "/actuator/info", "/actuator/prometheus")
                        .permitAll()
                        .requestMatchers("/actuator/**")
                        .hasRole(Roles.ADMIN)
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .permitAll()
                        .requestMatchers("/api/v1/auth/**")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/search/**", "/api/v1/categories", "/api/v1/products/{id}")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/cart/quote")
                        .permitAll()
                        .requestMatchers("/api/v1/products/**", "/api/v1/imports/**")
                        .hasRole(Roles.ADMIN)
                        .requestMatchers("/api/v1/orders/**")
                        .hasRole(Roles.CUSTOMER)
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .csrf(csrf -> csrf.spa())
                .formLogin(form -> form.loginPage("/login")
                        .loginProcessingUrl("/api/v1/auth/login")
                        .successHandler(responses::loginSucceeded)
                        .failureHandler((request, response, exception) -> responses.problem(
                                response, ErrorCode.UNAUTHENTICATED, "The username or password is incorrect"))
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) -> responses.problem(
                                response, ErrorCode.UNAUTHENTICATED, "Sign in to access this resource"))
                        .accessDeniedHandler((request, response, exception) -> responses.problem(
                                response,
                                ErrorCode.ACCESS_DENIED,
                                exception instanceof CsrfException
                                        ? "The request is missing a valid CSRF token"
                                        : "You are not allowed to perform this action")))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .permissionsPolicyHeader(
                                permissions -> permissions.policy("camera=(), microphone=(), geolocation=()")));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(LocalUsersProperties properties, PasswordEncoder passwordEncoder) {
        return new InMemoryUserDetailsManager(properties.users().stream()
                .map(user -> User.withUsername(user.username())
                        .password(passwordEncoder.encode(user.password()))
                        .roles(user.roles().toArray(String[]::new))
                        .build())
                .toList());
    }

    private record JsonResponses(JsonMapper jsonMapper) {

        void loginSucceeded(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
                throws IOException {
            if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
                token.getToken();
            }
            write(response, HttpStatus.OK.value(), SessionResponse.of(authentication), MediaType.APPLICATION_JSON);
        }

        void problem(HttpServletResponse response, ErrorCode code, String detail) throws IOException {
            var problem = Problems.of(code, detail);
            write(response, problem.getStatus(), Problems.asMap(problem), MediaType.APPLICATION_PROBLEM_JSON);
        }

        private void write(HttpServletResponse response, int status, Object body, MediaType contentType)
                throws IOException {
            response.setStatus(status);
            response.setContentType(contentType.toString());
            jsonMapper.writeValue(response.getOutputStream(), body);
        }
    }
}
