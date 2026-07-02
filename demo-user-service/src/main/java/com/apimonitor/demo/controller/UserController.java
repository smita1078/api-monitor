package com.apimonitor.demo.controller;

import com.apimonitor.demo.model.CreateUserRequest;
import com.apimonitor.demo.model.User;
import com.apimonitor.demo.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Demo endpoints existing purely to generate traffic for the monitoring
 * dashboard. Notice there is nothing here that imports anything from
 * {@code com.apimonitor.*} -- this controller has no idea it's being
 * monitored. The interceptor that's timing every one of these requests
 * is registered entirely by {@code api-monitor-starter}'s auto-configuration,
 * activated by one property in this module's application.properties. That
 * is the "zero code changes" requirement, demonstrated rather than just
 * claimed.
 */
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public List<User> getUsers() {
        return userService.getAllUsers();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public User createUser(@Valid @RequestBody CreateUserRequest request) {
        return userService.createUser(request);
    }

    /**
     * Deliberately slow: sleeps a random duration so the dashboard's
     * "Top 10 Slowest Endpoints" table and P95/P99 latency charts have
     * something interesting to show rather than a flat line of fast,
     * uniform requests.
     */
    @GetMapping("/slow-users")
    public List<User> getSlowUsers() throws InterruptedException {
        long delayMillis = ThreadLocalRandom.current().nextLong(800, 3000);
        Thread.sleep(delayMillis);
        return userService.getAllUsers();
    }

    /**
     * Deliberately erroring: fails roughly 50% of the time so the
     * dashboard's error-rate chart and alert engine have a realistic
     * breach to detect and surface, rather than a permanently healthy
     * demo that never shows what an alert looks like.
     */
    @GetMapping("/error")
    public List<User> getWithError() {
        if (ThreadLocalRandom.current().nextBoolean()) {
            throw new RuntimeException("Simulated failure for monitoring demo purposes");
        }
        return userService.getAllUsers();
    }
}
