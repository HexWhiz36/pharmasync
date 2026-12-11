package com.pharmasync.hq.controller;

import com.pharmasync.hq.service.BatchService;
import com.pharmasync.hq.service.RecallService;
import com.pharmasync.hq.service.ReorderingService;
import com.pharmasync.hq.service.ReportService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardUiController {

    private final ReportService reportService;
    private final BatchService batchService;
    private final RecallService recallService;
    private final ReorderingService reorderingService;

    public DashboardUiController(
            ReportService reportService,
            BatchService batchService,
            RecallService recallService,
            ReorderingService reorderingService
    ) {
        this.reportService = reportService;
        this.batchService = batchService;
        this.recallService = recallService;
        this.reorderingService = reorderingService;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        model.addAttribute("summary", reportService.getDashboardSummary());
        model.addAttribute("batches", batchService.listBatches(PageRequest.of(0, 50)).getContent());
        model.addAttribute("expiringBatches", batchService.listExpiringBatches(90, PageRequest.of(0, 25)).getContent());
        model.addAttribute("recalls", recallService.getRecallReport(PageRequest.of(0, 20)).getContent());
        model.addAttribute("stockTasks", reportService.getStockCountTasks(PageRequest.of(0, 20)).getContent());
        model.addAttribute("reorders", reorderingService.calculateSuggestions(PageRequest.of(0, 20)).getContent());
        return "dashboard";
    }
}
