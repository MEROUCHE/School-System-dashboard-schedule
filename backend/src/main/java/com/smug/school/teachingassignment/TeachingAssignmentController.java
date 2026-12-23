package com.smug.school.teachingassignment;

import com.smug.school.common.PageResponse;
import com.smug.school.teachingassignment.dto.TeachingAssignmentRequest;
import com.smug.school.teachingassignment.dto.TeachingAssignmentResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/teaching-assignments")
public class TeachingAssignmentController {

    private final TeachingAssignmentService service;

    public TeachingAssignmentController(TeachingAssignmentService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<TeachingAssignmentResponse> list(
            @RequestParam(required = false) Long classId,
            @RequestParam(required = false) Long teacherId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return service.findAll(classId, teacherId, pageable);
    }

    @GetMapping("/{id}")
    public TeachingAssignmentResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    public ResponseEntity<TeachingAssignmentResponse> create(@Valid @RequestBody TeachingAssignmentRequest request) {
        TeachingAssignmentResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public TeachingAssignmentResponse update(
            @PathVariable Long id,
            @Valid @RequestBody TeachingAssignmentRequest request
    ) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
