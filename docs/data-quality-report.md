# Data quality report: the example catalogue file

This report lists every problem found in `samples/products.csv`, the example catalogue file downloaded on
6 November 2026, and states exactly how the importer treats each one. The automated test
`SampleCatalogImportIT` imports this exact file and asserts the outcome of every line listed here, so the
report and the code cannot drift apart silently.

## The file itself

| Property | Finding | Treatment |
|---|---|---|
| Encoding | UTF-8 without a byte order mark; contains non-ASCII characters (`—`, `™`) | Decoded strictly as UTF-8; a byte order mark would be skipped; invalid UTF-8 rejects the file |
| Line endings | CRLF, and the last record has no line ending | Both accepted (CRLF, LF and CR are all valid record separators) |
| Quoting | RFC 4180 quoting with embedded commas and doubled quotes | Parsed by a streaming RFC 4180 reader |
| Header | `name,sku,description,category,price,stock,weight_kg` | All seven columns are required; names are matched case-insensitively and ignoring surrounding spaces |
| Size | 98 physical lines: one header and 97 data records, two of them empty | Well within the limits (5 MB, 10,000 data rows) |

Line numbers below are physical line numbers in the file, with the header on line 1.

## Problems, row by row

| Line | SKU | Problem | Outcome | Reason given in the report |
|---:|---|---|---|---|
| 2 | RS-001 | The same SKU appears again on line 36 with a new description, price and stock | Superseded (warning) | SKU RS-001 appears again on line 36 with different values; the last occurrence in the file wins |
| 4 | WM-042 | Price written as `$29.99` | Imported at 29.99 (warning) | the leading $ was removed; all prices are in USD |
| 7 | YM-015 | Price written as the word `free` | Rejected | price must be a decimal amount such as 19.99 (use 0.00 for a free product) |
| 11 | BS-021 | First of three rows for this SKU; line 89 repeats it exactly | Superseded (warning) | SKU BS-021 appears again on line 89 with identical values; that later row is the one applied |
| 16 | DL-007 | Negative stock `-5` | Rejected | stock must be zero or greater |
| 20 | XS-001 | The name is a script tag: `<script>alert('xss')</script>` | Rejected | name must be plain text; HTML or other markup is not allowed |
| 25 | HD-099 | Empty name | Rejected | name is required |
| 29 | SQL-001 | Name is the SQL text `Robert'); DROP TABLE products;--` | Imported unchanged | None: it is ordinary text, stored through bound parameters |
| 31 | WB-033 | Description contains `—` and `™` | Imported unchanged | None: stored and returned as UTF-8 |
| 36 | RS-001 | Second row for RS-001, reads as an intended update (`Updated lightweight shoes — now with better arch support`, 94.99, stock 120) | Applied (this row wins) | None |
| 41 | WS-001 | Name is five spaces | Rejected | name is required |
| 47 | MB-001 | Price `0.00` | Imported (warning) | price is 0.00, so the product is sold free of charge |
| 50 | GK-088 | Missing `weight_kg` | Imported without a weight (warning) | weight_kg is empty, so shipping cannot be calculated for this product |
| 51 | VC-001 | Stock `0` | Imported, shown as out of stock | None: zero stock is valid |
| 52 | GC-025 | Missing category; stock `99999`; weight `0` (a digital gift card) | Imported under `Uncategorized` (warning) | category is empty, so the product is filed under Uncategorized |
| 53 | CI-001 | Quoted name containing a comma: `Comma, In Product Name` | Imported unchanged | None |
| 55 | RS-050 | Same name as RS-001 (`Running Shoes`) with a different SKU | Imported | None: names are not identifiers; the SKU is |
| 56 | BS-021 | Second row for BS-021 with a different description, price and stock | Superseded (warning) | SKU BS-021 appears again on line 89 with different values; the last occurrence in the file wins |
| 59 | QI-001 | Quoted name with escaped quotes: `Quote "Inside" Name` | Imported unchanged | None |
| 62 | (none) | Completely empty row `,,,,,,` | Skipped | Blank row |
| 63 | (none) | Completely empty row `,,,,,,` | Skipped | Blank row |
| 68 | BS-099 | Same name as BS-021 (`Bluetooth Speaker`) with a different SKU | Imported | None: names are not identifiers |
| 89 | BS-021 | Third row for BS-021, identical to line 11 | Applied (this row wins) | None |

Every other line (68 lines) is clean and imports as a new product.

## Totals

| | First import into an empty catalogue | Importing the same file again |
|---|---:|---:|
| Data rows | 97 | 97 |
| Created | 87 | 0 |
| Updated | 0 | 0 |
| Unchanged | 0 | 87 |
| Superseded | 3 | 3 |
| Rejected | 5 | 5 |
| Blank rows skipped | 2 | 2 |
| Warnings | 7 | 7 |

The second import changes nothing and does not increase any product version, which is what makes the import
idempotent. One caveat is recorded in [KNOWN_ISSUES.md](../KNOWN_ISSUES.md): stock in the file is an absolute
count, so re-importing after a sale restores the stock level of the file.

In strict mode (all rows or none) the same file is reported identically but cannot be applied, because five
rows are rejected.

## The policies behind these outcomes

- **Repeated SKUs.** Rows are grouped by normalised SKU (trimmed and upper-cased). The last occurrence in the
  file wins and earlier occurrences are reported as superseded, with a message saying whether they were
  identical or different. Applying only the final row per SKU means a re-import never flips a product through
  intermediate states. If the last occurrence is rejected, the SKU is left unchanged rather than falling back
  to an older row.
- **Currency symbols.** The catalogue has a single currency (USD), so a leading `$` is unambiguous and removed
  with a warning. Any other symbol, a thousands separator or a word is rejected, because guessing would
  silently change prices.
- **Zero prices** are allowed (promotions, free samples) but flagged, because they are often mistakes.
- **Missing weight** is allowed because not every product ships (gift cards, downloads), and flagged because
  shipping cannot be priced without it.
- **Missing category** is filed under `Uncategorized` with a warning rather than rejected, so a valid product is
  not lost over classification; a merchandiser can recategorise it.
- **Negative stock** is rejected rather than clamped to zero; it usually means a back-order or an export bug at
  the source, and the importer should not invent a number.
- **Markup in text** (anything that looks like an HTML tag in a name, description or category) is a data error
  at the source and is rejected. Independently, the UI renders all text as text and the application sends a
  strict Content-Security-Policy, so markup that reaches the database by another route still cannot execute.
- **SQL-looking text** is just text. All SQL uses bound parameters; a test stores this exact name and checks that
  the `products` table is intact.
- **Blank rows** are skipped and counted, not treated as errors.
- **Archived products.** A row whose SKU belongs to an archived product is rejected with an explanation;
  restoring a product is a deliberate administrative act, not a side effect of a file.

Values that are rejected stay in the downloadable issue report (`GET /api/v1/imports/{id}/report.csv`). Cells
that start with `=`, `+`, `-` or `@` are prefixed with an apostrophe there, so opening the report in a
spreadsheet cannot execute a formula.
