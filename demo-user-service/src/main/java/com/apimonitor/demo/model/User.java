package com.apimonitor.demo.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Deliberately a plain in-memory model, not a JPA entity -- this demo
 * service exists to generate realistic HTTP traffic for the monitoring
 * dashboard, not to demonstrate a second persistence layer. Keeping it
 * trivial keeps the focus on "look, the monitor instruments this with zero
 * code changes," not on the demo app's own internals.
 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class User {
    private Long id;
    private String name;
    private String email;
}
