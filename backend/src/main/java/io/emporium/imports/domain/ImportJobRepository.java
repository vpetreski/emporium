package io.emporium.imports.domain;

import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import java.util.Optional;
import java.util.UUID;

public interface ImportJobRepository {

    void insert(ImportJob job, byte[] content);

    Optional<ImportJob> findById(UUID id);

    Optional<ImportJob> lockById(UUID id);

    byte[] content(UUID id);

    void update(ImportJob job);

    Page<ImportJobOverview> list(PageQuery page);
}
