package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.Tariff;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.service.TariffsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * OCPI Tariffs Controller.
 * Provides endpoints for retrieving tariff information.
 * Requirements: 5.5.1
 */
@RestController
@RequestMapping("/ocpi/2.2.1/cpo/tariffs")
@RequiredArgsConstructor
@Slf4j
public class TariffsController {

    private static final String X_TOTAL_COUNT = "X-Total-Count";
    private static final String X_LIMIT = "X-Limit";
    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    private final TariffsService tariffsService;

    /**
     * GET /ocpi/2.2.1/cpo/tariffs - Get all tariffs with pagination.
     * Requirements: 5.5.1, 9.5
     *
     * @param dateFrom Optional filter for tariffs modified after this timestamp
     * @param offset Pagination offset (default 0)
     * @param limit Pagination limit (default 50, max 100)
     * @return Paginated list of tariffs
     */
    @GetMapping
    public ResponseEntity<OcpiResponse<List<Tariff>>> getTariffs(
            @RequestParam(value = "date_from", required = false) Instant dateFrom,
            @RequestParam(value = "offset", defaultValue = "0") int offset,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {

        log.debug("GET /ocpi/2.2.1/cpo/tariffs - dateFrom: {}, offset: {}, limit: {}",
                dateFrom, offset, limit);

        // Validate and constrain limit
        int effectiveLimit = Math.min(Math.max(1, limit), MAX_LIMIT);
        int pageNumber = offset / effectiveLimit;

        Pageable pageable = PageRequest.of(pageNumber, effectiveLimit, Sort.by("lastUpdated").descending());

        Page<Tariff> page = tariffsService.getTariffs(pageable, dateFrom);
        long totalCount = tariffsService.getTotalCount(dateFrom);

        return ResponseEntity.ok()
                .header(X_TOTAL_COUNT, String.valueOf(totalCount))
                .header(X_LIMIT, String.valueOf(effectiveLimit))
                .body(OcpiResponse.success(page.getContent()));
    }

    /**
     * GET /ocpi/2.2.1/cpo/tariffs/{tariff_id} - Get a specific tariff.
     * Requirements: 5.5.1
     *
     * @param tariffId The tariff ID
     * @return The tariff with all elements and price components
     */
    @GetMapping("/{tariff_id}")
    public ResponseEntity<OcpiResponse<Tariff>> getTariff(
            @PathVariable("tariff_id") String tariffId) {

        log.debug("GET /ocpi/2.2.1/cpo/tariffs/{}", tariffId);

        Tariff tariff = tariffsService.getTariff(tariffId)
                .orElseThrow(() -> new OcpiClientException(
                        String.format("Tariff %s not found", tariffId), 2003));

        return ResponseEntity.ok(OcpiResponse.success(tariff));
    }
}
