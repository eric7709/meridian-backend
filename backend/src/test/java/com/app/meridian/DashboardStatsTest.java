package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * The dashboard endpoint: one call, four cards, and the same totals the individual list endpoints
 * report. Counts are asserted as "the number the list endpoint gives", not as fixed numbers, because
 * the other tests share this database.
 */
@SpringBootTest(properties = "meridian.rate-limit.enabled=false")
@AutoConfigureMockMvc
class DashboardStatsTest {

    private static final String PASSWORD = "Password@123";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void statsMatchTheIndividualListEndpoints() throws Exception {
        String token = token("admin@meridian.test");

        JsonNode stats = json(mvc.perform(get("/api/meridian/dashboard/stats")
                .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString());

        JsonNode students = json(mvc.perform(get("/api/meridian/students?page=1&limit=1")
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString());
        JsonNode staff = json(mvc.perform(get("/api/meridian/staff?page=1&limit=1")
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString());
        JsonNode classes = json(mvc.perform(get("/api/meridian/classes?page=1&limit=50")
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString());

        assertThat(stats.get("students").get("total").asLong()).isEqualTo(students.get("total").asLong());
        assertThat(stats.get("staff").get("total").asLong()).isEqualTo(staff.get("total").asLong());
        assertThat(stats.get("classes").get("total").asLong()).isEqualTo(classes.get("total").asLong());

        // the fee card is a summary, not a count: it must carry the same three numbers
        JsonNode fees = stats.get("fees");
        assertThat(fees.get("enabled").isBoolean()).isTrue();
        assertThat(fees.has("collected")).isTrue();
        assertThat(fees.get("payments").asLong()).isGreaterThanOrEqualTo(0);
        assertThat(stats.get("staff").get("onLeave").asLong()).isGreaterThanOrEqualTo(0);
        assertThat(stats.get("students").get("newInCurrentSession").asLong()).isGreaterThanOrEqualTo(0);
        assertThat(stats.get("classes").get("withoutFormTeacher").asLong()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void enrollmentTrendsAreOnePointPerSessionAndAddUp() throws Exception {
        String token = token("admin@meridian.test");

        JsonNode trends = json(mvc.perform(get("/api/meridian/dashboard/enrollment-trends?years=6")
                .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString());
        assertThat(trends.isArray()).isTrue();
        assertThat(trends.size()).isBetween(2, 6);

        int previousYear = 0;
        for (JsonNode point : trends) {
            assertThat(point.get("year").asInt()).isGreaterThan(previousYear);
            previousYear = point.get("year").asInt();
            // the chart never has to add these up itself
            assertEquals(point.get("boys").asLong() + point.get("girls").asLong(),
                    point.get("total").asLong());
            assertThat(point.get("total").asLong()).isGreaterThan(0L);
        }

        // the newest point is the current session, so it must equal the students card's headline count
        JsonNode stats = json(mvc.perform(get("/api/meridian/dashboard/stats")
                .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString());
        assertThat(trends.get(trends.size() - 1).get("total").asLong())
                .isEqualTo(stats.get("students").get("newInCurrentSession").asLong());

        // asking for fewer years narrows the window, it does not re-scale the numbers
        JsonNode narrow = json(mvc.perform(get("/api/meridian/dashboard/enrollment-trends?years=2")
                .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString());
        assertThat(narrow.size()).isLessThanOrEqualTo(2);
        assertThat(narrow.get(narrow.size() - 1).get("total").asLong())
                .isEqualTo(trends.get(trends.size() - 1).get("total").asLong());
    }

    @Test
    void aTeacherCanReadItAndAnAnonymousCallerCannot() throws Exception {
        assertThat(mvc.perform(get("/api/meridian/dashboard/stats")
                .header("Authorization", "Bearer " + token("teacher@meridian.test")))
                .andReturn().getResponse().getStatus()).isEqualTo(200);

        assertThat(mvc.perform(get("/api/meridian/dashboard/stats"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    private String token(String identifier) throws Exception {
        String response = mvc.perform(post("/api/meridian/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + identifier + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getResponse().getContentAsString();
        return json(response).get("accessToken").asText();
    }

    private JsonNode json(String body) throws Exception {
        return objectMapper.readTree(body);
    }
}
