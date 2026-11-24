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
    private long sequence = 1;

    @Override
    public Client save(Client client) {
        if (client == null) {
            throw new IllegalArgumentException("Client must not be null");
        }
        if (client.getId() == null) {
            setId(client, sequence++);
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

    private static void setId(Client client, long id) {
        try {
            java.lang.reflect.Field field = Client.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(client, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not assign client id", exception);
        }
    }
}
