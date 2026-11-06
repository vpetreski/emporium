package io.emporium.imports.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("emporium.imports")
public record ImportProperties(@DefaultValue("10000") int maxRows) {}
