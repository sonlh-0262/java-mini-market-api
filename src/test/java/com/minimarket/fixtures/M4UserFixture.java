package com.minimarket.fixtures;

import com.minimarket.entity.AppUser;
import com.minimarket.entity.Role;
import com.minimarket.repository.AppUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class M4UserFixture {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public M4UserFixture(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    public void load() {
        users.save(new AppUser("admin", encoder.encode("Admin@123"), Role.ADMIN));
        users.save(new AppUser("staff", encoder.encode("Staff@123"), Role.STAFF));
    }

    public void clear() {
        users.deleteAllInBatch();
    }
}
