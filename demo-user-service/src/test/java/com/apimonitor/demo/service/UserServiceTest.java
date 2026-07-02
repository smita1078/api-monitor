package com.apimonitor.demo.service;

import com.apimonitor.demo.model.CreateUserRequest;
import com.apimonitor.demo.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {

    @Test
    void constructor_seedsThreeInitialUsers() {
        UserService service = new UserService();
        assertEquals(3, service.getAllUsers().size());
    }

    @Test
    void createUser_assignsIncrementingIds() {
        UserService service = new UserService();
        int before = service.getAllUsers().size();

        User created = service.createUser(new CreateUserRequest("Test User", "test@example.com"));

        assertEquals(before + 1, service.getAllUsers().size());
        assertNotNull(created.getId());
        assertEquals("Test User", created.getName());
        assertEquals("test@example.com", created.getEmail());
    }

    @Test
    void createUser_idsAreUniqueAcrossMultipleCreations() {
        UserService service = new UserService();

        User first = service.createUser(new CreateUserRequest("A", "a@example.com"));
        User second = service.createUser(new CreateUserRequest("B", "b@example.com"));

        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void getAllUsers_returnsImmutableSnapshot() {
        UserService service = new UserService();
        var users = service.getAllUsers();

        assertThrows(UnsupportedOperationException.class, () -> users.add(new User(99L, "x", "x@example.com")));
    }
}
