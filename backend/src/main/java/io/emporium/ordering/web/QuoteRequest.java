package io.emporium.ordering.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

record QuoteRequest(@NotNull @Size(max = 50) List<@Valid @NotNull CartLineRequest> lines) {}
