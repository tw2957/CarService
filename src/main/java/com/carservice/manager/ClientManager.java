package com.carservice.manager;

import com.carservice.domain.Client;
import com.carservice.repository.ClientRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class ClientManager {
    private final ClientRepository repository;

    public ClientManager(ClientRepository repository) {
        this.repository = repository;
    }

    public Client save(Client client) {
        return repository.save(client);
    }

    public Optional<Client> findById(Long id) {
        return repository.findById(id);
    }

    public boolean existsById(Long id) {
        return repository.existsById(id);
    }

    public List<Client> findAll() {
        return repository.findAll();
    }
}
