package com.minimarket.aspect;

import java.util.List;
import java.util.concurrent.BlockingDeque;
import java.util.concurrent.LinkedBlockingDeque;
import org.springframework.stereotype.Component;

@Component
public class AuditLog {

    static final int MAX_ENTRIES = 1000;

    private final BlockingDeque<AuditEntry> entries = new LinkedBlockingDeque<>(MAX_ENTRIES);

    public void add(AuditEntry entry) {
        while (!entries.offerLast(entry)) {
            entries.pollFirst();
        }
    }

    public List<AuditEntry> findAll() {
        return List.copyOf(entries);
    }
}
