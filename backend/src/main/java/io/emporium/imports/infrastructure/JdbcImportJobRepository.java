package io.emporium.imports.infrastructure;

import io.emporium.imports.domain.ImportCounts;
import io.emporium.imports.domain.ImportJob;
import io.emporium.imports.domain.ImportJobOverview;
import io.emporium.imports.domain.ImportJobRepository;
import io.emporium.imports.domain.ImportReport;
import io.emporium.imports.domain.ImportStatus;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.infrastructure.DatabaseTime;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcImportJobRepository implements ImportJobRepository {

    private static final String COLUMNS = "id, file_name, file_size, file_sha256, strict, status, counts, report, "
            + "created_by, created_at, applied_by, applied_at";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcImportJobRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public void insert(ImportJob job, byte[] content) {
        jdbc.sql("""
                        INSERT INTO import_jobs (id, file_name, file_size, file_sha256, content, strict, status, counts,
                                                 report, created_by, created_at, applied_by, applied_at)
                        VALUES (:id, :fileName, :fileSize, :sha256, :content, :strict, :status, CAST(:counts AS jsonb),
                                CAST(:report AS jsonb), :createdBy, :createdAt, :appliedBy, :appliedAt)
                        """).paramSource(parameters(job).addValue("content", content)).update();
    }

    @Override
    public Optional<ImportJob> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM import_jobs WHERE id = :id")
                .param("id", id)
                .query(this::job)
                .optional();
    }

    @Override
    public Optional<ImportJob> lockById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM import_jobs WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(this::job)
                .optional();
    }

    @Override
    public byte[] content(UUID id) {
        return jdbc.sql("SELECT content FROM import_jobs WHERE id = :id")
                .param("id", id)
                .query(byte[].class)
                .single();
    }

    @Override
    public void update(ImportJob job) {
        jdbc.sql("""
                        UPDATE import_jobs
                           SET status = :status, counts = CAST(:counts AS jsonb), report = CAST(:report AS jsonb),
                               applied_by = :appliedBy, applied_at = :appliedAt
                         WHERE id = :id
                        """).paramSource(parameters(job)).update();
    }

    @Override
    public Page<ImportJobOverview> list(PageQuery page) {
        long total =
                jdbc.sql("SELECT count(*) FROM import_jobs").query(Long.class).single();
        List<ImportJobOverview> items = jdbc.sql("""
                        SELECT id, file_name, file_size, strict, status, counts, created_by, created_at, applied_by,
                               applied_at
                          FROM import_jobs
                         ORDER BY created_at DESC, id
                         LIMIT :limit OFFSET :offset
                        """)
                .param("limit", page.size())
                .param("offset", page.offset())
                .query(this::overview)
                .list();
        return Page.of(items, page, total);
    }

    private ImportJob job(ResultSet rs, int rowNum) throws SQLException {
        return new ImportJob(
                rs.getObject("id", UUID.class),
                rs.getString("file_name"),
                rs.getLong("file_size"),
                rs.getString("file_sha256"),
                rs.getBoolean("strict"),
                ImportStatus.valueOf(rs.getString("status")),
                json.readValue(rs.getString("report"), ImportReport.class),
                rs.getString("created_by"),
                DatabaseTime.instant(rs, "created_at"),
                rs.getString("applied_by"),
                DatabaseTime.nullableInstant(rs, "applied_at"));
    }

    private ImportJobOverview overview(ResultSet rs, int rowNum) throws SQLException {
        ImportStatus status = ImportStatus.valueOf(rs.getString("status"));
        ImportCounts counts = json.readValue(rs.getString("counts"), ImportCounts.class);
        boolean strict = rs.getBoolean("strict");
        return new ImportJobOverview(
                rs.getObject("id", UUID.class),
                rs.getString("file_name"),
                rs.getLong("file_size"),
                strict,
                status,
                counts,
                status == ImportStatus.VALIDATED && !(strict && counts.rejected() > 0),
                rs.getString("created_by"),
                DatabaseTime.instant(rs, "created_at"),
                rs.getString("applied_by"),
                DatabaseTime.nullableInstant(rs, "applied_at"));
    }

    private MapSqlParameterSource parameters(ImportJob job) {
        return new MapSqlParameterSource()
                .addValue("id", job.id())
                .addValue("fileName", job.fileName())
                .addValue("fileSize", job.fileSize())
                .addValue("sha256", job.sha256())
                .addValue("strict", job.strict())
                .addValue("status", job.status().name())
                .addValue("counts", json.writeValueAsString(job.counts()))
                .addValue("report", json.writeValueAsString(job.report()))
                .addValue("createdBy", job.createdBy())
                .addValue("createdAt", DatabaseTime.toDatabase(job.createdAt()))
                .addValue("appliedBy", job.appliedBy())
                .addValue("appliedAt", DatabaseTime.toDatabase(job.appliedAt()), Types.TIMESTAMP_WITH_TIMEZONE);
    }
}
