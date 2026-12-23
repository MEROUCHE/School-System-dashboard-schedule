package com.smug.school;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class StaffingContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void class_students_and_staffing_rows_expose_frontend_fields() throws Exception {
        Long yearId = createAcademicYear("2040-2041", "2040-09-01", "2041-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long subjectId = createSubject("C12_MATH", "C12 Mathematics");
        Long curriculumId = createCurriculum(levelId, streamId, subjectId, "5.0", 4);
        Long classId = createClass("C12 Class A", levelId, streamId, yearId, 30);
        Long studentId = createStudent("C12", "Student");
        Long teacherId = createTeacher("C12", "Teacher", "c12.teacher@school.dz", subjectId);
        Long enrollmentId = null;
        Long assignmentId = null;

        try {
            enrollmentId = createEnrollment(studentId, classId, "ACTIVE");

            mockMvc.perform(get("/api/v1/classes/{id}/students", classId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].enrollmentId").value(enrollmentId))
                    .andExpect(jsonPath("$[0].id").value(studentId))
                    .andExpect(jsonPath("$[0].firstName").value("C12"))
                    .andExpect(jsonPath("$[0].lastName").value("Student"));

            mockMvc.perform(get("/api/v1/classes/{id}/staffing", classId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].subject.code").value("C12_MATH"))
                    .andExpect(jsonPath("$[0].coefficient").value(5.0))
                    .andExpect(jsonPath("$[0].weeklyHours").value(4))
                    .andExpect(jsonPath("$[0].assignmentId").value(nullValue()))
                    .andExpect(jsonPath("$[0].assignedTeacher").value(nullValue()));

            assignmentId = createAssignment(teacherId, classId, subjectId);

            mockMvc.perform(get("/api/v1/classes/{id}/staffing", classId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].subject.code").value("C12_MATH"))
                    .andExpect(jsonPath("$[0].coefficient").value(5.0))
                    .andExpect(jsonPath("$[0].weeklyHours").value(4))
                    .andExpect(jsonPath("$[0].assignmentId").value(assignmentId))
                    .andExpect(jsonPath("$[0].assignedTeacher.id").value(teacherId));
        } finally {
            deleteIfExists("/api/v1/teaching-assignments/", assignmentId);
            deleteIfExists("/api/v1/enrollments/", enrollmentId);
            deleteIfExists("/api/v1/students/", studentId);
            deleteIfExists("/api/v1/teachers/", teacherId);
            deleteIfExists("/api/v1/classes/", classId);
            deleteIfExists("/api/v1/curriculum/", curriculumId);
            deleteIfExists("/api/v1/subjects/", subjectId);
            deleteIfExists("/api/v1/academic-years/", yearId);
        }
    }

    @Test
    void students_list_exposes_active_class_and_filters_by_class_and_status() throws Exception {
        Long year1 = createAcademicYear("2041-2042", "2041-09-01", "2042-06-30");
        Long year2 = createAcademicYear("2042-2043", "2042-09-01", "2043-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");

        Long class1 = createClass("C12 Filter Class 1", levelId, streamId, year1, 30);
        Long class2 = createClass("C12 Filter Class 2", levelId, streamId, year2, 30);
        Long activeStudent = createStudent("C12Filter", "Active");
        Long leftStudent = createStudent("C12Filter", "Left");
        Long otherYearStudent = createStudent("C12Filter", "OtherYear");

        Long enr1 = null;
        Long enr2 = null;
        Long enr3 = null;
        try {
            enr1 = createEnrollment(activeStudent, class1, "ACTIVE");
            enr2 = createEnrollment(leftStudent, class1, "LEFT");
            enr3 = createEnrollment(otherYearStudent, class2, "ACTIVE");

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter")
                            .param("classId", class1.toString())
                            .param("status", "ACTIVE")
                            .param("academicYearId", year1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].id").value(activeStudent))
                    .andExpect(jsonPath("$.content[0].activeClass.id").value(class1))
                    .andExpect(jsonPath("$.content[0].activeClass.name").value("C12 Filter Class 1"))
                    .andExpect(jsonPath("$.content[0].activeClass.academicYearId").value(year1))
                    .andExpect(jsonPath("$.content[0].activeClass.academicYearLabel").value("2041-2042"));

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter")
                            .param("classId", class1.toString())
                            .param("status", "LEFT"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].id").value(leftStudent))
                    .andExpect(jsonPath("$.content[0].activeClass").value(nullValue()));

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter")
                            .param("classId", class2.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].id").value(otherYearStudent))
                    .andExpect(jsonPath("$.content[0].activeClass.id").value(class2));

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter")
                            .param("status", "ACTIVE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(2))
                    .andExpect(jsonPath("$.content[*].id", hasItem(activeStudent.intValue())))
                    .andExpect(jsonPath("$.content[*].id", hasItem(otherYearStudent.intValue())));

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter")
                            .param("academicYearId", year2.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass".formatted(activeStudent), hasItem(nullValue())))
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass.id".formatted(otherYearStudent), hasItem(class2.intValue())))
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass".formatted(leftStudent), hasItem(nullValue())));

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter")
                            .param("academicYearId", year1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass.id".formatted(activeStudent), hasItem(class1.intValue())))
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass".formatted(otherYearStudent), hasItem(nullValue())))
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass".formatted(leftStudent), hasItem(nullValue())));

            mockMvc.perform(get("/api/v1/students")
                            .param("search", "C12Filter"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass".formatted(activeStudent), hasItem(nullValue())))
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass.id".formatted(otherYearStudent), hasItem(class2.intValue())))
                    .andExpect(jsonPath("$.content[?(@.id==%d)].activeClass".formatted(leftStudent), hasItem(nullValue())));

            mockMvc.perform(get("/api/v1/students").param("status", "NOT_A_STATUS"))
                    .andExpect(status().isBadRequest());
        } finally {
            deleteIfExists("/api/v1/enrollments/", enr1);
            deleteIfExists("/api/v1/enrollments/", enr2);
            deleteIfExists("/api/v1/enrollments/", enr3);
            deleteIfExists("/api/v1/students/", activeStudent);
            deleteIfExists("/api/v1/students/", leftStudent);
            deleteIfExists("/api/v1/students/", otherYearStudent);
            deleteIfExists("/api/v1/classes/", class1);
            deleteIfExists("/api/v1/classes/", class2);
            deleteIfExists("/api/v1/academic-years/", year1);
            deleteIfExists("/api/v1/academic-years/", year2);
        }
    }

    @Test
    void teachers_list_scopes_weekly_hours_and_classes_count_to_one_academic_year() throws Exception {
        Long year1 = createAcademicYear("2043-2044", "2043-09-01", "2044-06-30");
        Long year2 = createAcademicYear("2044-2045", "2044-09-01", "2045-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long subjectId = createSubject("C12_PHYS", "C12 Physics");
        Long curriculumId = createCurriculum(levelId, streamId, subjectId, "4.0", 5);

        Long class1 = createClass("C12 Load Class 1", levelId, streamId, year1, 30);
        Long class2 = createClass("C12 Load Class 2", levelId, streamId, year1, 30);
        Long class3 = createClass("C12 Load Class 3", levelId, streamId, year2, 30);
        Long teacherId = createTeacher("C12", "LoadTeacher", "c12.load@school.dz", subjectId);

        Long assignment1 = null;
        Long assignment2 = null;
        Long assignment3 = null;
        try {
            assignment1 = createAssignment(teacherId, class1, subjectId);
            assignment2 = createAssignment(teacherId, class2, subjectId);
            assignment3 = createAssignment(teacherId, class3, subjectId);

            mockMvc.perform(get("/api/v1/teachers")
                            .param("subjectId", subjectId.toString())
                            .param("academicYearId", year1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].id").value(teacherId))
                    .andExpect(jsonPath("$.content[0].subject.code").value("C12_PHYS"))
                    .andExpect(jsonPath("$.content[0].weeklyHours").value(10))
                    .andExpect(jsonPath("$.content[0].classesCount").value(2));

            mockMvc.perform(get("/api/v1/teachers")
                            .param("subjectId", subjectId.toString())
                            .param("academicYearId", year2.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].weeklyHours").value(5))
                    .andExpect(jsonPath("$.content[0].classesCount").value(1));

            mockMvc.perform(get("/api/v1/teachers")
                            .param("subjectId", subjectId.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].weeklyHours").value(5))
                    .andExpect(jsonPath("$.content[0].classesCount").value(1));

            mockMvc.perform(get("/api/v1/teachers/{id}", teacherId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.weeklyHours").value(5))
                    .andExpect(jsonPath("$.classesCount").value(1));
        } finally {
            deleteIfExists("/api/v1/teaching-assignments/", assignment1);
            deleteIfExists("/api/v1/teaching-assignments/", assignment2);
            deleteIfExists("/api/v1/teaching-assignments/", assignment3);
            deleteIfExists("/api/v1/teachers/", teacherId);
            deleteIfExists("/api/v1/classes/", class1);
            deleteIfExists("/api/v1/classes/", class2);
            deleteIfExists("/api/v1/classes/", class3);
            deleteIfExists("/api/v1/curriculum/", curriculumId);
            deleteIfExists("/api/v1/subjects/", subjectId);
            deleteIfExists("/api/v1/academic-years/", year1);
            deleteIfExists("/api/v1/academic-years/", year2);
        }
    }

    @Test
    void staffing_overview_returns_year_scoped_coverage() throws Exception {
        Long year1 = createAcademicYear("2045-2046", "2045-09-01", "2046-06-30");
        Long year2 = createAcademicYear("2046-2047", "2046-09-01", "2047-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long mathId = createSubject("C12_OV_MATH", "C12 Overview Math");
        Long physId = createSubject("C12_OV_PHYS", "C12 Overview Physics");
        Long mathCurriculum = createCurriculum(levelId, streamId, mathId, "5.0", 5);
        Long physCurriculum = createCurriculum(levelId, streamId, physId, "4.0", 4);

        Long class1 = createClass("C12 Overview A", levelId, streamId, year1, 30);
        Long class2 = createClass("C12 Overview B", levelId, streamId, year1, 30);
        Long class3 = createClass("C12 Overview C", levelId, streamId, year2, 30);
        Long mathTeacher = createTeacher("C12", "MathTeacher", "c12.ov.math@school.dz", mathId);
        Long physTeacher = createTeacher("C12", "PhysTeacher", "c12.ov.phys@school.dz", physId);

        Long assignment1 = null;
        Long assignment2 = null;
        Long assignment3 = null;
        try {
            assignment1 = createAssignment(mathTeacher, class1, mathId);
            assignment2 = createAssignment(physTeacher, class1, physId);
            assignment3 = createAssignment(mathTeacher, class2, mathId);

            mockMvc.perform(get("/api/v1/staffing/overview")
                            .param("academicYearId", year1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.academicYearId").value(year1))
                    .andExpect(jsonPath("$.academicYearLabel").value("2045-2046"))
                    .andExpect(jsonPath("$.classesCount").value(2))
                    .andExpect(jsonPath("$.requiredSubjectsCount").value(4))
                    .andExpect(jsonPath("$.staffedSubjectsCount").value(3))
                    .andExpect(jsonPath("$.missingSubjectsCount").value(1))
                    .andExpect(jsonPath("$.fullyStaffedClassesCount").value(1))
                    .andExpect(jsonPath("$.classesWithMissingTeachersCount").value(1))
                    .andExpect(jsonPath("$.classes", hasSize(2)))
                    .andExpect(jsonPath("$.classes[?(@.id==%d)].fullyStaffed".formatted(class1), hasItem(true)))
                    .andExpect(jsonPath("$.classes[?(@.id==%d)].missingSubjects".formatted(class1), hasItem(hasSize(0))))
                    .andExpect(jsonPath("$.classes[?(@.id==%d)].fullyStaffed".formatted(class2), hasItem(false)))
                    .andExpect(jsonPath("$.classes[?(@.id==%d)].staffedSubjectsCount".formatted(class2), hasItem(1)))
                    .andExpect(jsonPath("$.classes[?(@.id==%d)].missingSubjectsCount".formatted(class2), hasItem(1)))
                    .andExpect(jsonPath("$.classes[?(@.id==%d)].missingSubjects[0].code".formatted(class2), hasItem("C12_OV_PHYS")));

            mockMvc.perform(get("/api/v1/staffing/overview")
                            .param("academicYearId", year2.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.academicYearId").value(year2))
                    .andExpect(jsonPath("$.classesCount").value(1))
                    .andExpect(jsonPath("$.requiredSubjectsCount").value(2))
                    .andExpect(jsonPath("$.staffedSubjectsCount").value(0))
                    .andExpect(jsonPath("$.missingSubjectsCount").value(2))
                    .andExpect(jsonPath("$.fullyStaffedClassesCount").value(0))
                    .andExpect(jsonPath("$.classesWithMissingTeachersCount").value(1))
                    .andExpect(jsonPath("$.classes[0].id").value(class3));

            mockMvc.perform(get("/api/v1/staffing/overview"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.academicYearId").value(year2))
                    .andExpect(jsonPath("$.academicYearLabel").value("2046-2047"));

            mockMvc.perform(get("/api/v1/staffing/overview")
                            .param("academicYearId", "999999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value(containsString("Academic year not found")));
        } finally {
            deleteIfExists("/api/v1/teaching-assignments/", assignment1);
            deleteIfExists("/api/v1/teaching-assignments/", assignment2);
            deleteIfExists("/api/v1/teaching-assignments/", assignment3);
            deleteIfExists("/api/v1/teachers/", mathTeacher);
            deleteIfExists("/api/v1/teachers/", physTeacher);
            deleteIfExists("/api/v1/classes/", class1);
            deleteIfExists("/api/v1/classes/", class2);
            deleteIfExists("/api/v1/classes/", class3);
            deleteIfExists("/api/v1/curriculum/", mathCurriculum);
            deleteIfExists("/api/v1/curriculum/", physCurriculum);
            deleteIfExists("/api/v1/subjects/", mathId);
            deleteIfExists("/api/v1/subjects/", physId);
            deleteIfExists("/api/v1/academic-years/", year1);
            deleteIfExists("/api/v1/academic-years/", year2);
        }
    }

    private Long getFirstId(String url) throws Exception {
        MvcResult result = mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get(0).get("id").asLong();
    }

    private Long createAcademicYear(String label, String startDate, String endDate) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/academic-years")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"label":"%s","startDate":"%s","endDate":"%s"}
                                """.formatted(label, startDate, endDate)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createSubject(String code, String name) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/subjects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","name":"%s"}
                                """.formatted(code, name)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createCurriculum(Long levelId, Long streamId, Long subjectId, String coefficient, int weeklyHours)
            throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/curriculum")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"levelId":%d,"streamId":%d,"subjectId":%d,"coefficient":%s,"weeklyHours":%d}
                                """.formatted(levelId, streamId, subjectId, coefficient, weeklyHours)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createClass(String name, Long levelId, Long streamId, Long yearId, int capacity) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/classes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","levelId":%d,"streamId":%d,"academicYearId":%d,"capacity":%d}
                                """.formatted(name, levelId, streamId, yearId, capacity)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createStudent(String firstName, String lastName) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"%s"}
                                """.formatted(firstName, lastName)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createTeacher(String firstName, String lastName, String email, Long subjectId) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/teachers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"%s","email":"%s","subjectId":%d,"maxHoursPerDay":5}
                                """.formatted(firstName, lastName, email, subjectId)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createEnrollment(Long studentId, Long classId, String status) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":%d,"classId":%d,"status":"%s"}
                                """.formatted(studentId, classId, status)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createAssignment(Long teacherId, Long classId, Long subjectId) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/teaching-assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teacherId":%d,"classId":%d,"subjectId":%d}
                                """.formatted(teacherId, classId, subjectId)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private void deleteIfExists(String basePath, Long id) throws Exception {
        if (id != null) {
            mockMvc.perform(delete(basePath + id));
        }
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
