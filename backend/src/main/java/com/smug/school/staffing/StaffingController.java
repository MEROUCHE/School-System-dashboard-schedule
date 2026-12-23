package com.smug.school.staffing;

import com.smug.school.staffing.dto.StaffingOverviewResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staffing")
public class StaffingController {

    private final StaffingService service;

    public StaffingController(StaffingService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public StaffingOverviewResponse overview(@RequestParam(required = false) Long academicYearId) {
        return service.getOverview(academicYearId);
    }
}
