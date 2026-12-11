package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * The image pipeline with Cloudinary off: compression, storage, the queued job, and the URL landing
 * on the right row. Cloudinary itself is swapped by configuration, not by code, so everything except
 * the actual network call is exercised here.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ImageUploadTest {

    private static final String PASSWORD = "Password@123";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void aPhotoUploadsCompressesAndLandsOnTheAccount() throws Exception {
        String teacher = login("teacher@meridian.test");

        MvcResult result = mvc.perform(multipart("/api/meridian/uploads/images/sync")
                .file(image("avatar.png", 2000, 1600))
                .param("purpose", "USER_AVATAR")
                .header("Authorization", "Bearer " + teacher))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode body = body(result);
        assertThat(body.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(body.get("url").asText()).startsWith("/uploads/avatar-");
        // 2000px wide input, meridian.uploads.max-width 1200: downscaled, never upscaled
        assertThat(body.get("width").asInt()).isEqualTo(1200);

        JsonNode me = body(mvc.perform(get("/api/meridian/auth/me")
                .header("Authorization", "Bearer " + teacher)).andReturn());
        assertThat(me.get("imageUrl").asText()).isEqualTo(body.get("url").asText());
    }

    @Test
    void theQueuedFormAnswersFirstAndFinishesOnAWorker() throws Exception {
        String student = login("student1@meridian.test");

        JsonNode queued = body(mvc.perform(multipart("/api/meridian/uploads/images")
                .file(image("me.jpg", 800, 800))
                .param("purpose", "USER_AVATAR")
                .header("Authorization", "Bearer " + student))
                .andExpect(status().isAccepted())
                .andReturn());
        assertThat(queued.get("status").asText()).isEqualTo("QUEUED");
        String jobId = queued.get("jobId").asText();

        JsonNode job = queued;
        for (int attempt = 0; attempt < 50 && !"COMPLETED".equals(job.get("status").asText());
                attempt++) {
            Thread.sleep(100);
            job = body(mvc.perform(get("/api/meridian/uploads/images/" + jobId)
                    .header("Authorization", "Bearer " + student)).andReturn());
        }
        assertThat(job.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(job.get("url").asText()).startsWith("/uploads/avatar-");

        JsonNode me = body(mvc.perform(get("/api/meridian/auth/me")
                .header("Authorization", "Bearer " + student)).andReturn());
        assertThat(me.get("imageUrl").asText()).isEqualTo(job.get("url").asText());
    }

    @Test
    void theLogoGoesThroughTheSamePipelineForAdminsOnly() throws Exception {
        String admin = login("admin@meridian.test");
        String teacher = login("teacher@meridian.test");

        JsonNode settings = body(mvc.perform(multipart("/api/meridian/settings/logo")
                .file(image("crest.png", 600, 600))
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(settings.get("logoUrl").asText()).startsWith("/uploads/logo-");

        mvc.perform(multipart("/api/meridian/settings/logo")
                .file(image("crest.png", 100, 100))
                .header("Authorization", "Bearer " + teacher))
                .andExpect(status().isForbidden());
    }

    @Test
    void badInputIsRefusedBeforeAnyWorkerSeesIt() throws Exception {
        String teacher = login("teacher@meridian.test");

        // not an image at all
        mvc.perform(multipart("/api/meridian/uploads/images/sync")
                .file(new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()))
                .header("Authorization", "Bearer " + teacher))
                .andExpect(status().isBadRequest());

        // a student may not change somebody else's photo
        mvc.perform(multipart("/api/meridian/uploads/images/sync")
                .file(image("other.png", 300, 300))
                .param("purpose", "STUDENT_PHOTO")
                .param("userId", "1")
                .header("Authorization", "Bearer " + teacher))
                .andExpect(status().isForbidden());
    }

    @Test
    void anAdminCanSetAStudentsPhoto() throws Exception {
        String admin = login("admin@meridian.test");
        long studentUserId = body(mvc.perform(get("/api/meridian/students?search=Amaka")
                .header("Authorization", "Bearer " + admin)).andReturn())
                .get("data").get(0).get("userId").asLong();

        JsonNode uploaded = body(mvc.perform(multipart("/api/meridian/uploads/images/sync")
                .file(image("student.png", 900, 900))
                .param("purpose", "STUDENT_PHOTO")
                .param("userId", String.valueOf(studentUserId))
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isCreated())
                .andReturn());
        assertThat(uploaded.get("status").asText()).isEqualTo("COMPLETED");

        JsonNode student = body(mvc.perform(get("/api/meridian/students?search=Amaka")
                .header("Authorization", "Bearer " + admin)).andReturn()).get("data").get(0);
        assertThat(student.get("imageUrl").asText()).isEqualTo(uploaded.get("url").asText());
    }

    /** A real PNG/JPEG of the given size, so ImageIO has something to compress. */
    private MockMultipartFile image(String filename, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(29, 78, 216));
            graphics.fillRect(0, 0, width, height);
            graphics.setColor(Color.WHITE);
            graphics.fillOval(width / 4, height / 4, width / 2, height / 2);
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String format = filename.toLowerCase().endsWith(".png") ? "png" : "jpg";
        ImageIO.write(image, format, out);
        return new MockMultipartFile("file", filename, "png".equals(format) ? "image/png" : "image/jpeg",
                out.toByteArray());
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

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
