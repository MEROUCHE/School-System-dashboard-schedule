package com.smug.school.curriculum;

import com.smug.school.common.PageResponse;
import com.smug.school.curriculum.dto.CurriculumRequest;
import com.smug.school.curriculum.dto.CurriculumResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/curriculum")
public class CurriculumController {

    private final CurriculumService service;

    public CurriculumController(CurriculumService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CurriculumResponse> list(
            @RequestParam(required = false) Long levelId,
            @RequestParam(required = false) Long streamId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return service.findAll(levelId, streamId, pageable);
    }

    @GetMapping("/{id}")
    public CurriculumResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    public ResponseEntity<CurriculumResponse> create(@Valid @RequestBody CurriculumRequest request) {
        CurriculumResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public CurriculumResponse update(@PathVariable Long id, @Valid @RequestBody CurriculumRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
