package com.carservice.repository;

import com.carservice.domain.Client;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaClientRepository extends ClientRepository, JpaRepository<Client, Long> {
}
