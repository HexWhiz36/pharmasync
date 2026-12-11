package com.pharmasync.hq;

import com.pharmasync.domain.catalogue.DosageForm;
import com.pharmasync.domain.sync.dto.SyncBatchResponse;
import com.pharmasync.hq.config.HqInventoryProperties;
import com.pharmasync.hq.config.HqSecurityProperties;
import com.pharmasync.hq.config.SecurityConfig;
import com.pharmasync.hq.controller.CatalogueController;
import com.pharmasync.hq.controller.GlobalExceptionHandler;
import com.pharmasync.hq.controller.SyncController;
import com.pharmasync.hq.dto.MedicineResponse;
import com.pharmasync.hq.service.CatalogueService;
import com.pharmasync.hq.service.SyncReplayService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CatalogueController.class, SyncController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({HqSecurityProperties.class, HqInventoryProperties.class})
@ActiveProfiles("test")
class HeadOfficeWebMvcSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogueService catalogueService;

    @MockitoBean
    private SyncReplayService syncReplayService;

    @Test
    void shouldRejectUnauthenticatedRequestsWithProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/catalogue"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Authentication Required"));
    }

    @Test
    @WithMockUser(username = "test_branch_001", roles = "BRANCH_DEVICE")
    void shouldForbidBranchDeviceFromHqAdminCatalogueEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/catalogue"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Access Denied"));
    }

    @Test
    @WithMockUser(username = "test_hq_admin", roles = "HQ_ADMIN")
    void shouldReturnRfc9457ProblemDetailOnInvalidMedicinePayload() throws Exception {
        mockMvc.perform(post("/api/v1/catalogue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "",
                                  "genericName": "Paracetamol",
                                  "brandName": "Napa",
                                  "strength": "500mg",
                                  "dosageForm": "TABLET",
                                  "unitsPerStrip": 10,
                                  "stripsPerBox": 10,
                                  "prescriptionOnly": false,
                                  "defaultRegionCode": "DHAKA",
                                  "defaultUnitPrice": 1.20
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors.sku").exists());
    }

    @Test
    @WithMockUser(username = "test_hq_admin", roles = "HQ_ADMIN")
    void shouldReturnPaginatedCatalogueForHqAdmin() throws Exception {
        MedicineResponse item = new MedicineResponse(
                UUID.randomUUID(), "MED-1", "Paracetamol", "Napa", "500mg",
                DosageForm.TABLET, 10, 10, 100, false, true, 1L, Instant.now(),
                Map.of("DHAKA", new BigDecimal("1.20")));
        when(catalogueService.listMedicines(any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/catalogue?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sku").value("MED-1"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @WithMockUser(username = "test_branch_001", roles = "BRANCH_DEVICE")
    void shouldAllowBranchDeviceToSyncBatch() throws Exception {
        when(syncReplayService.processSyncBatch(eq("test_branch_001"), any()))
                .thenReturn(new SyncBatchResponse("BR-001", 5L, 10L, List.of(), List.of(), List.of(), List.of()));

        mockMvc.perform(post("/api/v1/sync/batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "branchId": "BR-001",
                                  "lastKnownDeltaClock": 0,
                                  "operations": []
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branchId").value("BR-001"))
                .andExpect(jsonPath("$.acknowledgedLogicalClock").value(5));
    }
}
