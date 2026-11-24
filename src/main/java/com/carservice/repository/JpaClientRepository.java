package com.carservice.repository;

import com.carservice.domain.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JpaClientRepository extends ClientRepository, JpaRepository<Client, Long> {
    @Override
    @Query("select client from Client client where client.id = :id")
    Optional<Client> findById(@Param("id") Long id);

    @Override
    @Query("select client from Client client")
    List<Client> findAll();
}
