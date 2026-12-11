package com.pharmasync.branch.controller;

import com.pharmasync.branch.dto.PosReceiveRequest;
import com.pharmasync.branch.dto.PosReturnRequest;
import com.pharmasync.branch.dto.PosSaleRequest;
import com.pharmasync.branch.dto.PosSaleResponse;
import com.pharmasync.branch.dto.PosStockCountRequest;
import com.pharmasync.branch.service.PosOperationService;
import com.pharmasync.branch.service.SyncWorkerService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.UUID;

@Controller
public class PosUiController {

    private final PosOperationService posService;
    private final SyncWorkerService syncWorkerService;

    public PosUiController(PosOperationService posService, SyncWorkerService syncWorkerService) {
        this.posService = posService;
        this.syncWorkerService = syncWorkerService;
    }

    @GetMapping({"/", "/pos"})
    public String posCounter(Model model) {
        model.addAttribute("syncStatus", syncWorkerService.getSyncStatus());
        model.addAttribute("medicines", posService.listCatalogue(PageRequest.of(0, 50)).getContent());
        model.addAttribute("batches", posService.listBatches(PageRequest.of(0, 50)).getContent());
        model.addAttribute("outbox", posService.listOutbox(PageRequest.of(0, 25)).getContent());
        model.addAttribute("receipts", posService.listReceipts(PageRequest.of(0, 10)).getContent());
        return "pos";
    }

    @PostMapping("/pos/sales")
    public String submitSale(
            @RequestParam UUID medicineId,
            @RequestParam String packTier,
            @RequestParam int quantity,
            @RequestParam(required = false) String prescriberRegNo,
            @RequestParam(required = false) String patientName,
            @RequestParam(required = false) LocalDate prescriptionDate,
            RedirectAttributes redirectAttributes
    ) {
        try {
            PosSaleResponse response = posService.recordSale(new PosSaleRequest(
                    medicineId, packTier, quantity, prescriberRegNo, patientName, prescriptionDate));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Sale recorded (" + response.receiptNumber() + "), total=" + response.totalAmount());
            redirectAttributes.addFlashAttribute("lastReceipt", response.printedReceipt());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos";
    }

    @PostMapping("/pos/receive")
    public String submitReceive(
            @RequestParam UUID medicineId,
            @RequestParam String batchNumber,
            @RequestParam LocalDate expiryDate,
            @RequestParam int quantity,
            RedirectAttributes redirectAttributes
    ) {
        try {
            posService.recordReceive(new PosReceiveRequest(null, medicineId, batchNumber, expiryDate, quantity));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Received " + quantity + " units into batch " + batchNumber);
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos";
    }

    @PostMapping("/pos/returns")
    public String submitReturn(
            @RequestParam UUID batchId,
            @RequestParam int quantity,
            RedirectAttributes redirectAttributes
    ) {
        try {
            posService.recordReturn(new PosReturnRequest(batchId, quantity));
            redirectAttributes.addFlashAttribute("successMessage", "Recorded return of " + quantity + " units");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos";
    }

    @PostMapping("/pos/stock-counts")
    public String submitStockCount(
            @RequestParam UUID batchId,
            @RequestParam int countedQuantity,
            RedirectAttributes redirectAttributes
    ) {
        try {
            posService.recordStockCount(new PosStockCountRequest(batchId, countedQuantity));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Stock count adjusted batch to " + countedQuantity + " units");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos";
    }

    @PostMapping("/pos/sync")
    public String triggerSync(RedirectAttributes redirectAttributes) {
        var status = syncWorkerService.syncNow();
        if (status.lastSyncError() == null) {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Sync succeeded. Pending ops: " + status.pendingOperationsCount());
        } else {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Offline/Sync retry queued: " + status.lastSyncError());
        }
        return "redirect:/pos";
    }
}
