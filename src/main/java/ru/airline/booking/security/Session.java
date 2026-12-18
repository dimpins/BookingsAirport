package ru.airline.booking.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import ru.airline.booking.entity.Staff;
import ru.airline.booking.repository.StaffRepository;
import static ru.airline.booking.service.Rules.check;

@Service
public class Session {
    public enum Role { PUBLIC, ADMIN, OPERATOR }

    private final StaffRepository staff;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private volatile Staff current;

    public Session(StaffRepository staff) {
        this.staff = staff;
    }

    public void login(String username, String password) {
        require(Role.PUBLIC);
        var user = staff.findByUsername(username.strip()).orElse(null);
        check(user != null && encoder.matches(password, user.getPasswordHash()), "Неверный логин или пароль.");
        current = user;
    }

    public void logout() {
        current = null;
    }

    public Role role() {
        Staff user = current;
        return user == null ? Role.PUBLIC : Role.valueOf(user.getRole());
    }

    public void require(Role expected) {
        check(role() == expected, "Недостаточно прав для этой операции.");
    }

    public int staffId() {
        Staff user = current;
        check(user != null, "Требуется вход сотрудника.");
        return user.getId();
    }
}
