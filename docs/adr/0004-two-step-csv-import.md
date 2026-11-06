# 4. CSV import validates first and applies second

Status: Accepted, 6 November 2026

## Context

The example catalogue file contains duplicate SKUs, invalid prices, negative stock, markup in names, blank lines
and missing values. An administrator must see what will happen before the catalogue changes, and a bad file must
never leave the catalogue half updated by accident.

## Decision

- Uploading a file only validates it. The file, its report and its counts are stored as an import job with status
  `VALIDATED`. Nothing in the catalogue changes.
- Applying the job re-reads the stored file, plans the changes against the current catalogue and writes them in one
  transaction. A job can be applied once.
- Two modes: **partial** (the default) applies every valid row and reports the rest; **strict** refuses to apply
  if any row has an error.
- Every row gets one outcome: `CREATE`, `UPDATE`, `UNCHANGED`, `SUPERSEDED`, `REJECTED` or `SKIPPED`, with
  issues at `ERROR` or `WARNING` severity, the physical line number and the offending value.
- Duplicate SKUs: the last occurrence in the file wins and earlier ones are reported as superseded. If the last
  occurrence is invalid, that SKU is left unchanged rather than falling back to an older row.
- Unambiguous formatting is fixed with a warning: a leading `$` is removed and an empty category is filed under
  `Uncategorized`. Values with an unclear meaning are rejected: `free` as a price, a negative stock, markup in a
  name.
- The parser streams the file as strict UTF-8, follows RFC 4180 quoting and stops at 10,000 rows or 5 MB.
- The issue list can be downloaded as CSV, with cells that start with `=`, `+`, `-` or `@` escaped so that a
  spreadsheet does not run them as formulas.

## Alternatives considered

- **Import immediately and report afterwards**: simpler, but the administrator learns about problems after the
  catalogue already changed.
- **Reject the whole file on any error**: safe, but it blocks 87 good rows because of five bad ones. It is
  available as strict mode.
- **First occurrence wins** for duplicates: equally defensible; last wins matches how people append corrections to
  a spreadsheet. This is a question for the product owner.

## Consequences

Uploaded files are kept in the database for audit and re-application. Large catalogues would need object storage
and a background worker, which the job model already allows.
