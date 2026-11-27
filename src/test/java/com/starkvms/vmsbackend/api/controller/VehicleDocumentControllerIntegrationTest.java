package com.starkvms.vmsbackend.api.controller;

import com.jayway.jsonpath.JsonPath;
import com.starkvms.vmsbackend.TestAuthSupport;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleDocumentRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:vms_test_docs;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.documents.max-file-size-bytes=1024"
})
class VehicleDocumentControllerIntegrationTest {

    private static final String API = "/api/v1";

    @DynamicPropertySource
    static void authProperties(DynamicPropertyRegistry registry) {
        TestAuthSupport.registerProperties(registry);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private VehicleDocumentRepository documentRepository;

    private String accessToken;
    private Long vehicleId;

    @BeforeEach
    void setup() throws Exception {
        documentRepository.deleteAll();
        vehicleRepository.deleteAll();

        MvcResult login = mockMvc.perform(post(API + "/auth/login").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"" + TestAuthSupport.USERNAME
                                + "\",\"password\":\"" + TestAuthSupport.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");

        MvcResult vRes = mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"vehicleNumber\":\"DOC-101\",\"company\":\"Stark\",\"type\":\"Truck\",\"brand\":\"Volvo\",\"model\":\"FH\",\"status\":\"ACTIVE\"}")))
                .andExpect(status().isCreated())
                .andReturn();
        vehicleId = ((Number) JsonPath.read(vRes.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void uploadListViewDownloadAndDeleteDocumentsWithExpiryTracking() throws Exception {
        byte[] contentBytes = "%PDF-1.4 sample registration".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "registration.pdf", "application/pdf", contentBytes);

        MvcResult uploadResult = mockMvc.perform(withAuth(
                        multipart(API + "/vehicles/{id}/documents", vehicleId)
                                .file(pdf)
                                .param("documentType", "REGISTRATION")
                                .param("expiryDate", LocalDate.now().plusDays(15).toString())
                                .param("notes", "Annual registration")
                                .contextPath(API)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentType").value("REGISTRATION"))
                .andExpect(jsonPath("$.originalFilename").value("registration.pdf"))
                .andExpect(jsonPath("$.expiryStatus").value("EXPIRING_SOON"))
                .andReturn();

        Long docId = ((Number) JsonPath.read(uploadResult.getResponse().getContentAsString(), "$.id")).longValue();

        // Upload a second document with NO expiry date
        MockMultipartFile png = new MockMultipartFile(
                "file", "photo.png", "image/png", new byte[]{1, 2, 3, 4});
        mockMvc.perform(withAuth(
                        multipart(API + "/vehicles/{id}/documents", vehicleId)
                                .file(png)
                                .param("documentType", "OTHER")
                                .contextPath(API)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiryStatus").value("NO_EXPIRY"));

        mockMvc.perform(withAuth(get(API + "/vehicles/{id}/documents", vehicleId).contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiringSoonDays").value(30))
                .andExpect(jsonPath("$.expiringSoonCount").value(1))
                .andExpect(jsonPath("$.noExpiryCount").value(1))
                .andExpect(jsonPath("$.expiredCount").value(0))
                .andExpect(jsonPath("$.documents.length()").value(2));

        // Authenticated download works
        mockMvc.perform(withAuth(get(API + "/vehicles/{id}/documents/{docId}/file", vehicleId, docId)
                        .param("download", "true")
                        .contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().bytes(contentBytes));

        // Unauthenticated file access is rejected
        mockMvc.perform(get(API + "/vehicles/{id}/documents/{docId}/file", vehicleId, docId).contextPath(API))
                .andExpect(status().isUnauthorized());

        // Delete document
        mockMvc.perform(withAuth(delete(API + "/vehicles/{id}/documents/{docId}", vehicleId, docId).contextPath(API)))
                .andExpect(status().isNoContent());

        mockMvc.perform(withAuth(get(API + "/vehicles/{id}/documents/{docId}/file", vehicleId, docId).contextPath(API)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsDisallowedFileTypesAndOversizedFiles() throws Exception {
        MockMultipartFile script = new MockMultipartFile(
                "file", "evil.html", "text/html", "<script>alert(1)</script>".getBytes());
        mockMvc.perform(withAuth(multipart(API + "/vehicles/{id}/documents", vehicleId)
                        .file(script)
                        .param("documentType", "OTHER")
                        .contextPath(API)))
                .andExpect(status().isBadRequest());

        byte[] tooBig = new byte[2048];
        MockMultipartFile oversized = new MockMultipartFile(
                "file", "big.pdf", "application/pdf", tooBig);
        mockMvc.perform(withAuth(multipart(API + "/vehicles/{id}/documents", vehicleId)
                        .file(oversized)
                        .param("documentType", "INSURANCE")
                        .contextPath(API)))
                .andExpect(status().isBadRequest());
    }

    private <T extends AbstractMockHttpServletRequestBuilder<T>> T withAuth(T request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    }
}
