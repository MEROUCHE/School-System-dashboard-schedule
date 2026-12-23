package com.smug.school.teacher;

import com.smug.school.common.PageResponse;
import com.smug.school.teacher.dto.TeacherRequest;
import com.smug.school.teacher.dto.TeacherResponse;
import com.smug.school.teachingassignment.dto.TeachingAssignmentResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/teachers")
public class TeacherController {

    private final TeacherService service;

    public TeacherController(TeacherService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<TeacherResponse> list(
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long academicYearId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return service.findAll(subjectId, academicYearId, pageable);
    }

    @GetMapping("/{id}")
    public TeacherResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/{id}/assignments")
    public List<TeachingAssignmentResponse> getAssignments(@PathVariable Long id) {
        return service.getAssignments(id);
    }

    @PostMapping
    public ResponseEntity<TeacherResponse> create(@Valid @RequestBody TeacherRequest request) {
        TeacherResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public TeacherResponse update(@PathVariable Long id, @Valid @RequestBody TeacherRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
