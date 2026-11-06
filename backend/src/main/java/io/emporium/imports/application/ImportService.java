package io.emporium.imports.application;

import io.emporium.imports.domain.ImportJob;
import io.emporium.imports.domain.ImportJobOverview;
import io.emporium.imports.domain.ImportJobRepository;
import io.emporium.imports.domain.ImportNotFoundException;
import io.emporium.imports.domain.ImportReport;
import io.emporium.imports.domain.RowOutcome;
import io.emporium.imports.domain.RowResult;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final ImportPipeline pipeline;
    private final ImportJobRepository jobs;
    private final Clock clock;
    private final MeterRegistry meters;

    public ImportService(ImportPipeline pipeline, ImportJobRepository jobs, Clock clock, MeterRegistry meters) {
        this.pipeline = pipeline;
        this.jobs = jobs;
        this.clock = clock;
        this.meters = meters;
    }

    @Transactional
    public ImportJob validate(@Nullable String fileName, byte[] content, boolean strict, String user) {
        ImportJob job = ImportJob.received(fileName, content, strict, pipeline.preview(content), user, clock.instant());
        jobs.insert(job, content);
        log.info(
                "Validated import {} of {} ({} bytes) with status {}: {}",
                job.id(),
                job.fileName(),
                job.fileSize(),
                job.status(),
                job.counts());
        return job;
    }

    @Transactional
    public ImportJob apply(UUID id, String user) {
        ImportJob job = jobs.lockById(id).orElseThrow(() -> new ImportNotFoundException(id));
        job.requireApplicable();
        ImportReport report = pipeline.apply(jobs.content(id), job.strict());
        ImportJob applied = job.applied(report, user, clock.instant());
        jobs.update(applied);
        recordMetrics(report);
        log.info("Applied import {} by {}: {}", id, user, applied.counts());
        return applied;
    }

    @Transactional(readOnly = true)
    public ImportJob get(UUID id) {
        return jobs.findById(id).orElseThrow(() -> new ImportNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Page<ImportJobOverview> history(PageQuery page) {
        return jobs.list(page);
    }

    private void recordMetrics(ImportReport report) {
        Map<RowOutcome, Long> byOutcome =
                report.rows().stream().collect(Collectors.groupingBy(RowResult::outcome, Collectors.counting()));
        byOutcome.forEach((outcome, count) -> meters.counter(
                        "emporium.import.rows", "outcome", outcome.name().toLowerCase(Locale.ROOT))
                .increment(count));
    }
}
