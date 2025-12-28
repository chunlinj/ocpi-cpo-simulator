package com.ocpi.cpo.controller;

import com.ocpi.cpo.dto.OcpiResponse;
import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.service.SessionsService;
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
 * OCPI Sessions Controller.
 * Provides endpoints for session retrieval with pagination.
 * Requirements: 4.4
 */
@RestController
@RequestMapping("/ocpi/2.2.1/cpo/sessions")
@RequiredArgsConstructor
@Slf4j
public class SessionsController {

    private final SessionsService sessionsService;

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    /**
     * GET /ocpi/2.2.1/cpo/sessions
     * Retrieve sessions with pagination and optional date filtering.
     * Requirements: 4.4
     *
     * @param dateFrom Optional filter for sessions modified after this timestamp
     * @param offset Pagination offset (default: 0)
     * @param limit Pagination limit (default: 50, max: 100)
     * @return Paginated list of sessions with X-Total-Count and X-Limit headers
     */
    @GetMapping
    public ResponseEntity<OcpiResponse<List<Session>>> getSessions(
            @RequestParam(value = "date_from", required = false) Instant dateFrom,
            @RequestParam(value = "offset", defaultValue = "0") int offset,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        
        log.debug("GET /ocpi/2.2.1/cpo/sessions - dateFrom: {}, offset: {}, limit: {}", 
                dateFrom, offset, limit);
        
        // Validate and cap limit
        int effectiveLimit = Math.min(Math.max(1, limit), MAX_LIMIT);
        int pageNumber = offset / effectiveLimit;
        
        Pageable pageable = PageRequest.of(pageNumber, effectiveLimit);
        Page<Session> sessionsPage = sessionsService.getSessions(pageable, dateFrom);
        long totalCount = sessionsService.getTotalCount(dateFrom);
        
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(totalCount))
                .header("X-Limit", String.valueOf(effectiveLimit))
                .body(OcpiResponse.success(sessionsPage.getContent()));
    }
}
