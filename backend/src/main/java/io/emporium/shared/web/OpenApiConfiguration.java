package io.emporium.shared.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    @Bean
    OpenAPI emporiumOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Emporium API")
                        .version("v1")
                        .description("Product catalogue, CSV import, product search and checkout. "
                                + "Errors use RFC 9457 problem details with a stable code property; "
                                + "money amounts are decimal strings in USD."));
    }
}
