package com.pharmasync.branch;

import com.pharmasync.branch.config.BranchProperties;
import com.pharmasync.branch.config.SecurityConfig;
import com.pharmasync.branch.controller.GlobalExceptionHandler;
import com.pharmasync.branch.controller.PosController;
import com.pharmasync.branch.dto.SyncStatusResponse;
import com.pharmasync.branch.service.PosOperationService;
import com.pharmasync.branch.service.SyncWorkerService;
import com.pharmasync.domain.sync.MissingPrescriptionException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PosController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(BranchProperties.class)
@ActiveProfiles("test")
class BranchPosWebMvcSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PosOperationService posService;

    @MockitoBean
    private SyncWorkerService syncWorkerService;

    @Test
    void shouldRejectAnonymousAccessToPosApi() throws Exception {
        mockMvc.perform(get("/api/v1/pos/sync/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Authentication Required"));
    }

    @Test
    @WithMockUser(username = "test_staff", roles = "BRANCH_STAFF")
    void shouldReturnProblemDetail400WhenPrescriptionDetailsMissing() throws Exception {
        when(posService.recordSale(any()))
                .thenThrow(new MissingPrescriptionException("Prescription-only medicine requires prescriberRegNo"));

        mockMvc.perform(post("/api/v1/pos/sales")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "medicineId": "%s",
                                  "packTier": "TABLET",
                                  "quantity": 2
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Prescription Required"));
    }

    @Test
    @WithMockUser(username = "test_staff", roles = "BRANCH_STAFF")
    void shouldReturnSyncStatusForBranchStaff() throws Exception {
        when(syncWorkerService.getSyncStatus()).thenReturn(
                new SyncStatusResponse("BR-001", "Dhaka Central Branch", 3, 10, 7, 4, Instant.now(), Instant.now(), null));

        mockMvc.perform(get("/api/v1/pos/sync/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branchId").value("BR-001"))
                .andExpect(jsonPath("$.pendingOperationsCount").value(3));
    }
}
