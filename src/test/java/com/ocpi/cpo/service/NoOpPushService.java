package com.ocpi.cpo.service;

import com.ocpi.cpo.dto.CommandResult;
import com.ocpi.cpo.entity.Cdr;
import com.ocpi.cpo.entity.Location;
import com.ocpi.cpo.entity.Session;
import com.ocpi.cpo.repository.RegisteredEmspRepository;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.concurrent.CompletableFuture;

/**
 * No-operation PushService for testing.
 * All push operations complete immediately without actually sending HTTP requests.
 */
public class NoOpPushService extends PushService {

    public NoOpPushService() {
        super(new NoOpRegisteredEmspRepository(), WebClient.builder());
    }

    @Override
    public CompletableFuture<Void> pushLocation(Location location) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> pushLocation(String emspId, Location location) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> pushSession(Session session) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> pushSession(String emspId, Session session) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> pushCdr(Cdr cdr) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> pushCdr(String emspId, Cdr cdr) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> sendCommandCallback(String callbackUrl, CommandResult result) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> sendCommandCallback(String callbackUrl, String emspToken, CommandResult result) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * No-op RegisteredEmspRepository for the parent constructor.
     */
    private static class NoOpRegisteredEmspRepository implements RegisteredEmspRepository {
        @Override public java.util.Optional<com.ocpi.cpo.entity.RegisteredEmsp> findByTokenC(String tokenC) { return java.util.Optional.empty(); }
        @Override public java.util.Optional<com.ocpi.cpo.entity.RegisteredEmsp> findByTokenA(String tokenA) { return java.util.Optional.empty(); }
        @Override public java.util.Optional<com.ocpi.cpo.entity.RegisteredEmsp> findByCountryCodeAndPartyId(String countryCode, String partyId) { return java.util.Optional.empty(); }
        @Override public boolean existsByTokenC(String tokenC) { return false; }
        @Override public boolean existsByTokenA(String tokenA) { return false; }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> S save(S entity) { return entity; }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> java.util.List<S> saveAll(Iterable<S> entities) { return java.util.List.of(); }
        @Override public java.util.Optional<com.ocpi.cpo.entity.RegisteredEmsp> findById(java.util.UUID id) { return java.util.Optional.empty(); }
        @Override public boolean existsById(java.util.UUID id) { return false; }
        @Override public java.util.List<com.ocpi.cpo.entity.RegisteredEmsp> findAll() { return java.util.List.of(); }
        @Override public java.util.List<com.ocpi.cpo.entity.RegisteredEmsp> findAllById(Iterable<java.util.UUID> ids) { return java.util.List.of(); }
        @Override public long count() { return 0; }
        @Override public void deleteById(java.util.UUID id) {}
        @Override public void delete(com.ocpi.cpo.entity.RegisteredEmsp entity) {}
        @Override public void deleteAllById(Iterable<? extends java.util.UUID> ids) {}
        @Override public void deleteAll(Iterable<? extends com.ocpi.cpo.entity.RegisteredEmsp> entities) {}
        @Override public void deleteAll() {}
        @Override public void flush() {}
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> S saveAndFlush(S entity) { return entity; }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> java.util.List<S> saveAllAndFlush(Iterable<S> entities) { return java.util.List.of(); }
        @Override public void deleteAllInBatch(Iterable<com.ocpi.cpo.entity.RegisteredEmsp> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<java.util.UUID> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public com.ocpi.cpo.entity.RegisteredEmsp getOne(java.util.UUID id) { return null; }
        @Override public com.ocpi.cpo.entity.RegisteredEmsp getById(java.util.UUID id) { return null; }
        @Override public com.ocpi.cpo.entity.RegisteredEmsp getReferenceById(java.util.UUID id) { return null; }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> java.util.Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return java.util.Optional.empty(); }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> java.util.List<S> findAll(org.springframework.data.domain.Example<S> example) { return java.util.List.of(); }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> java.util.List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return java.util.List.of(); }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return org.springframework.data.domain.Page.empty(); }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends com.ocpi.cpo.entity.RegisteredEmsp, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public java.util.List<com.ocpi.cpo.entity.RegisteredEmsp> findAll(org.springframework.data.domain.Sort sort) { return java.util.List.of(); }
        @Override public org.springframework.data.domain.Page<com.ocpi.cpo.entity.RegisteredEmsp> findAll(org.springframework.data.domain.Pageable pageable) { return org.springframework.data.domain.Page.empty(); }
    }
}
