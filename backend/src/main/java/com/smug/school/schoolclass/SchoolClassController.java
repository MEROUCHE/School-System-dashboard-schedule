package com.smug.school.schoolclass;

import com.smug.school.common.PageResponse;
import com.smug.school.schoolclass.dto.ClassStaffingItemResponse;
import com.smug.school.schoolclass.dto.ClassStudentResponse;
import com.smug.school.schoolclass.dto.SchoolClassRequest;
import com.smug.school.schoolclass.dto.SchoolClassResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/classes")
public class SchoolClassController {

    private final SchoolClassService service;

    public SchoolClassController(SchoolClassService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<SchoolClassResponse> list(
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) Long levelId,
            @RequestParam(required = false) Long streamId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return service.findAll(academicYearId, levelId, streamId, pageable);
    }

    @GetMapping("/{id}")
    public SchoolClassResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/{id}/students")
    public List<ClassStudentResponse> listActiveStudents(@PathVariable Long id) {
        return service.getActiveStudents(id);
    }

    @GetMapping("/{id}/staffing")
    public List<ClassStaffingItemResponse> getStaffing(@PathVariable Long id) {
        return service.getStaffing(id);
    }

    @PostMapping
    public ResponseEntity<SchoolClassResponse> create(@Valid @RequestBody SchoolClassRequest request) {
        SchoolClassResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public SchoolClassResponse update(@PathVariable Long id, @Valid @RequestBody SchoolClassRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
