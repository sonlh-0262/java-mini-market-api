package com.minimarket.aspect;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;

@Component
public class AuditLog {

    private final List<AuditEntry> entries = new CopyOnWriteArrayList<>();

    public void add(AuditEntry entry) {
        entries.add(entry);
    }

    public List<AuditEntry> findAll() {
        return List.copyOf(entries);
    }
}
