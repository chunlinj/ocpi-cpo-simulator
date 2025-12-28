package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.Cdr;
import com.ocpi.cpo.service.CdrsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * OCPI CDRs Controller.
 * Provides endpoints for CDR retrieval with pagination.
 * Requirements: 5.3
 */
@RestController
@RequestMapping("/ocpi/2.2.1/cpo/cdrs")
@RequiredArgsConstructor
@Slf4j
public class CdrsController {

    private final CdrsService cdrsService;

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    /**
     * GET /ocpi/2.2.1/cpo/cdrs
     * Retrieve CDRs with pagination and optional date filtering.
     * Requirements: 5.3
     *
     * @param dateFrom Optional filter for CDRs modified after this timestamp
     * @param offset Pagination offset (default: 0)
     * @param limit Pagination limit (default: 50, max: 100)
     * @return Paginated list of CDRs with X-Total-Count and X-Limit headers
     */
    @GetMapping
    public ResponseEntity<OcpiResponse<List<Cdr>>> getCdrs(
            @RequestParam(value = "date_from", required = false) Instant dateFrom,
            @RequestParam(value = "offset", defaultValue = "0") int offset,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        
        log.debug("GET /ocpi/2.2.1/cpo/cdrs - dateFrom: {}, offset: {}, limit: {}", 
                dateFrom, offset, limit);
        
        // Validate and cap limit
        int effectiveLimit = Math.min(Math.max(1, limit), MAX_LIMIT);
        int pageNumber = offset / effectiveLimit;
        
        Pageable pageable = PageRequest.of(pageNumber, effectiveLimit);
        Page<Cdr> cdrsPage = cdrsService.getCdrs(pageable, dateFrom);
        long totalCount = cdrsService.getTotalCount(dateFrom);
        
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(totalCount))
                .header("X-Limit", String.valueOf(effectiveLimit))
                .body(OcpiResponse.success(cdrsPage.getContent()));
    }
}
