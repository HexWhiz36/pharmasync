package com.pharmasync.hq.controller;

import com.pharmasync.hq.dto.IssueRecallRequest;
import com.pharmasync.hq.dto.RecallReportItem;
import com.pharmasync.hq.service.RecallService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recalls")
@Tag(name = "Recalls", description = "Batch recall issuance and post-recall audit reporting")
public class RecallController {

    private final RecallService recallService;

    public RecallController(RecallService recallService) {
        this.recallService = recallService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Issue a batch recall and publish RecallIssuedEvent")
    public RecallReportItem issueRecall(@Valid @RequestBody IssueRecallRequest request) {
        return recallService.issueRecall(request);
    }

    @GetMapping("/report")
    @Operation(summary = "Get recall report with on-hand stock per branch and units sold after recall")
    public Page<RecallReportItem> getRecallReport(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return recallService.getRecallReport(pageable);
    }
}
