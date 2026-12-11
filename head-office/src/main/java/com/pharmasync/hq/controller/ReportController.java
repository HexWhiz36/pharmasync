package com.pharmasync.hq.controller;

import com.pharmasync.hq.dto.DashboardSummaryResponse;
import com.pharmasync.hq.dto.PrescriptionRegisterResponse;
import com.pharmasync.hq.dto.PriceVarianceResponse;
import com.pharmasync.hq.dto.ReorderSuggestionResponse;
import com.pharmasync.hq.dto.StockCountTaskResponse;
import com.pharmasync.hq.service.ReorderingService;
import com.pharmasync.hq.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reports & Dashboard", description = "Prescription register, reordering, conflict audits, and HQ dashboard summary")
public class ReportController {

    private final ReportService reportService;
    private final ReorderingService reorderingService;

    public ReportController(ReportService reportService, ReorderingService reorderingService) {
        this.reportService = reportService;
        this.reorderingService = reorderingService;
    }

    @GetMapping("/prescriptions")
    @Operation(summary = "List prescription register entries (paginated)")
    public Page<PrescriptionRegisterResponse> getPrescriptionRegister(
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return reportService.getPrescriptionRegister(pageable);
    }

    @GetMapping("/reordering/suggestions")
    @Operation(summary = "Calculate suggested reorder quantities using 30-day velocity, lead time, and safety stock")
    public Page<ReorderSuggestionResponse> getReorderSuggestions(
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return reorderingService.calculateSuggestions(pageable);
    }

    @GetMapping("/conflicts/price-variances")
    @Operation(summary = "List offline sales with central price variances")
    public Page<PriceVarianceResponse> getPriceVariances(
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return reportService.getPriceVariances(pageable);
    }

    @GetMapping("/conflicts/stock-count-tasks")
    @Operation(summary = "List auto-created stock count tasks from negative post-sync stock")
    public Page<StockCountTaskResponse> getStockCountTasks(
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return reportService.getStockCountTasks(pageable);
    }

    @GetMapping("/dashboard/summary")
    @Operation(summary = "Get HQ executive dashboard summary")
    public DashboardSummaryResponse getDashboardSummary() {
        return reportService.getDashboardSummary();
    }
}
