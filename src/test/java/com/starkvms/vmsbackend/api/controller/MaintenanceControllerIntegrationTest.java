package com.starkvms.vmsbackend.api.controller;

import com.jayway.jsonpath.JsonPath;
import com.starkvms.vmsbackend.TestAuthSupport;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.MaintenanceRecordRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class MaintenanceControllerIntegrationTest {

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
    private MaintenanceRecordRepository maintenanceRepository;

    private String accessToken;
    private Long vehicleId;

    @BeforeEach
    void setup() throws Exception {
        maintenanceRepository.deleteAll();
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
                        .content("{\"vehicleNumber\":\"MNT-101\",\"company\":\"Stark\",\"type\":\"Van\",\"brand\":\"Toyota\",\"model\":\"Hiace\",\"status\":\"MAINTENANCE\"}")))
                .andExpect(status().isCreated())
                .andReturn();
        vehicleId = ((Number) JsonPath.read(vRes.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void createsListsNewestFirstTotalsAndDeletesMaintenanceRecords() throws Exception {
        String olderDate = LocalDate.now().minusDays(20).toString();
        String newerDate = LocalDate.now().minusDays(2).toString();

        mockMvc.perform(withAuth(post(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"serviceDate\":\"" + olderDate + "\",\"maintenanceType\":\"Tire Replacement\",\"cost\":320.50,\"vendor\":\"Metro Tires\",\"notes\":\"Front pair\"}")))
                .andExpect(status().isCreated());

        MvcResult secondRes = mockMvc.perform(withAuth(post(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"serviceDate\":\"" + newerDate + "\",\"maintenanceType\":\"Scheduled Service\",\"cost\":179.50,\"vendor\":\"Stark Garage\"}")))
                .andExpect(status().isCreated())
                .andReturn();
        Long secondId = ((Number) JsonPath.read(secondRes.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(withAuth(get(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecords").value(2))
                .andExpect(jsonPath("$.totalCost").value(500.0))
                .andExpect(jsonPath("$.latestServiceDate").value(newerDate))
                .andExpect(jsonPath("$.records[0].serviceDate").value(newerDate))
                .andExpect(jsonPath("$.records[1].serviceDate").value(olderDate));

        mockMvc.perform(withAuth(delete(API + "/vehicles/{id}/maintenance/{recId}", vehicleId, secondId).contextPath(API)))
                .andExpect(status().isNoContent());

        mockMvc.perform(withAuth(get(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecords").value(1))
                .andExpect(jsonPath("$.totalCost").value(320.5));
    }

    @Test
    void validatesFutureDatesAndNegativeCosts() throws Exception {
        String futureDate = LocalDate.now().plusDays(1).toString();
        mockMvc.perform(withAuth(post(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"serviceDate\":\"" + futureDate + "\",\"maintenanceType\":\"Oil Change\",\"cost\":100.00,\"vendor\":\"Garage\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Service date cannot be in the future"));

        mockMvc.perform(withAuth(post(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API)
                        .contentType(APPLICATION_JSON)
                        .content("{\"serviceDate\":\"" + LocalDate.now() + "\",\"maintenanceType\":\"Oil Change\",\"cost\":-10.00,\"vendor\":\"Garage\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cost must be zero or greater"));
    }

    @Test
    void rejectsUnauthenticatedMaintenanceAccess() throws Exception {
        mockMvc.perform(get(API + "/vehicles/{id}/maintenance", vehicleId).contextPath(API))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    }
}
