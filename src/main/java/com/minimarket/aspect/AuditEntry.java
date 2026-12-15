package com.minimarket.aspect;

import java.time.Instant;

public record AuditEntry(Instant at, String action, String code, int qty,
                         int before, int after, String outcome) {
}
