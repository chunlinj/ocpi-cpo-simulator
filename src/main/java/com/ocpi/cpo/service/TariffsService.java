package com.ocpi.cpo.service;

import com.ocpi.cpo.entity.Tariff;
import com.ocpi.cpo.entity.TariffElement;
import com.ocpi.cpo.entity.PriceComponent;
import com.ocpi.cpo.exception.OcpiClientException;
import com.ocpi.cpo.repository.TariffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Service for managing OCPI Tariffs.
 * Requirements: 5.5.1, 5.5.2, 5.5.3
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TariffsService {

    private final TariffRepository tariffRepository;

    /**
     * Get all tariffs with pagination and optional date filtering.
     * Requirements: 5.5.1
     *
     * @param pageable Pagination parameters
     * @param dateFrom Optional filter for tariffs modified after this timestamp
     * @return Page of tariffs
     */
    @Transactional(readOnly = true)
    public Page<Tariff> getTariffs(Pageable pageable, Instant dateFrom) {
        log.debug("Getting tariffs with pagination: {}, dateFrom: {}", pageable, dateFrom);

        if (dateFrom != null) {
            return tariffRepository.findByLastUpdatedGreaterThanEqual(dateFrom, pageable);
        }
        return tariffRepository.findAll(pageable);
    }

    /**
     * Get total count of tariffs, optionally filtered by date.
     * Requirements: 5.5.1
     *
     * @param dateFrom Optional filter for tariffs modified after this timestamp
     * @return Total count of tariffs
     */
    @Transactional(readOnly = true)
    public long getTotalCount(Instant dateFrom) {
        if (dateFrom != null) {
            return tariffRepository.countByLastUpdatedGreaterThanEqual(dateFrom);
        }
        return tariffRepository.count();
    }

    /**
     * Get a specific tariff by ID.
     * Requirements: 5.5.1
     *
     * @param tariffId The tariff ID
     * @return Optional containing the tariff if found
     */
    @Transactional(readOnly = true)
    public Optional<Tariff> getTariff(String tariffId) {
        log.debug("Getting tariff: {}", tariffId);
        return tariffRepository.findById(tariffId);
    }

    /**
     * Save a tariff (create or update).
     * Requirements: 5.5.1, 5.5.2
     *
     * @param tariff The tariff to save
     * @return The saved tariff
     */
    @Transactional
    public Tariff saveTariff(Tariff tariff) {
        log.info("Saving tariff: {}", tariff.getId());
        tariff.setLastUpdated(Instant.now());
        
        // Ensure bidirectional relationships are properly set
        if (tariff.getElements() != null) {
            int order = 1;
            for (TariffElement element : tariff.getElements()) {
                element.setTariff(tariff);
                element.setElementOrder(order++);
                if (element.getPriceComponents() != null) {
                    for (PriceComponent component : element.getPriceComponents()) {
                        component.setTariffElement(element);
                    }
                }
            }
        }
        
        return tariffRepository.save(tariff);
    }

    /**
     * Delete a tariff by ID.
     * Requirements: 5.5.3
     *
     * @param tariffId The tariff ID to delete
     * @throws OcpiClientException if tariff not found
     */
    @Transactional
    public void deleteTariff(String tariffId) {
        log.info("Deleting tariff: {}", tariffId);
        
        if (!tariffRepository.existsById(tariffId)) {
            throw new OcpiClientException(
                    String.format("Tariff %s not found", tariffId), 2003);
        }
        
        tariffRepository.deleteById(tariffId);
    }
}
