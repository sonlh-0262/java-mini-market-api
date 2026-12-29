package com.minimarket.aspect;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AuditLogTest {

    @Test
    void oldestEntryIsDroppedWhenFull() {
        AuditLog auditLog = new AuditLog();
        for (int qty = 0; qty <= AuditLog.MAX_ENTRIES; qty++) {
            auditLog.add(new AuditEntry(Instant.EPOCH, "EXPORT", "TP001", qty, 0, 0, "SUCCESS"));
        }

        assertThat(auditLog.findAll()).hasSize(AuditLog.MAX_ENTRIES);
        assertThat(auditLog.findAll().getFirst().qty()).isEqualTo(1);
        assertThat(auditLog.findAll().getLast().qty()).isEqualTo(AuditLog.MAX_ENTRIES);
    }
}
