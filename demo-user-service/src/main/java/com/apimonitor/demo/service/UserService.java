package com.apimonitor.demo.service;

import com.apimonitor.demo.model.CreateUserRequest;
import com.apimonitor.demo.model.User;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * An intentionally trivial in-memory store. This demo's entire purpose is
 * to produce realistic GET/POST/slow/error traffic for the monitoring
 * dashboard -- the business logic here is a non-goal, so it's kept as
 * simple as it can be while still being a believable little service.
 */
@Service
public class UserService {

    private final Map<Long, User> users = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public UserService() {
        // seed a few users so GET /users returns something on first call
        createUser(new CreateUserRequest("Ada Lovelace", "ada@example.com"));
        createUser(new CreateUserRequest("Grace Hopper", "grace@example.com"));
        createUser(new CreateUserRequest("Margaret Hamilton", "margaret@example.com"));
    }

    public List<User> getAllUsers() {
        return List.copyOf(users.values());
    }

    public User createUser(CreateUserRequest request) {
        long id = idGenerator.getAndIncrement();
        User user = new User(id, request.name(), request.email());
        users.put(id, user);
        return user;
    }
}
