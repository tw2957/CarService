package com.carservice.repository.memory;

import com.carservice.domain.Client;
import com.carservice.repository.ClientRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryClientRepository implements ClientRepository {
    private final Map<Long, Client> clients = new HashMap<>();

    @Override
    public Client save(Client client) {
        if (client == null) {
            throw new IllegalArgumentException("Client must not be null");
        }
        clients.put(client.getId(), client);
        return client;
    }

    @Override
    public Optional<Client> findById(Long id) {
        return Optional.ofNullable(clients.get(id));
    }

    @Override
    public List<Client> findAll() {
        return new ArrayList<>(clients.values());
    }
}
