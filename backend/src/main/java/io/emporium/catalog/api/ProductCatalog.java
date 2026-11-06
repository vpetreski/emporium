package io.emporium.catalog.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface ProductCatalog {

    Map<UUID, ProductSnapshot> findByIds(Collection<UUID> ids);
}
