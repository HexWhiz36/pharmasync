package com.pharmasync.hq.controller;

import com.pharmasync.hq.dto.CreateMedicineRequest;
import com.pharmasync.hq.dto.MedicineResponse;
import com.pharmasync.hq.dto.UpdatePriceRequest;
import com.pharmasync.hq.service.CatalogueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalogue")
@Tag(name = "Catalogue", description = "Medicine catalogue, pack hierarchies, and regional pricing")
public class CatalogueController {

    private final CatalogueService catalogueService;

    public CatalogueController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping
    @Operation(summary = "List active medicines (paginated)")
    public Page<MedicineResponse> listMedicines(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return catalogueService.listMedicines(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create medicine with Box -> Strip -> Tablet pack hierarchy and regional price")
    public MedicineResponse createMedicine(@Valid @RequestBody CreateMedicineRequest request) {
        return catalogueService.createMedicine(request);
    }

    @PutMapping("/{medicineId}/prices")
    @Operation(summary = "Update regional price and publish PriceChangedEvent for branch sync")
    public MedicineResponse updatePrice(
            @PathVariable UUID medicineId,
            @Valid @RequestBody UpdatePriceRequest request
    ) {
        return catalogueService.updateRegionalPrice(medicineId, request);
    }
}
