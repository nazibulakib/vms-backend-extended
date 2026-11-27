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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class DriverAndDashboardControllerIntegrationTest {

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
    void setup() throws Exception {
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
    void enforcesDriverCrudDuplicateLicenseAssignmentConflictsAndDashboardSummary() throws Exception {
        Long driver1 = createDriver("Arif Rahman", "+8801711111111", "dl-1001", "ACTIVE");
        Long driver2 = createDriver("Sadia Akter", "+8801722222222", "dl-1002", "INACTIVE");

        // Duplicate license number rejected
        mockMvc.perform(withAuth(post(API + "/drivers").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Other\",\"phone\":\"+8801733333333\",\"licenseNumber\":\" DL-1001 \",\"status\":\"ACTIVE\"}")))
                .andExpect(status().isConflict());

        Long vehicle1 = createVehicle("DRV-100", "ACTIVE");
        Long vehicle2 = createVehicle("DRV-200", "MAINTENANCE");

        // Inactive driver cannot be assigned
        mockMvc.perform(withAuth(put(API + "/vehicles/{id}/driver", vehicle1).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"driverId\":" + driver2 + "}")))
                .andExpect(status().isConflict());

        // Assign active driver1 to vehicle1
        mockMvc.perform(withAuth(put(API + "/vehicles/{id}/driver", vehicle1).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"driverId\":" + driver1 + "}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driver.id").value(driver1));

        // Visible from driver detail
        mockMvc.perform(withAuth(get(API + "/drivers/{id}", driver1).contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicle.vehicleNumber").value("DRV-100"));

        // Assigning driver1 to vehicle2 while still assigned to vehicle1 fails with conflict
        mockMvc.perform(withAuth(put(API + "/vehicles/{id}/driver", vehicle2).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"driverId\":" + driver1 + "}")))
                .andExpect(status().isConflict());

        // Setting assigned driver1 to INACTIVE fails with conflict
        mockMvc.perform(withAuth(put(API + "/drivers/{id}", driver1).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"Arif Rahman\",\"phone\":\"+8801711111111\",\"licenseNumber\":\"DL-1001\",\"status\":\"INACTIVE\"}")))
                .andExpect(status().isConflict());

        // Deleting assigned driver1 fails with conflict
        mockMvc.perform(withAuth(delete(API + "/drivers/{id}", driver1).contextPath(API)))
                .andExpect(status().isConflict());

        // Add expired document & maintenance record for dashboard verification
        mockMvc.perform(withAuth(multipart(API + "/vehicles/{id}/documents", vehicle1)
                        .file(new MockMultipartFile("file", "tax.pdf", "application/pdf", "pdf".getBytes()))
                        .param("documentType", "TAX_TOKEN")
                        .param("expiryDate", LocalDate.now().minusDays(2).toString())
                        .contextPath(API)))
                .andExpect(status().isCreated());

        mockMvc.perform(withAuth(post(API + "/vehicles/{id}/maintenance", vehicle2).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"serviceDate\":\"" + LocalDate.now() + "\",\"maintenanceType\":\"Brake Repair\",\"cost\":450.00,\"vendor\":\"Apex Motors\"}")))
                .andExpect(status().isCreated());

        // Verify dashboard summary aggregates
        mockMvc.perform(withAuth(get(API + "/dashboard/summary").contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalVehicles").value(2))
                .andExpect(jsonPath("$.activeVehicles").value(1))
                .andExpect(jsonPath("$.maintenanceVehicles").value(1))
                .andExpect(jsonPath("$.assignedVehicles").value(1))
                .andExpect(jsonPath("$.totalDrivers").value(2))
                .andExpect(jsonPath("$.activeDrivers").value(1))
                .andExpect(jsonPath("$.expiredDocumentsCount").value(1))
                .andExpect(jsonPath("$.vehiclesWithExpiredDocsCount").value(1))
                .andExpect(jsonPath("$.totalMaintenanceRecords").value(1))
                .andExpect(jsonPath("$.totalMaintenanceCost").value(450.0));

        // Unassign driver1 from vehicle1, then delete driver1 succeeds
        mockMvc.perform(withAuth(delete(API + "/vehicles/{id}/driver", vehicle1).contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driver").doesNotExist());

        mockMvc.perform(withAuth(delete(API + "/drivers/{id}", driver1).contextPath(API)))
                .andExpect(status().isNoContent());
    }

    @Test
    void rejectsUnauthenticatedDashboardAndDriverRequests() throws Exception {
        mockMvc.perform(get(API + "/dashboard/summary").contextPath(API))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(API + "/drivers").contextPath(API))
                .andExpect(status().isUnauthorized());
    }

    private Long createDriver(String name, String phone, String license, String status) throws Exception {
        MvcResult result = mockMvc.perform(withAuth(post(API + "/drivers").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"%s\",\"phone\":\"%s\",\"licenseNumber\":\"%s\",\"status\":\"%s\"}"
                                .formatted(name, phone, license, status))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private Long createVehicle(String number, String status) throws Exception {
        MvcResult result = mockMvc.perform(withAuth(post(API + "/vehicles").contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"vehicleNumber\":\"%s\",\"company\":\"Stark\",\"type\":\"Truck\",\"brand\":\"Volvo\",\"model\":\"FH\",\"status\":\"%s\"}"
                                .formatted(number, status))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private <T extends AbstractMockHttpServletRequestBuilder<T>> T withAuth(T request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    }
}
