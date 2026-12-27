package io.emporium.imports.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.emporium.support.DatabaseCleaner;
import io.emporium.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@IntegrationTest
class SampleCatalogImportIT {

    private static final Path SAMPLE = Path.of("..", "samples", "products.csv");
    private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

    private static final Map<Integer, String> EXPECTED_OUTCOMES = Map.of(
            2, "SUPERSEDED",
            7, "REJECTED",
            11, "SUPERSEDED",
            16, "REJECTED",
            20, "REJECTED",
            25, "REJECTED",
            41, "REJECTED",
            56, "SUPERSEDED",
            62, "SKIPPED",
            63, "SKIPPED");

    private static final Map<Integer, String> EXPECTED_ISSUES = Map.ofEntries(
            Map.entry(
                    2,
                    "WARNING DUPLICATE_SKU sku: SKU RS-001 appears again on line 36 with different values; "
                            + "the last occurrence in the file wins"),
            Map.entry(4, "WARNING CURRENCY_SYMBOL_REMOVED price: the leading $ was removed; all prices are in USD"),
            Map.entry(
                    7,
                    "ERROR INVALID_NUMBER price: price must be a decimal amount such as 19.99 "
                            + "(use 0.00 for a free product)"),
            Map.entry(
                    11,
                    "WARNING DUPLICATE_SKU sku: SKU BS-021 appears again on line 89 with identical values; "
                            + "that later row is the one applied"),
            Map.entry(16, "ERROR INVALID_VALUE stock: stock must be zero or greater"),
            Map.entry(20, "ERROR INVALID_VALUE name: name must be plain text; HTML or other markup is not allowed"),
            Map.entry(25, "ERROR INVALID_VALUE name: name is required"),
            Map.entry(41, "ERROR INVALID_VALUE name: name is required"),
            Map.entry(47, "WARNING ZERO_PRICE price: price is 0.00, so the product is sold free of charge"),
            Map.entry(
                    50,
                    "WARNING WEIGHT_MISSING weight_kg: weight_kg is empty, so shipping cannot be calculated "
                            + "for this product"),
            Map.entry(
                    52,
                    "WARNING CATEGORY_DEFAULTED category: category is empty, so the product is filed under "
                            + "Uncategorized"),
            Map.entry(
                    56,
                    "WARNING DUPLICATE_SKU sku: SKU BS-021 appears again on line 89 with different values; "
                            + "the last occurrence in the file wins"));

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    @Test
    void theExampleFileIsReportedRowByRowBeforeAnythingIsWritten() throws Exception {
        String job = upload(false)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.canApply").value(true))
                .andExpect(jsonPath("$.fileIssues").isEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(counts(job)).isEqualTo(counts(97, 87, 0, 0, 3, 5, 2, 7));
        assertThat(outcomes(job))
                .hasSize(97)
                .allSatisfy((line, outcome) -> assertThat(outcome)
                        .as("line %d", line)
                        .isEqualTo(EXPECTED_OUTCOMES.getOrDefault(line, "CREATE")));
        assertThat(issues(job)).isEqualTo(new TreeMap<>(EXPECTED_ISSUES));
        assertThat(productCount()).isZero();
    }

    @Test
    void applyingTheExampleFileStoresEachProductExactlyAsDocumented() throws Exception {
        String id = id(upload(false));

        mvc.perform(post("/api/v1/imports/{id}/apply", id).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.appliedBy").value("admin"))
                .andExpect(jsonPath("$.counts.create").value(87));

        assertThat(productCount()).isEqualTo(87);
        assertThat(product("RS-001"))
                .containsEntry("price", "94.99")
                .containsEntry("stock", 120)
                .containsEntry("description", "Updated lightweight shoes — now with better arch support");
        assertThat(product("BS-021"))
                .containsEntry("price", "59.99")
                .containsEntry("stock", 110)
                .containsEntry("weight", "0.800")
                .containsEntry("description", "Portable waterproof speaker, 10W, 12hr battery");
        assertThat(product("WM-042")).containsEntry("price", "29.99");
        assertThat(product("MB-001")).containsEntry("price", "0.00");
        assertThat(product("VC-001")).containsEntry("stock", 0);
        assertThat(product("GK-088")).containsEntry("weight", null);
        assertThat(product("GC-025"))
                .containsEntry("category", "Uncategorized")
                .containsEntry("stock", 99999)
                .containsEntry("weight", "0.000");
        assertThat(product("SQL-001")).containsEntry("name", "Robert'); DROP TABLE products;--");
        assertThat(product("CI-001")).containsEntry("name", "Comma, In Product Name");
        assertThat(product("QI-001")).containsEntry("name", "Quote \"Inside\" Name");
        assertThat(product("WB-033"))
                .containsEntry("description", "Stainless steel, 1L — keeps drinks cold for 24hrs™");
        assertThat(jdbc.sql("SELECT count(*) FROM products WHERE sku IN ('YM-015','DL-007','XS-001','HD-099','WS-001')")
                        .query(Long.class)
                        .single())
                .isZero();

        mvc.perform(post("/api/v1/imports/{id}/apply", id).with(ADMIN).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IMPORT_ALREADY_APPLIED"));
    }

    @Test
    void importingTheSameFileAgainChangesNothing() throws Exception {
        mvc.perform(post("/api/v1/imports/{id}/apply", id(upload(false)))
                        .with(ADMIN)
                        .with(csrf()))
                .andExpect(status().isOk());
        long versions =
                jdbc.sql("SELECT sum(version) FROM products").query(Long.class).single();

        String second = mvc.perform(post("/api/v1/imports/{id}/apply", id(upload(false)))
                        .with(ADMIN)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(counts(second)).isEqualTo(counts(97, 0, 0, 87, 3, 5, 2, 7));
        assertThat(jdbc.sql("SELECT sum(version) FROM products")
                        .query(Long.class)
                        .single())
                .isEqualTo(versions);
    }

    @Test
    void strictModeRefusesToApplyAFileWithRejectedRows() throws Exception {
        String id = id(upload(true).andExpect(jsonPath("$.canApply").value(false)));

        mvc.perform(post("/api/v1/imports/{id}/apply", id).with(ADMIN).with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IMPORT_HAS_ERRORS"));
        assertThat(productCount()).isZero();
    }

    @Test
    void offersTheIssuesAsADownloadableCsvThatSpreadsheetsCannotExecute() throws Exception {
        String id = id(upload(false));

        mvc.perform(get("/api/v1/imports/{id}/report.csv", id).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content()
                        .string(containsString(
                                "\"16\",\"DL-007\",\"REJECTED\",\"ERROR\",\"INVALID_VALUE\",\"stock\",\"'-5\","
                                        + "\"stock must be zero or greater\"")))
                .andExpect(content().string(containsString("\"20\",\"XS-001\",\"REJECTED\"")));
    }

    @Test
    void rejectsFilesWithoutTheRequiredColumnsAndKeepsThemInTheHistory() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "broken.csv", "text/csv", "title,sku\nShoes,RS-1\n".getBytes(StandardCharsets.UTF_8));
        String id = id(
                mvc.perform(multipart("/api/v1/imports").file(file).with(ADMIN).with(csrf()))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value("REJECTED"))
                        .andExpect(jsonPath("$.fileIssues[0].code").value("UNKNOWN_COLUMN"))
                        .andExpect(jsonPath("$.fileIssues[1].message").value("Required column 'name' is missing")));

        mvc.perform(post("/api/v1/imports/{id}/apply", id).with(ADMIN).with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IMPORT_REJECTED"));
        mvc.perform(get("/api/v1/imports").with(ADMIN))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].fileName").value("broken.csv"))
                .andExpect(jsonPath("$.items[0].canApply").value(false));
    }

    @Test
    void rejectsAFileWithNulCharactersAndSaysWhere() throws Exception {
        String csv = "name,sku,description,category,price,stock,weight_kg\nDesk\0Lamp,DL-1,,Home,1.00,1,1\n";
        MockMultipartFile file =
                new MockMultipartFile("file", "nul.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/v1/imports").file(file).with(ADMIN).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.fileIssues[0].code").value("MALFORMED_CSV"))
                .andExpect(jsonPath("$.fileIssues[0].message")
                        .value("Line 2: the file contains a NUL character; save it as UTF-8 text"));
    }

    @Test
    void onlyAdministratorsCanImport() throws Exception {
        mvc.perform(multipart("/api/v1/imports")
                        .file(sample())
                        .with(user("customer").roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    private ResultActions upload(boolean strict) throws Exception {
        return mvc.perform(multipart("/api/v1/imports")
                .file(sample())
                .param("strict", String.valueOf(strict))
                .with(ADMIN)
                .with(csrf()));
    }

    private static MockMultipartFile sample() throws Exception {
        return new MockMultipartFile("file", "products.csv", "text/csv", Files.readAllBytes(SAMPLE));
    }

    private static String id(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static Map<String, Integer> counts(String json) {
        return JsonPath.read(json, "$.counts");
    }

    private static Map<String, Integer> counts(
            int total, int create, int update, int unchanged, int superseded, int rejected, int skipped, int warnings) {
        return Map.of(
                "totalRows", total,
                "create", create,
                "update", update,
                "unchanged", unchanged,
                "superseded", superseded,
                "rejected", rejected,
                "skipped", skipped,
                "warnings", warnings);
    }

    private static Map<Integer, String> outcomes(String json) {
        List<Map<String, Object>> rows = JsonPath.read(json, "$.rows");
        Map<Integer, String> outcomes = new TreeMap<>();
        rows.forEach(row -> outcomes.put((Integer) row.get("line"), (String) row.get("outcome")));
        return outcomes;
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, String> issues(String json) {
        List<Map<String, Object>> rows = JsonPath.read(json, "$.rows[?(@.issues.length() > 0)]");
        Map<Integer, String> issues = new TreeMap<>();
        for (Map<String, Object> row : rows) {
            List<Map<String, Object>> rowIssues = (List<Map<String, Object>>) row.get("issues");
            assertThat(rowIssues).hasSize(1);
            Map<String, Object> issue = rowIssues.getFirst();
            issues.put(
                    (Integer) row.get("line"),
                    "%s %s %s: %s"
                            .formatted(
                                    issue.get("severity"),
                                    issue.get("code"),
                                    issue.get("column"),
                                    issue.get("message")));
        }
        return issues;
    }

    private long productCount() {
        return jdbc.sql("SELECT count(*) FROM products").query(Long.class).single();
    }

    private Map<String, Object> product(String sku) {
        return jdbc.sql("""
                        SELECT name, description, category, price::text AS price, stock, weight_kg::text AS weight
                          FROM products WHERE sku = :sku
                        """).param("sku", sku).query().singleRow();
    }
}
