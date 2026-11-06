package io.emporium.catalog.api;

import java.util.List;

public interface Inventory {

    List<ReservedItem> reserve(List<StockRequest> requests);

    void release(List<StockRequest> requests);
}
