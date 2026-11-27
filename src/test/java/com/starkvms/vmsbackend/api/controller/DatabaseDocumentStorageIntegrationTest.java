package com.starkvms.vmsbackend.api.controller;

import com.jayway.jsonpath.JsonPath;
import com.starkvms.vmsbackend.TestAuthSupport;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.StoredDocumentContentRepository;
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

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:vms_test_dbstorage;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.storage.provider=database"
})
class DatabaseDocumentStorageIntegrationTest {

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

    @Autowired
    private StoredDocumentContentRepository contentRepository;

    private String accessToken;
    private Long vehicleId;

    @BeforeEach
    void setup() throws Exception {
        contentRepository.deleteAll();
        documentRepository.deleteAll();
        vehicleRepository.deleteAll();

        MvcResult login = mockMvc.perform(post(API + "/auth/login").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"" + TestAuthSupport.USERNAME
                                + "\",\"password\":\"" + TestAuthSupport.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");

        MvcResult vRes = mockMvc.perform(post(API + "/vehicles").contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"vehicleNumber\":\"DBDOC-1\",\"company\":\"Stark\",\"type\":\"Truck\",\"brand\":\"Volvo\",\"model\":\"FH\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        vehicleId = ((Number) JsonPath.read(vRes.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void storesLoadsAndDeletesDocumentBytesInDatabaseProvider() throws Exception {
        byte[] payload = "%PDF-1.4 database blob test".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "fitness.pdf", "application/pdf", payload);

        MvcResult upload = mockMvc.perform(multipart(API + "/vehicles/{id}/documents", vehicleId)
                        .file(file)
                        .param("documentType", "FITNESS_CERTIFICATE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contextPath(API))
                .andExpect(status().isCreated())
                .andReturn();

        Long docId = ((Number) JsonPath.read(upload.getResponse().getContentAsString(), "$.id")).longValue();
        assertEquals(1, contentRepository.count());

        mockMvc.perform(get(API + "/vehicles/{id}/documents/{docId}/file", vehicleId, docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contextPath(API))
                .andExpect(status().isOk())
                .andExpect(content().bytes(payload));

        mockMvc.perform(delete(API + "/vehicles/{id}/documents/{docId}", vehicleId, docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contextPath(API))
                .andExpect(status().isNoContent());

        assertEquals(0, contentRepository.count());
    }
}
