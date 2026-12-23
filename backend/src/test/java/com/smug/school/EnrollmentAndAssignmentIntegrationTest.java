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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class EnrollmentAndAssignmentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ===================== ENROLLMENT TESTS =====================

    @Test
    void enrollment_crud_filters_history_and_class_active_students() throws Exception {
        Long year1 = createAcademicYear("2032-2033", "2032-09-01", "2033-06-30");
        Long year2 = createAcademicYear("2033-2034", "2033-09-01", "2034-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");

        Long class1 = createClass("1AS S1", levelId, streamId, year1, 30);
        Long class2 = createClass("2AS S1", levelId, streamId, year2, 30);
        Long student1 = createStudent("Nabil", "Ait");
        Long student2 = createStudent("Meriem", "Bensaid");

        Long enr1 = null;
        Long enr2 = null;
        Long enr3 = null;
        try {
            // Default status is ACTIVE
            enr1 = createEnrollment(student1, class1, null);
            mockMvc.perform(get("/api/v1/enrollments/{id}", enr1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.student.id").value(student1))
                    .andExpect(jsonPath("$.schoolClass.id").value(class1));

            // Second student enrolled as LEFT -> excluded from /classes/{id}/students
            enr2 = createEnrollment(student2, class1, "LEFT");

            // Filters on /api/v1/enrollments
            mockMvc.perform(get("/api/v1/enrollments")
                            .param("classId", class1.toString())
                            .param("status", "ACTIVE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", hasItem(enr1.intValue())))
                    .andExpect(jsonPath("$.content[*].id", not(hasItem(enr2.intValue()))));

            // Invalid enum status -> 400
            mockMvc.perform(get("/api/v1/enrollments").param("status", "INVALID"))
                    .andExpect(status().isBadRequest());

            // Active students of class1 -> only student1
            mockMvc.perform(get("/api/v1/classes/{id}/students", class1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id").value(student1));

            // Update enr1 status to PASSED and enroll student1 in year2
            mockMvc.perform(put("/api/v1/enrollments/{id}", enr1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"studentId": %d, "classId": %d, "status": "PASSED"}
                                    """.formatted(student1, class1)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PASSED"));

            enr3 = createEnrollment(student1, class2, "ACTIVE");

            // Student enrollment history across years
            mockMvc.perform(get("/api/v1/students/{id}/enrollments", student1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].schoolClass.academicYearLabel").value("2033-2034"))
                    .andExpect(jsonPath("$[1].schoolClass.academicYearLabel").value("2032-2033"));

            // BR-11: Cannot delete student or class with enrollments
            mockMvc.perform(delete("/api/v1/students/{id}", student1))
                    .andExpect(status().isConflict());
            mockMvc.perform(delete("/api/v1/classes/{id}", class1))
                    .andExpect(status().isConflict());
        } finally {
            deleteIfExists("/api/v1/enrollments/", enr1);
            deleteIfExists("/api/v1/enrollments/", enr2);
            deleteIfExists("/api/v1/enrollments/", enr3);
            deleteIfExists("/api/v1/students/", student1);
            deleteIfExists("/api/v1/students/", student2);
            deleteIfExists("/api/v1/classes/", class1);
            deleteIfExists("/api/v1/classes/", class2);
            deleteIfExists("/api/v1/academic-years/", year1);
            deleteIfExists("/api/v1/academic-years/", year2);
        }
    }

    @Test
    void br4_br5_br6_enrollment_business_rules_enforced() throws Exception {
        Long yearId = createAcademicYear("2034-2035", "2034-09-01", "2035-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");

        Long classA = createClass("1AS Cap1", levelId, streamId, yearId, 1);
        Long classB = createClass("1AS Other", levelId, streamId, yearId, 10);
        Long student1 = createStudent("Lina", "Haddad");
        Long student2 = createStudent("Sami", "Bouchama");

        Long enr1 = null;
        try {
            enr1 = createEnrollment(student1, classA, "ACTIVE");

            // BR-4: Same student enrolled twice in same class -> 409
            mockMvc.perform(post("/api/v1/enrollments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"studentId": %d, "classId": %d, "status": "PASSED"}
                                    """.formatted(student1, classA)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already enrolled")));

            // BR-5: Student cannot have ACTIVE enrollment in two classes of same academic year -> 409
            mockMvc.perform(post("/api/v1/enrollments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"studentId": %d, "classId": %d, "status": "ACTIVE"}
                                    """.formatted(student1, classB)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("active enrollment in this academic year")));

            // BR-6: Class capacity exceeded -> 409
            mockMvc.perform(post("/api/v1/enrollments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"studentId": %d, "classId": %d, "status": "ACTIVE"}
                                    """.formatted(student2, classA)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("maximum capacity")));
        } finally {
            deleteIfExists("/api/v1/enrollments/", enr1);
            deleteIfExists("/api/v1/students/", student1);
            deleteIfExists("/api/v1/students/", student2);
            deleteIfExists("/api/v1/classes/", classA);
            deleteIfExists("/api/v1/classes/", classB);
            deleteIfExists("/api/v1/academic-years/", yearId);
        }
    }

    // ===================== TEACHING ASSIGNMENT TESTS =====================

    @Test
    void br1_br2_br3_br11_br12_teaching_assignments_and_staffing() throws Exception {
        Long yearId = createAcademicYear("2035-2036", "2035-09-01", "2036-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");

        Long mathId = createSubject("TA_MATH", "Math TA");
        Long physId = createSubject("TA_PHYS", "Physics TA");
        Long extraSubjId = createSubject("TA_EXTRA", "Extra Not In Curriculum");

        Long currMathId = createCurriculum(levelId, streamId, mathId, "5.0", 5);
        Long currPhysId = createCurriculum(levelId, streamId, physId, "4.0", 4);

        Long schoolClassId = createClass("3AS Sci 1", levelId, streamId, yearId, 30);

        Long mathTeacher1 = createTeacher("Kamel", "Ziani", "kamel.ta@school.dz", mathId);
        Long mathTeacher2 = createTeacher("Nadia", "Chergui", "nadia.ta@school.dz", mathId);
        Long extraTeacher = createTeacher("Farid", "Mokrani", "farid.ta@school.dz", extraSubjId);

        Long assignmentId = null;
        try {
            // BR-1: Assignment subject must equal teacher's own subject -> 400
            mockMvc.perform(post("/api/v1/teaching-assignments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"teacherId": %d, "classId": %d, "subjectId": %d}
                                    """.formatted(mathTeacher1, schoolClassId, physId)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("does not specialize")));

            // BR-3: Subject must belong to curriculum for class's level & stream -> 400
            mockMvc.perform(post("/api/v1/teaching-assignments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"teacherId": %d, "classId": %d, "subjectId": %d}
                                    """.formatted(extraTeacher, schoolClassId, extraSubjId)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("curriculum")));

            // Valid assignment
            MvcResult created = mockMvc.perform(post("/api/v1/teaching-assignments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"teacherId": %d, "classId": %d, "subjectId": %d}
                                    """.formatted(mathTeacher1, schoolClassId, mathId)))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.teacher.id").value(mathTeacher1))
                    .andExpect(jsonPath("$.schoolClass.id").value(schoolClassId))
                    .andExpect(jsonPath("$.subject.id").value(mathId))
                    .andReturn();
            assignmentId = extractId(created);

            // BR-2: Only one teacher per subject per class -> 409
            mockMvc.perform(post("/api/v1/teaching-assignments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"teacherId": %d, "classId": %d, "subjectId": %d}
                                    """.formatted(mathTeacher2, schoolClassId, mathId)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already assigned")));

            // BR-12: Changing teacher's subject is refused when teacher has assignments -> 409
            mockMvc.perform(put("/api/v1/teachers/{id}", mathTeacher1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "firstName": "Kamel",
                                      "lastName": "Ziani",
                                      "email": "kamel.ta@school.dz",
                                      "subjectId": %d
                                    }
                                    """.formatted(physId)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("teaching assignments")));

            // BR-11: Deleting teacher or class with assignments -> 409
            mockMvc.perform(delete("/api/v1/teachers/{id}", mathTeacher1))
                    .andExpect(status().isConflict());
            mockMvc.perform(delete("/api/v1/classes/{id}", schoolClassId))
                    .andExpect(status().isConflict());

            // Filters on /api/v1/teaching-assignments
            mockMvc.perform(get("/api/v1/teaching-assignments")
                            .param("classId", schoolClassId.toString())
                            .param("teacherId", mathTeacher1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].id").value(assignmentId));

            // GET /api/v1/teachers/{id}/assignments
            mockMvc.perform(get("/api/v1/teachers/{id}/assignments", mathTeacher1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].schoolClass.id").value(schoolClassId));

            // GET /api/v1/classes/{id}/staffing -> Math TA has Kamel, Physics TA has null
            mockMvc.perform(get("/api/v1/classes/{id}/staffing", schoolClassId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.subject.code=='TA_MATH')].assignedTeacher.id", hasItem(mathTeacher1.intValue())))
                    .andExpect(jsonPath("$[?(@.subject.code=='TA_PHYS')].assignedTeacher", hasItem(nullValue())));
        } finally {
            deleteIfExists("/api/v1/teaching-assignments/", assignmentId);
            deleteIfExists("/api/v1/teachers/", mathTeacher1);
            deleteIfExists("/api/v1/teachers/", mathTeacher2);
            deleteIfExists("/api/v1/teachers/", extraTeacher);
            deleteIfExists("/api/v1/classes/", schoolClassId);
            deleteIfExists("/api/v1/curriculum/", currMathId);
            deleteIfExists("/api/v1/curriculum/", currPhysId);
            deleteIfExists("/api/v1/subjects/", mathId);
            deleteIfExists("/api/v1/subjects/", physId);
            deleteIfExists("/api/v1/subjects/", extraSubjId);
            deleteIfExists("/api/v1/academic-years/", yearId);
        }
    }

    // ===================== HELPERS =====================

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

    private Long createEnrollment(Long studentId, Long classId, String status) throws Exception {
        String body = status == null
                ? """
                  {"studentId":%d,"classId":%d}
                  """.formatted(studentId, classId)
                : """
                  {"studentId":%d,"classId":%d,"status":"%s"}
                  """.formatted(studentId, classId, status);
        MvcResult r = mockMvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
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

    private Long createCurriculum(Long levelId, Long streamId, Long subjectId, String coeff, int hours) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/curriculum")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"levelId":%d,"streamId":%d,"subjectId":%d,"coefficient":%s,"weeklyHours":%d}
                                """.formatted(levelId, streamId, subjectId, coeff, hours)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private Long createTeacher(String firstName, String lastName, String email, Long subjectId) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/teachers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"%s","email":"%s","subjectId":%d}
                                """.formatted(firstName, lastName, email, subjectId)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private void deleteIfExists(String prefix, Long id) throws Exception {
        if (id != null) {
            mockMvc.perform(delete(prefix + id));
        }
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
