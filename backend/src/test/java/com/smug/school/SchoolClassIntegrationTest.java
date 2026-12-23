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
class SchoolClassIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void class_crud_and_filters_happyPath() throws Exception {
        Long yearId = createAcademicYear("2030-2031", "2030-09-01", "2031-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");
        Long roomId = createRoom("CLS_R1", 32, "classroom");

        Long classId = null;
        try {
            String createJson = """
                    {
                      "name": "2AS Math 1",
                      "levelId": %d,
                      "streamId": %d,
                      "academicYearId": %d,
                      "homeRoomId": %d,
                      "capacity": 30
                    }
                    """.formatted(levelId, streamId, yearId, roomId);

            MvcResult created = mockMvc.perform(post("/api/v1/classes")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.name").value("2AS Math 1"))
                    .andExpect(jsonPath("$.level.id").value(levelId))
                    .andExpect(jsonPath("$.stream.id").value(streamId))
                    .andExpect(jsonPath("$.academicYear.id").value(yearId))
                    .andExpect(jsonPath("$.homeRoom.id").value(roomId))
                    .andExpect(jsonPath("$.capacity").value(30))
                    .andReturn();
            classId = extractId(created);

            mockMvc.perform(get("/api/v1/classes/{id}", classId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("2AS Math 1"));

            mockMvc.perform(get("/api/v1/classes")
                            .param("academicYearId", yearId.toString())
                            .param("levelId", levelId.toString())
                            .param("streamId", streamId.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", hasItem(classId.intValue())));

            mockMvc.perform(put("/api/v1/classes/{id}", classId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "2AS Math 1 Updated",
                                      "levelId": %d,
                                      "streamId": %d,
                                      "academicYearId": %d,
                                      "capacity": 28
                                    }
                                    """.formatted(levelId, streamId, yearId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("2AS Math 1 Updated"))
                    .andExpect(jsonPath("$.homeRoom").value(nullValue()))
                    .andExpect(jsonPath("$.capacity").value(28));

            mockMvc.perform(delete("/api/v1/classes/{id}", classId))
                    .andExpect(status().isNoContent());
            classId = null;

            mockMvc.perform(get("/api/v1/classes/{id}", 999999L))
                    .andExpect(status().isNotFound());
        } finally {
            if (classId != null) mockMvc.perform(delete("/api/v1/classes/{id}", classId));
            mockMvc.perform(delete("/api/v1/rooms/{id}", roomId));
            mockMvc.perform(delete("/api/v1/academic-years/{id}", yearId));
        }
    }

    @Test
    void br7_duplicate_class_name_in_same_academic_year_is_rejected() throws Exception {
        Long yearId = createAcademicYear("2031-2032", "2031-09-01", "2032-06-30");
        Long levelId = getFirstId("/api/v1/levels");
        Long streamId = getFirstId("/api/v1/streams");

        String json = """
                {
                  "name": "1AS TCST 1",
                  "levelId": %d,
                  "streamId": %d,
                  "academicYearId": %d
                }
                """.formatted(levelId, streamId, yearId);

        MvcResult created = mockMvc.perform(post("/api/v1/classes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        Long classId = extractId(created);

        try {
            mockMvc.perform(post("/api/v1/classes")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already exists")));
        } finally {
            mockMvc.perform(delete("/api/v1/classes/{id}", classId));
            mockMvc.perform(delete("/api/v1/academic-years/{id}", yearId));
        }
    }

    private Long getFirstId(String url) throws Exception {
        MvcResult result = mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get(0).get("id").asLong();
    }

    private Long createAcademicYear(String label, String startDate, String endDate) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/academic-years")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"label":"%s","startDate":"%s","endDate":"%s"}
                                """.formatted(label, startDate, endDate)))
                .andExpect(status().isCreated())
                .andReturn();
        return extractId(result);
    }

    private Long createRoom(String name, int capacity, String roomType) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","capacity":%d,"roomType":"%s"}
                                """.formatted(name, capacity, roomType)))
                .andExpect(status().isCreated())
                .andReturn();
        return extractId(result);
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
