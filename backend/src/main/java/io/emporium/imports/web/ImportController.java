package io.emporium.imports.web;

import io.emporium.imports.application.ImportService;
import io.emporium.imports.domain.ImportJob;
import io.emporium.imports.domain.ImportJobOverview;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.web.PageResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/imports")
class ImportController {

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ImportService imports;

    ImportController(ImportService imports) {
        this.imports = imports;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ImportJobResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean strict,
            Principal principal)
            throws IOException {
        ImportJob job = imports.validate(file.getOriginalFilename(), file.getBytes(), strict, principal.getName());
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(job.id())
                .toUri();
        return ResponseEntity.created(location).body(ImportJobResponse.from(job));
    }

    @GetMapping
    PageResponse<ImportJobOverview> history(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(imports.history(new PageQuery(page, size)), overview -> overview);
    }

    @GetMapping("/{id}")
    ImportJobResponse get(@PathVariable UUID id) {
        return ImportJobResponse.from(imports.get(id));
    }

    @PostMapping("/{id}/apply")
    ImportJobResponse apply(@PathVariable UUID id, Principal principal) {
        return ImportJobResponse.from(imports.apply(id, principal.getName()));
    }

    @GetMapping("/{id}/report.csv")
    ResponseEntity<byte[]> report(@PathVariable UUID id) {
        ImportJob job = imports.get(id);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("import-" + id + "-report.csv")
                                .build()
                                .toString())
                .body(ImportReportCsv.render(job));
    }
}
