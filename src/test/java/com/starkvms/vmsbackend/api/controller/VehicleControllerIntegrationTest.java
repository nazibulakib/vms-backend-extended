package com.starkvms.vmsbackend.api.controller;

import com.jayway.jsonpath.JsonPath;
import com.starkvms.vmsbackend.TestAuthSupport;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.DriverRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.MaintenanceRecordRepository;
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

import java.time.LocalDate;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class VehicleControllerIntegrationTest {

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
    private DriverRepository driverRepository;

    @Autowired
    private VehicleDocumentRepository documentRepository;

    @Autowired
    private MaintenanceRecordRepository maintenanceRepository;

    private String accessToken;

    @BeforeEach
    void clearAndAuthenticate() throws Exception {
        maintenanceRepository.deleteAll();
        documentRepository.deleteAll();
        vehicleRepository.deleteAll();
        driverRepository.deleteAll();

        MvcResult login = mockMvc.perform(post(API + "/auth/login").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"" + TestAuthSupport.USERNAME
                                + "\",\"password\":\"" + TestAuthSupport.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    void supportsCreateListReadUpdateStatusPatchAndDelete() throws Exception {
        MvcResult createResult = mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson("abc-123", "Stark Group", "Truck", "Volvo", "FH", "ACTIVE"))))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.vehicleNumber").value("ABC-123"))
                .andExpect(jsonPath("$.company").value("Stark Group"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        Long id = ((Number) JsonPath.read(createResult.getResponse().getContentAsString(), "$.id"))
                .longValue();

        mockMvc.perform(withAuth(get(API + "/vehicles").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].vehicleNumber").value("ABC-123"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));

        mockMvc.perform(withAuth(get(API + "/vehicles/{id}", id).contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.model").value("FH"));

        mockMvc.perform(withAuth(put(API + "/vehicles/{id}", id).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson("def-456", "Stark Transport", "Truck", "Volvo", "FH16", "MAINTENANCE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleNumber").value("DEF-456"))
                .andExpect(jsonPath("$.company").value("Stark Transport"))
                .andExpect(jsonPath("$.status").value("MAINTENANCE"));

        mockMvc.perform(withAuth(patch(API + "/vehicles/{id}/status", id).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        mockMvc.perform(withAuth(delete(API + "/vehicles/{id}", id).contextPath(API)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(withAuth(get(API + "/vehicles/{id}", id).contextPath(API)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Vehicle with id " + id + " was not found."));
    }

    @Test
    void supportsServerSideSearchFilteringSortingAndPagination() throws Exception {
        Long id1 = createVehicle("AAA-100", "Stark Logistics", "Truck", "Volvo", "FH", "ACTIVE");
        Long id2 = createVehicle("BBB-200", "Apex Freight", "Van", "Toyota", "Hiace", "MAINTENANCE");
        Long id3 = createVehicle("CCC-300", "Stark Logistics", "Sedan", "Honda", "Civic", "INACTIVE");

        // Create and assign a driver to id2 so search by driver name works
        MvcResult driverRes = mockMvc.perform(withAuth(post(API + "/drivers").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Kamal Hasan\",\"phone\":\"+8801711000111\",\"licenseNumber\":\"DL-9001\",\"status\":\"ACTIVE\"}")))
                .andExpect(status().isCreated())
                .andReturn();
        Long driverId = ((Number) JsonPath.read(driverRes.getResponse().getContentAsString(), "$.id")).longValue();
        mockMvc.perform(withAuth(put(API + "/vehicles/{id}/driver", id2).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"driverId\":" + driverId + "}")))
                .andExpect(status().isOk());

        // Attach expired doc to id1, expiring-soon doc to id2, no-expiry doc to id3
        mockMvc.perform(withAuth(multipart(API + "/vehicles/{id}/documents", id1).file(
                        new MockMultipartFile("file", "reg.pdf", "application/pdf", "pdf".getBytes()))
                        .param("documentType", "REGISTRATION")
                        .param("expiryDate", LocalDate.now().minusDays(5).toString())
                        .contextPath(API)))
                .andExpect(status().isCreated());

        mockMvc.perform(withAuth(multipart(API + "/vehicles/{id}/documents", id2).file(
                        new MockMultipartFile("file", "ins.pdf", "application/pdf", "pdf".getBytes()))
                        .param("documentType", "INSURANCE")
                        .param("expiryDate", LocalDate.now().plusDays(10).toString())
                        .contextPath(API)))
                .andExpect(status().isCreated());

        // Search by vehicleNumber
        mockMvc.perform(withAuth(get(API + "/vehicles").param("search", "BBB-200").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id2));

        // Search by assigned driver name
        mockMvc.perform(withAuth(get(API + "/vehicles").param("search", "kamal").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].vehicleNumber").value("BBB-200"));

        // Filter by status
        mockMvc.perform(withAuth(get(API + "/vehicles").param("status", "INACTIVE").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id3));

        // Filter by expiryStatus
        mockMvc.perform(withAuth(get(API + "/vehicles").param("expiryStatus", "EXPIRED").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id1));

        mockMvc.perform(withAuth(get(API + "/vehicles").param("expiryStatus", "EXPIRING_SOON").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id2));

        // Pagination and descending sort
        mockMvc.perform(withAuth(get(API + "/vehicles")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortBy", "vehicleNumber")
                        .param("sortDir", "desc")
                        .contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.items[0].vehicleNumber").value("CCC-300"))
                .andExpect(jsonPath("$.items[1].vehicleNumber").value("BBB-200"));

        mockMvc.perform(withAuth(get(API + "/vehicles")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sortBy", "vehicleNumber")
                        .param("sortDir", "desc")
                        .contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true))
                .andExpect(jsonPath("$.items[0].vehicleNumber").value("AAA-100"));

        // Invalid sortBy rejected against allowlist
        mockMvc.perform(withAuth(get(API + "/vehicles").param("sortBy", "nonExistent").contextPath(API)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void editingVehiclePreservesMaintenanceDocumentsAndDriver() throws Exception {
        Long id = createVehicle("KEEP-101", "Stark Group", "Truck", "Volvo", "FH", "ACTIVE");

        MvcResult driverRes = mockMvc.perform(withAuth(post(API + "/drivers").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Tariqul Islam\",\"phone\":\"+8801711223344\",\"licenseNumber\":\"DL-777\",\"status\":\"ACTIVE\"}")))
                .andExpect(status().isCreated())
                .andReturn();
        Long driverId = ((Number) JsonPath.read(driverRes.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(withAuth(put(API + "/vehicles/{id}/driver", id).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"driverId\":" + driverId + "}")))
                .andExpect(status().isOk());

        mockMvc.perform(withAuth(post(API + "/vehicles/{id}/maintenance", id).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"serviceDate\":\"" + LocalDate.now().minusDays(10)
                                + "\",\"maintenanceType\":\"Oil Change\",\"cost\":250.00,\"vendor\":\"Stark Garage\"}")))
                .andExpect(status().isCreated());

        mockMvc.perform(withAuth(put(API + "/vehicles/{id}", id).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson("KEEP-101", "Stark Logistics", "Truck", "Volvo", "FH500", "MAINTENANCE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driver.id").value(driverId))
                .andExpect(jsonPath("$.maintenanceCount").value(1))
                .andExpect(jsonPath("$.totalMaintenanceCost").value(250.0));
    }

    @Test
    void rejectsInvalidVehicleStatusAndDuplicateNumber() throws Exception {
        mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson("ABC-123", "Stark Group", "Truck", "Volvo", "FH", "RETIRED"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson("ABC-123", "Stark Group", "Truck", "Volvo", "FH", "ACTIVE"))))
                .andExpect(status().isCreated());

        mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson(" abc-123 ", "Different Company", "Truck", "Volvo", "FH", "ACTIVE"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("A vehicle with this vehicle number already exists."));
    }

    @Test
    void reportsBeanValidationErrorsAsBadRequest() throws Exception {
        mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"vehicleNumber\":\" \",\"company\":\"Stark Group\",\"type\":\"Truck\",\"brand\":\"Volvo\",\"model\":\"FH\",\"status\":\"ACTIVE\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vehicle number is required"));
    }

    @Test
    void rejectsVehicleAccessWithoutBearerToken() throws Exception {
        mockMvc.perform(get(API + "/vehicles").contextPath(API))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required."));
    }

    private Long createVehicle(String number, String company, String type, String brand, String model, String status)
            throws Exception {
        MvcResult result = mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content(vehicleJson(number, company, type, brand, model, status))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private <T extends AbstractMockHttpServletRequestBuilder<T>> T withAuth(T request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    }

    private String vehicleJson(String vehicleNumber, String company, String type,
                               String brand, String model, String status) {
        return "{\"vehicleNumber\":\"%s\",\"company\":\"%s\",\"type\":\"%s\",\"brand\":\"%s\",\"model\":\"%s\",\"status\":\"%s\"}"
                .formatted(vehicleNumber, company, type, brand, model, status);
    }
}
