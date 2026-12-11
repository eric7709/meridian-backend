package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Attendance marking must not need the term or the date: the server detects the active term and
 * today's date in the school's timezone, and echoes both back.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AttendanceRegisterTest {

    private static final String PASSWORD = "Password@123";
    private static final ZoneId SCHOOL_ZONE = ZoneId.of("Africa/Lagos");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerLoadsAndMarksWithOnlyAClassId() throws Exception {
        String admin = login("admin@meridian.test");
        String teacher = login("teacher@meridian.test");
        long classId = firstId("/api/meridian/classes?search=SS2", admin);
        long activeTerm = firstId("/api/meridian/terms?isActive=true", admin);
        String today = LocalDate.now(SCHOOL_ZONE).toString();

        // 1. the screen opens knowing nothing but the class
        JsonNode register = body(mvc.perform(get("/api/meridian/attendance/today?classId=" + classId)
                .header("Authorization", "Bearer " + teacher)).andReturn());
        assertThat(register.get("termId").asLong()).isEqualTo(activeTerm);
        assertThat(register.get("date").asText()).isEqualTo(today);
        assertThat(register.get("sessionLabel").asText()).isNotBlank();
        assertThat(register.get("entries")).isNotEmpty();

        long studentId = register.get("entries").get(0).get("studentId").asLong();

        // 2. mark it: class and marks only - no termId, no date
        MvcResult marked = mvc.perform(post("/api/meridian/attendance")
                .header("Authorization", "Bearer " + teacher)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"classId":%d,"entries":[{"studentId":%d,"status":"PRESENT"}]}
                        """.formatted(classId, studentId).trim()))
                .andReturn();
        assertThat(marked.getResponse().getStatus()).isEqualTo(201);
        JsonNode rows = body(marked);
        assertThat(rows.get(0).get("termId").asLong()).isEqualTo(activeTerm);
        assertThat(rows.get(0).get("date").asText()).isEqualTo(today);

        // 3. the register comes back with that mark filled in
        JsonNode reloaded = body(mvc.perform(get("/api/meridian/attendance/today?classId=" + classId)
                .header("Authorization", "Bearer " + teacher)).andReturn());
        assertThat(reloaded.get("marked").asInt()).isPositive();
        assertThat(statusOf(reloaded, studentId)).isEqualTo("PRESENT");

        // 4. marking the same day again corrects the row instead of adding a second one
        mvc.perform(post("/api/meridian/attendance")
                .header("Authorization", "Bearer " + teacher)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"classId":%d,"entries":[{"studentId":%d,"status":"LATE"}]}
                        """.formatted(classId, studentId).trim()))
                .andReturn();
        JsonNode corrected = body(mvc.perform(get("/api/meridian/attendance?studentId=" + studentId
                + "&date=" + today).header("Authorization", "Bearer " + teacher)).andReturn());
        assertThat(corrected.get("total").asInt()).isEqualTo(1);
        assertThat(corrected.get("data").get(0).get("status").asText()).isEqualTo("LATE");
    }

    @Test
    void aDateOutsideTheSessionIsRejected() throws Exception {
        String admin = login("admin@meridian.test");
        String teacher = login("teacher@meridian.test");
        long classId = firstId("/api/meridian/classes?search=SS2", admin);
        long studentId = body(mvc.perform(get("/api/meridian/attendance/today?classId=" + classId)
                .header("Authorization", "Bearer " + teacher)).andReturn())
                .get("entries").get(0).get("studentId").asLong();

        MvcResult result = mvc.perform(post("/api/meridian/attendance")
                .header("Authorization", "Bearer " + teacher)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"classId":%d,"date":"1999-01-04","entries":[{"studentId":%d,"status":"PRESENT"}]}
                        """.formatted(classId, studentId).trim()))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(result).get("message").asText()).contains("outside the");
    }

    @Test
    void summaryAndStudentViewDefaultToTheActiveTerm() throws Exception {
        String admin = login("admin@meridian.test");
        long classId = firstId("/api/meridian/classes?search=SS2", admin);
        long activeTerm = firstId("/api/meridian/terms?isActive=true", admin);

        JsonNode summary = body(mvc.perform(get("/api/meridian/attendance/summary?classId=" + classId)
                .header("Authorization", "Bearer " + admin)).andReturn());
        assertThat(summary.get("termId").asLong()).isEqualTo(activeTerm);
        assertThat(summary.get("rows")).isNotEmpty();

        // an explicit term still wins
        JsonNode explicit = body(mvc.perform(get("/api/meridian/attendance/summary?classId=" + classId
                + "&termId=" + activeTerm).header("Authorization", "Bearer " + admin)).andReturn());
        assertThat(explicit.get("termId").asLong()).isEqualTo(activeTerm);

        // and the student's own summary needs no term either
        String student = login("student1@meridian.test");
        JsonNode mine = body(mvc.perform(get("/api/meridian/students/me/attendance/summary")
                .header("Authorization", "Bearer " + student)).andReturn());
        assertThat(mine.get("termId").asLong()).isEqualTo(activeTerm);
    }

    private String statusOf(JsonNode register, long studentId) {
        for (JsonNode row : register.get("entries")) {
            if (row.get("studentId").asLong() == studentId) {
                return row.get("status").asText();
            }
        }
        return null;
    }

    private String login(String identifier) throws Exception {
        String payload = """
                {"identifier":"%s","password":"%s"}
                """.formatted(identifier, PASSWORD).trim();
        JsonNode node = body(mvc.perform(post("/api/meridian/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andReturn());
        return node.get("accessToken").asText();
    }

    private long firstId(String url, String token) throws Exception {
        JsonNode node = body(mvc.perform(get(url).header("Authorization", "Bearer " + token)).andReturn());
        return node.get("data").get(0).get("id").asLong();
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
