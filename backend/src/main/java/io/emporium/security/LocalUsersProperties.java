package io.emporium.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("emporium.security")
public record LocalUsersProperties(List<LocalUser> users) {

    public LocalUsersProperties {
        users = users == null ? List.of() : List.copyOf(users);
    }

    public record LocalUser(String username, String password, List<String> roles) {}
}
