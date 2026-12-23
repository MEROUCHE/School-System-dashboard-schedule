package com.smug.school;

import com.smug.school.student.StudentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TeacherAndStudentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    // ===================== STUDENT TESTS =====================

    @Test
    void student_crud_happyPath() throws Exception {
        String createJson = """
                {
                  "firstName": "Youcef",
                  "lastName": "Benmoussa",
                  "birthDate": "2008-03-15",
                  "birthPlace": "Alger"
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.firstName").value("Youcef"))
                .andExpect(jsonPath("$.lastName").value("Benmoussa"))
                .andReturn();

        Long id = extractId(created);

        mockMvc.perform(get("/api/v1/students/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.birthPlace").value("Alger"));

        mockMvc.perform(get("/api/v1/students")
                        .param("search", "benmoussa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(id.intValue())));

        mockMvc.perform(put("/api/v1/students/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Youcef",
                                  "lastName": "Benmoussa-Updated",
                                  "birthDate": "2008-03-15"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Benmoussa-Updated"));

        mockMvc.perform(delete("/api/v1/students/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/students/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void student_birth_date_in_future_is_rejected() throws Exception {
        mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Test",
                                  "lastName": "Student",
                                  "birthDate": "2099-01-01"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Birth date cannot be in the future")));
    }

    // ===================== TEACHER TESTS =====================

    @Test
    void teacher_crud_happyPath() throws Exception {
        Long subjectId = createSubject("T_MATH1", "Mathématiques T1");

        try {
            String createJson = """
                    {
                      "firstName": "Rachid",
                      "lastName": "Boudjelal",
                      "email": "rachid.boudjelal@school.dz",
                      "subjectId": %d,
                      "maxHoursPerDay": 5
                    }
                    """.formatted(subjectId);

            MvcResult created = mockMvc.perform(post("/api/v1/teachers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.firstName").value("Rachid"))
                    .andExpect(jsonPath("$.subject.id").value(subjectId))
                    .andExpect(jsonPath("$.maxHoursPerDay").value(5))
                    .andReturn();

            Long id = extractId(created);

            mockMvc.perform(get("/api/v1/teachers/{id}", id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("rachid.boudjelal@school.dz"));

            mockMvc.perform(get("/api/v1/teachers")
                            .param("subjectId", subjectId.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", hasItem(id.intValue())));

            mockMvc.perform(put("/api/v1/teachers/{id}", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "firstName": "Rachid",
                                      "lastName": "Boudjelal",
                                      "email": "rachid.updated@school.dz",
                                      "subjectId": %d,
                                      "maxHoursPerDay": 6
                                    }
                                    """.formatted(subjectId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.maxHoursPerDay").value(6));

            mockMvc.perform(delete("/api/v1/teachers/{id}", id))
                    .andExpect(status().isNoContent());
        } finally {
            deleteSubjectIfExists(subjectId);
        }
    }

    @Test
    void teacher_duplicate_email_is_rejected() throws Exception {
        Long subjectId = createSubject("T_CHEM1", "Chimie T1");
        Long teacherId = null;
        try {
            String json = """
                    {
                      "firstName": "Amina",
                      "lastName": "Ferhat",
                      "email": "amina.dup@school.dz",
                      "subjectId": %d
                    }
                    """.formatted(subjectId);

            MvcResult created = mockMvc.perform(post("/api/v1/teachers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isCreated())
                    .andReturn();
            teacherId = extractId(created);

            mockMvc.perform(post("/api/v1/teachers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already exists")));
        } finally {
            if (teacherId != null)
                mockMvc.perform(delete("/api/v1/teachers/{id}", teacherId));
            deleteSubjectIfExists(subjectId);
        }
    }

    @Test
    void student_search_filter_works() throws Exception {
        MvcResult r1 = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Zineb", "lastName": "Hamidou"}
                                """))
                .andExpect(status().isCreated()).andReturn();
        Long id1 = extractId(r1);

        MvcResult r2 = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Mohamed", "lastName": "Zerrouki"}
                                """))
                .andExpect(status().isCreated()).andReturn();
        Long id2 = extractId(r2);

        try {
            mockMvc.perform(get("/api/v1/students").param("search", "zineb"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", hasItem(id1.intValue())))
                    .andExpect(jsonPath("$.content[*].id", not(hasItem(id2.intValue()))));

            mockMvc.perform(get("/api/v1/students").param("search", "zerrouki"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", hasItem(id2.intValue())));
        } finally {
            mockMvc.perform(delete("/api/v1/students/{id}", id1));
            mockMvc.perform(delete("/api/v1/students/{id}", id2));
        }
    }

    @Test
    void student_list_without_search_returns_paginated_response() throws Exception {
        mockMvc.perform(get("/api/v1/students"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));

        mockMvc.perform(get("/api/v1/students")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));

        mockMvc.perform(get("/api/v1/students")
                        .param("page", "0")
                        .param("size", "5")
                        .param("search", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5));

        assertThat(studentRepository.search(null, PageRequest.of(0, 10)).getContent()).isEmpty();
    }

    @Test
    void student_list_without_search_paginates_existing_records() throws Exception {
        MvcResult r1 = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Amine", "lastName": "Khelifi"}
                                """))
                .andExpect(status().isCreated()).andReturn();
        Long id1 = extractId(r1);

        MvcResult r2 = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Salma", "lastName": "Mansouri"}
                                """))
                .andExpect(status().isCreated()).andReturn();
        Long id2 = extractId(r2);

        MvcResult r3 = mockMvc.perform(post("/api/v1/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Karim", "lastName": "Toumi"}
                                """))
                .andExpect(status().isCreated()).andReturn();
        Long id3 = extractId(r3);

        try {
            mockMvc.perform(get("/api/v1/students")
                            .param("page", "0")
                            .param("size", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2));

            mockMvc.perform(get("/api/v1/students")
                            .param("page", "1")
                            .param("size", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.page").value(1))
                    .andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2));
        } finally {
            mockMvc.perform(delete("/api/v1/students/{id}", id1));
            mockMvc.perform(delete("/api/v1/students/{id}", id2));
            mockMvc.perform(delete("/api/v1/students/{id}", id3));
        }
    }

    // ===================== helpers =====================

    private Long createSubject(String code, String name) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/subjects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","name":"%s"}
                                """.formatted(code, name)))
                .andExpect(status().isCreated()).andReturn();
        return extractId(r);
    }

    private void deleteSubjectIfExists(Long id) throws Exception {
        if (id != null) mockMvc.perform(delete("/api/v1/subjects/{id}", id));
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
