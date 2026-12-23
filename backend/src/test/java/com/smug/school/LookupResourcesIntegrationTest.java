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
class LookupResourcesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void academicYear_crud_happyPath() throws Exception {
        String createJson = """
                {
                  "label": "2025-2026",
                  "startDate": "2025-09-01",
                  "endDate": "2026-06-30"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/academic-years")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.label").value("2025-2026"))
                .andReturn();

        Long id = extractId(createResult);

        mockMvc.perform(get("/api/v1/academic-years/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("2025-2026"));

        mockMvc.perform(get("/api/v1/academic-years"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())));

        String updateJson = """
                {
                  "label": "2025-2026-UPDATED",
                  "startDate": "2025-09-05",
                  "endDate": "2026-07-05"
                }
                """;

        mockMvc.perform(put("/api/v1/academic-years/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("2025-2026-UPDATED"))
                .andExpect(jsonPath("$.startDate").value("2025-09-05"));

        mockMvc.perform(delete("/api/v1/academic-years/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/academic-years/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void academic_year_end_date_before_start_date_is_rejected() throws Exception {
        String invalidJson = """
                {
                  "label": "2027-2028",
                  "startDate": "2027-09-01",
                  "endDate": "2027-08-01"
                }
                """;

        mockMvc.perform(post("/api/v1/academic-years")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("End date must be after start date")));
    }

    @Test
    void academic_year_duplicate_label_is_rejected() throws Exception {
        String json = """
                {
                  "label": "2028-2029",
                  "startDate": "2028-09-01",
                  "endDate": "2029-06-30"
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/v1/academic-years")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        Long id = extractId(created);

        try {
            mockMvc.perform(post("/api/v1/academic-years")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already exists")));
        } finally {
            mockMvc.perform(delete("/api/v1/academic-years/{id}", id));
        }
    }

    @Test
    void level_crud_happyPath() throws Exception {
        String createJson = """
                {
                  "name": "4AS",
                  "orderNo": 4
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/levels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("4AS"))
                .andExpect(jsonPath("$.orderNo").value(4))
                .andReturn();

        Long id = extractId(createResult);

        mockMvc.perform(get("/api/v1/levels/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("4AS"));

        mockMvc.perform(get("/api/v1/levels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItems("1AS", "2AS", "3AS", "4AS")));

        String updateJson = """
                {
                  "name": "4AS-NEW",
                  "orderNo": 5
                }
                """;

        mockMvc.perform(put("/api/v1/levels/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("4AS-NEW"))
                .andExpect(jsonPath("$.orderNo").value(5));

        mockMvc.perform(delete("/api/v1/levels/{id}", id))
                .andExpect(status().isNoContent());
    }

    @Test
    void stream_crud_happyPath() throws Exception {
        String createJson = """
                {
                  "code": "TEST_STR",
                  "name": "Test Stream"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/streams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.code").value("TEST_STR"))
                .andReturn();

        Long id = extractId(createResult);

        mockMvc.perform(get("/api/v1/streams/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Stream"));

        mockMvc.perform(get("/api/v1/streams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem("MATH")));

        String updateJson = """
                {
                  "code": "TEST_STR_2",
                  "name": "Updated Stream"
                }
                """;

        mockMvc.perform(put("/api/v1/streams/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("TEST_STR_2"));

        mockMvc.perform(delete("/api/v1/streams/{id}", id))
                .andExpect(status().isNoContent());
    }

    @Test
    void subject_crud_happyPath() throws Exception {
        String createJson = """
                {
                  "code": "MATH",
                  "name": "MathÃ©matiques"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/subjects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.code").value("MATH"))
                .andReturn();

        Long id = extractId(createResult);

        mockMvc.perform(get("/api/v1/subjects/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("MathÃ©matiques"));

        mockMvc.perform(get("/api/v1/subjects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem("MATH")));

        String updateJson = """
                {
                  "code": "MATH_ADV",
                  "name": "MathÃ©matiques AvancÃ©es"
                }
                """;

        mockMvc.perform(put("/api/v1/subjects/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("MATH_ADV"));

        mockMvc.perform(delete("/api/v1/subjects/{id}", id))
                .andExpect(status().isNoContent());
    }

    @Test
    void room_crud_happyPath() throws Exception {
        String createJson = """
                {
                  "name": "Salle 101",
                  "capacity": 36,
                  "roomType": "classroom"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("Salle 101"))
                .andExpect(jsonPath("$.capacity").value(36))
                .andReturn();

        Long id = extractId(createResult);

        mockMvc.perform(get("/api/v1/rooms/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomType").value("classroom"));

        mockMvc.perform(get("/api/v1/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Salle 101")));

        String updateJson = """
                {
                  "name": "Labo Physique 1",
                  "capacity": 24,
                  "roomType": "lab"
                }
                """;

        mockMvc.perform(put("/api/v1/rooms/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Labo Physique 1"))
                .andExpect(jsonPath("$.roomType").value("lab"));

        mockMvc.perform(delete("/api/v1/rooms/{id}", id))
                .andExpect(status().isNoContent());
    }

    @Test
    void validation_error_returns_problemDetail_with_fields() throws Exception {
        String invalidRoomJson = """
                {
                  "name": "",
                  "capacity": -5,
                  "roomType": ""
                }
                """;

        mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRoomJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors", hasSize(greaterThanOrEqualTo(3))));
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
