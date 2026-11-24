package com.carservice.manager;

import com.carservice.domain.Client;
import com.carservice.repository.ClientRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ClientManager {
    private final ClientRepository repository;

    public ClientManager(ClientRepository repository) {
        this.repository = repository;
    }

    public Client save(Client client) {
        return repository.save(client);
    }

    public boolean existsById(Long id) {
        return repository.findById(id).isPresent();
    }

    public List<Client> findAll() {
        return repository.findAll();
    }
}
