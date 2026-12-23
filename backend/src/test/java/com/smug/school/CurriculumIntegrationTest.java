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
class CurriculumIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void curriculum_crud_and_filters_happyPath() throws Exception {
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long subjectId = createSubject("CURR_PHYS", "Physique");

        try {
            String createJson = """
                    {
                      "levelId": %d,
                      "streamId": %d,
                      "subjectId": %d,
                      "coefficient": 5.0,
                      "weeklyHours": 4
                    }
                    """.formatted(levelId, streamId, subjectId);

            MvcResult createResult = mockMvc.perform(post("/api/v1/curriculum")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.level.id").value(levelId))
                    .andExpect(jsonPath("$.stream.id").value(streamId))
                    .andExpect(jsonPath("$.subject.id").value(subjectId))
                    .andExpect(jsonPath("$.coefficient").value(5.0))
                    .andExpect(jsonPath("$.weeklyHours").value(4))
                    .andReturn();

            Long id = extractId(createResult);

            mockMvc.perform(get("/api/v1/curriculum/{id}", id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.subject.code").value("CURR_PHYS"));

            mockMvc.perform(get("/api/v1/curriculum")
                            .param("levelId", levelId.toString())
                            .param("streamId", streamId.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(20))
                    .andExpect(jsonPath("$.totalElements").value(greaterThanOrEqualTo(1)))
                    .andExpect(jsonPath("$.content[*].id", hasItem(id.intValue())));

            String updateJson = """
                    {
                      "levelId": %d,
                      "streamId": %d,
                      "subjectId": %d,
                      "coefficient": 6.5,
                      "weeklyHours": 5
                    }
                    """.formatted(levelId, streamId, subjectId);

            mockMvc.perform(put("/api/v1/curriculum/{id}", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.coefficient").value(6.5))
                    .andExpect(jsonPath("$.weeklyHours").value(5));

            mockMvc.perform(delete("/api/v1/curriculum/{id}", id))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/v1/curriculum/{id}", id))
                    .andExpect(status().isNotFound());
        } finally {
            mockMvc.perform(delete("/api/v1/subjects/{id}", subjectId));
        }
    }

    @Test
    void curriculum_duplicate_level_stream_subject_is_rejected() throws Exception {
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long subjectId = createSubject("CURR_DUP", "Chimie");

        String json = """
                {
                  "levelId": %d,
                  "streamId": %d,
                  "subjectId": %d,
                  "coefficient": 4.0,
                  "weeklyHours": 3
                }
                """.formatted(levelId, streamId, subjectId);

        MvcResult created = mockMvc.perform(post("/api/v1/curriculum")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        Long id = extractId(created);

        try {
            mockMvc.perform(post("/api/v1/curriculum")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already exists")));
        } finally {
            mockMvc.perform(delete("/api/v1/curriculum/{id}", id));
            mockMvc.perform(delete("/api/v1/subjects/{id}", subjectId));
        }
    }

    @Test
    void curriculum_non_positive_coefficient_or_hours_is_rejected() throws Exception {
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long subjectId = createSubject("CURR_NEG", "Biologie");

        try {
            String invalidJson = """
                    {
                      "levelId": %d,
                      "streamId": %d,
                      "subjectId": %d,
                      "coefficient": 0,
                      "weeklyHours": 0
                    }
                    """.formatted(levelId, streamId, subjectId);

            mockMvc.perform(post("/api/v1/curriculum")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Validation Error"))
                    .andExpect(jsonPath("$.errors", hasSize(greaterThanOrEqualTo(2))));
        } finally {
            mockMvc.perform(delete("/api/v1/subjects/{id}", subjectId));
        }
    }

    @Test
    void deleting_subject_referenced_by_curriculum_is_rejected() throws Exception {
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long subjectId = createSubject("CURR_REF", "Histoire");

        String json = """
                {
                  "levelId": %d,
                  "streamId": %d,
                  "subjectId": %d,
                  "coefficient": 2.0,
                  "weeklyHours": 2
                }
                """.formatted(levelId, streamId, subjectId);

        MvcResult created = mockMvc.perform(post("/api/v1/curriculum")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        Long curriculumId = extractId(created);

        try {
            mockMvc.perform(delete("/api/v1/subjects/{id}", subjectId))
                    .andExpect(status().isConflict());
        } finally {
            mockMvc.perform(delete("/api/v1/curriculum/{id}", curriculumId));
            mockMvc.perform(delete("/api/v1/subjects/{id}", subjectId));
        }
    }

    private Long getFirstId(String url) throws Exception {
        MvcResult result = mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
        return array.get(0).get("id").asLong();
    }

    private Long createSubject(String code, String name) throws Exception {
        String json = """
                {
                  "code": "%s",
                  "name": "%s"
                }
                """.formatted(code, name);
        MvcResult result = mockMvc.perform(post("/api/v1/subjects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        return extractId(result);
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
