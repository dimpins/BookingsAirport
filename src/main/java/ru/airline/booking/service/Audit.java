package ru.airline.booking.service;

import org.springframework.stereotype.Component;
import ru.airline.booking.entity.AuditEntry;
import ru.airline.booking.repository.AuditEntryRepository;
import ru.airline.booking.security.Session;

@Component
class Audit {
    private final AuditEntryRepository entries;
    private final Session session;

    Audit(AuditEntryRepository entries, Session session) {
        this.entries = entries;
        this.session = session;
    }

    void log(String action, String type, int id) {
        entries.save(new AuditEntry(session.staffId(), action, type, id, Rules.now()));
    }
}
