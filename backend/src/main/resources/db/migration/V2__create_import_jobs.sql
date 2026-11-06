CREATE TABLE import_jobs (
    id          uuid         PRIMARY KEY,
    file_name   varchar(255) NOT NULL,
    file_size   bigint       NOT NULL,
    file_sha256 char(64)     NOT NULL,
    content     bytea        NOT NULL,
    strict      boolean      NOT NULL,
    status      varchar(16)  NOT NULL,
    counts      jsonb        NOT NULL,
    report      jsonb        NOT NULL,
    created_by  varchar(100) NOT NULL,
    created_at  timestamptz  NOT NULL,
    applied_by  varchar(100),
    applied_at  timestamptz,
    CONSTRAINT import_jobs_status_valid CHECK (status IN ('VALIDATED', 'APPLIED', 'REJECTED')),
    CONSTRAINT import_jobs_applied_consistently CHECK ((status = 'APPLIED') = (applied_at IS NOT NULL))
);

CREATE INDEX import_jobs_created_at_idx ON import_jobs (created_at DESC);
