package ru.airline.booking;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import ru.airline.booking.security.Session;
import ru.airline.booking.dto.Views.*;
import ru.airline.booking.service.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static ru.airline.booking.security.Session.Role.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"DEMO_ENABLED=false", "spring.datasource.hikari.maximum-pool-size=12"})
class BookingTest {
    @Autowired JdbcTemplate db;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        var postgres = new PostgreSQLContainer<>("postgres:17.9");
        postgres.start();
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired Session session;
    static final String password = UUID.randomUUID().toString();

    @BeforeEach
    void users() {
        session.logout();
        db.execute("truncate audit_log, booking_requests, bookings, passengers, flight_seats, flights, airports, aircraft_types");
        var encoder = new BCryptPasswordEncoder(4);
        for (String role : new String[]{"ADMIN", "OPERATOR"}) {
            db.update("insert into users(username, password_hash, role) values (?,?,?) on conflict do nothing",
                    role, encoder.encode(password), role);
        }
    }

    @Test
    void login() {
        assertThrows(IllegalArgumentException.class, () -> session.login("ADMIN", "wrong"));
        assertEquals(PUBLIC, session.role());
        session.login("ADMIN", password);
        assertEquals(ADMIN, session.role());
        assertThrows(IllegalArgumentException.class, () -> session.require(OPERATOR));
        session.logout();
        assertThrows(IllegalArgumentException.class, session::staffId);
    }

    @Autowired CatalogService catalog;

    @Test
    void directories() {
        var port = new Port(null, " led ", "Пулково", "Петербург");
        session.login("OPERATOR", password);
        assertThrows(IllegalArgumentException.class, () -> catalog.save(port));
        session.logout();
        session.login("ADMIN", password);
        var saved = catalog.save(port);
        assertEquals("LED", saved.code());
        assertThrows(IllegalArgumentException.class, () -> catalog.save(port));
        catalog.save(new Port(saved.id(), "abc", "Новый", "Город"));
        assertEquals("ABC", catalog.airports("город").getFirst().code());
        catalog.deleteAirport(saved.id());
        assertTrue(catalog.airports("").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> catalog.save(new Plane(null, "Тест", 0)));
        var plane = catalog.save(new Plane(null, "Тест", 2));
        catalog.deletePlane(plane.id());
        assertTrue(catalog.planes().isEmpty());
    }

    @Autowired FlightService flights;
    final LocalDate day = LocalDate.now().plusDays(1);

    Trip setupFlight() {
        session.login("ADMIN", password);
        var a = catalog.save(new Port(null, "AAA", "Первый", "Город"));
        var b = catalog.save(new Port(null, "BBB", "Второй", "Город"));
        var plane = catalog.save(new Plane(null, "Учебный", 3));
        return flights.save(new Trip(null, "AB1", a, b, day.atStartOfDay(), day.atTime(3, 0), plane));
    }

    @Test
    void schedule() {
        Trip f = setupFlight();
        assertEquals(3, flights.seats(f.id()).size());
        var filter = new FlightService.Filter(day, day, f.origin(), f.destination(), f.type(), "ab");
        assertEquals(List.of(f), flights.schedule(filter));
        assertTrue(flights.schedule(new FlightService.Filter(day.minusDays(1), day.minusDays(1),
                null, null, null, "")).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> flights.schedule(
                new FlightService.Filter(day, day.minusDays(1), null, null, null, "")));
        assertThrows(IllegalArgumentException.class, () -> flights.save(new Trip(null, "AB1", f.origin(),
                f.destination(), f.departure(), f.arrival(), f.type())));
        assertThrows(IllegalArgumentException.class, () -> flights.save(new Trip(null, "AB2", f.origin(),
                f.origin(), f.departure(), f.arrival(), f.type())));
        assertThrows(IllegalArgumentException.class, () -> flights.save(new Trip(null, "AB2", f.origin(),
                f.destination(), f.departure(), f.departure(), f.type())));
        assertThrows(IllegalArgumentException.class, () -> catalog.deleteAirport(f.destination().id()));
        assertThrows(IllegalArgumentException.class, () -> catalog.deletePlane(f.type().id()));
        catalog.save(new Plane(f.type().id(), "Большой", 12));
        assertEquals(12, flights.seats(f.id()).getLast().number());
        catalog.save(new Plane(f.type().id(), "Малый", 2));
        assertEquals(2, flights.seats(f.id()).size());
        flights.delete(f.id());
        assertTrue(flights.seats(f.id()).isEmpty());
    }

    @Autowired BookingService bookings;
    @Autowired PassengerService passengers;
    final Person person = new Person(null, "Тестов Тест", "Учебный", "DEMO-09876");

    void as(String role) {
        session.logout();
        session.login(role, password);
    }

    @Test
    void lifecycle() {
        var f = setupFlight();
        var rows = flights.seats(f.id());
        int first = rows.getFirst().id();
        int last = rows.getLast().id();
        assertThrows(IllegalArgumentException.class, () -> bookings.create(f.id(), first, person, true));
        as("OPERATOR");
        assertThrows(IllegalArgumentException.class, () -> flights.delete(f.id()));
        assertThrows(IllegalArgumentException.class, () -> bookings.create(f.id(), first, person, false));
        assertThrows(IllegalArgumentException.class, () -> bookings.create(f.id(), first,
                new Person(null, " ", "Тип", "1"), true));
        var b = bookings.create(f.id(), first, person, true);
        assertFalse(flights.seats(f.id()).getFirst().free());
        var other = bookings.create(f.id(), last, person, true);
        assertEquals(1, passengers.search("").size());
        assertThrows(IllegalArgumentException.class, () -> bookings.change(b, f.id(), last, null, false));
        assertEquals(b, bookings.search(day.minusDays(1), day, b.code()).getFirst());
        bookings.cancel(other);
        var moved = bookings.change(b, f.id(), last, null, false);
        assertEquals(b.code(), moved.code());
        assertEquals(b.created(), moved.created());
        assertTrue(flights.seats(f.id()).getFirst().free());
        assertThrows(IllegalArgumentException.class, () -> bookings.cancel(b));
        session.logout();
        assertThrows(IllegalArgumentException.class, () -> bookings.report(day, day));
        assertThrows(IllegalArgumentException.class, () -> bookings.own(b.code(), person.type(), "wrong"));
        assertEquals(moved, bookings.own(b.code(), person.type(), person.number()));
        as("ADMIN");
        assertThrows(IllegalArgumentException.class, () -> flights.delete(f.id()));
        assertThrows(IllegalArgumentException.class, () -> catalog.save(new Plane(f.type().id(), "Меньше", 1)));
        var small = catalog.save(new Plane(null, "Мини", 1));
        assertThrows(IllegalArgumentException.class, () -> flights.save(new Trip(f.id(), f.number(), f.origin(),
                f.destination(), f.departure(), f.arrival(), small)));
        assertEquals(3, flights.seats(f.id()).size());
        assertFalse(flights.seats(f.id()).getLast().free());
        assertThrows(IllegalArgumentException.class, () -> passengers.details(moved.passenger().id()));
        assertNotEquals(person.number(), passengers.search("").getFirst().number());
        as("OPERATOR");
        bookings.cancel(moved);
        assertTrue(flights.seats(f.id()).stream().allMatch(Seat::free));
        assertEquals(2, db.queryForObject("select count(*) from audit_log where action='CANCEL'", Integer.class));
    }

    @Test
    void reportsAndRollback() {
        var f = setupFlight();
        var filter = new FlightService.Filter(day, day, null, null, null, "");
        int seat = flights.seats(f.id()).getFirst().id();
        as("OPERATOR");
        db.execute("alter table audit_log add constraint simulate_failure check (entity_type <> 'booking')");
        try {
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                    () -> bookings.create(f.id(), seat, person, true));
        } finally {
            db.execute("alter table audit_log drop constraint simulate_failure");
        }
        assertTrue(passengers.search("").isEmpty());
        assertTrue(flights.seats(f.id()).getFirst().free());
        var b = bookings.create(f.id(), seat, person, true);
        var load = flights.occupancy(filter).getFirst();
        assertEquals(2, load.free());
        assertEquals(1, load.occupied());
        assertEquals(33.33, load.percent(), 0.01);
        assertEquals(List.of(b), bookings.report(day.minusDays(1), day.minusDays(1)));
        assertTrue(bookings.report(day, day).isEmpty());
        assertEquals(List.of(b), bookings.search(day.minusDays(1), day, "тестов"));
        assertEquals(List.of(b), bookings.search(day.minusDays(1), day, "ab1"));
        assertFalse(db.queryForObject("select exists(select 1 from audit_log a where cast(a as text) like ?)",
                Boolean.class, "%" + person.number() + "%"));
    }

    @Autowired com.zaxxer.hikari.HikariDataSource datasource;

    private org.springframework.context.ConfigurableApplicationContext client(String role) {
        var client = new org.springframework.boot.builder.SpringApplicationBuilder(BookingApplication.class)
                .initializers(ctx -> ctx.getEnvironment().getPropertySources().addFirst(
                        new org.springframework.core.env.MapPropertySource("testDatabase", Map.of(
                                "spring.datasource.url", datasource.getJdbcUrl(),
                                "spring.datasource.username", datasource.getUsername(),
                                "spring.datasource.password", datasource.getPassword(),
                                "spring.flyway.enabled", false, "DEMO_ENABLED", false))))
                .run("--spring.main.banner-mode=off", "--logging.level.root=WARN");
        client.getBean(Session.class).login(role, password);
        return client;
    }

    private List<Boolean> compete(List<Runnable> jobs) throws Exception {
        var start = new CyclicBarrier(jobs.size());
        try (var pool = Executors.newFixedThreadPool(jobs.size())) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (var job : jobs) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        job.run();
                        return true;
                    } catch (IllegalArgumentException conflict) {
                        return false;
                    }
                }));
            }
            List<Boolean> outcomes = new ArrayList<>();
            for (var task : results) outcomes.add(task.get(20, TimeUnit.SECONDS));
            return outcomes;
        }
    }

    @Test
    void sameSeatAndCapacityRace() throws Exception {
        var f = setupFlight();
        var rows = flights.seats(f.id());
        try (var operator = client("OPERATOR")) {
            var desk = operator.getBean(BookingService.class);
            Runnable attempt = () -> desk.create(f.id(), rows.getFirst().id(), person, true);
            assertEquals(1, Collections.frequency(compete(List.of(attempt, attempt)), true));
            var outcomes = compete(List.of(
                    () -> catalog.save(new Plane(f.type().id(), "Малый", 2)),
                    () -> desk.create(f.id(), rows.getLast().id(), person, true)));
            assertEquals(1, Collections.frequency(outcomes, true));
            assertEquals(outcomes.getFirst() ? 2 : 3, flights.seats(f.id()).size());
            assertEquals(outcomes.getFirst() ? 1 : 2, bookings.report(day.minusDays(1), day).size());
            consistent();
        }
    }

    private void consistent() {
        assertEquals(0, db.queryForObject("""
                select count(*) from flight_seats s left join bookings b on b.flight_seat_id=s.id
                where (s.status='free') <> (b.id is null)
                """, Integer.class));
    }

    @Test
    void tenOperators() throws Exception {
        var f = setupFlight();
        catalog.save(new Plane(f.type().id(), "Тест", 10));
        var clients = new ArrayList<org.springframework.context.ConfigurableApplicationContext>();
        try {
            List<Runnable> tasks = new ArrayList<>();
            as("OPERATOR");
            for (Seat seat : flights.seats(f.id())) {
                BookingService desk = bookings;
                if (Boolean.getBoolean("tenClients")) {
                    var context = client("OPERATOR");
                    clients.add(context);
                    desk = context.getBean(BookingService.class);
                }
                BookingService current = desk;
                tasks.add(() -> current.create(f.id(), seat.id(), person, true));
            }
            long start = System.nanoTime();
            assertEquals(10, Collections.frequency(compete(tasks), true));
            System.out.printf("10 operations, additional clients %d, %.1f ms%n",
                    clients.size(), (System.nanoTime() - start) / 1e6);
            assertEquals(10, bookings.report(day.minusDays(1), day).size());
            consistent();
        } finally {
            clients.forEach(org.springframework.context.ConfigurableApplicationContext::close);
        }
    }

    @Test
    void transfersAndCorrections() {
        var f = setupFlight();
        var other = flights.save(new Trip(null, "BB", f.destination(), f.origin(), f.departure(),
                f.arrival(), f.type()));
        int first = flights.seats(f.id()).getFirst().id();
        int last = flights.seats(other.id()).getLast().id();
        as("OPERATOR");
        assertThrows(IllegalArgumentException.class, () -> bookings.create(other.id(), first, person, true));
        var b = bookings.create(f.id(), first, person, true);
        var wrong = new Person(null, "Другое ФИО", person.type(), person.number());
        assertThrows(IllegalArgumentException.class, () -> bookings.create(other.id(), last, wrong, true));
        var replacement = new Person(null, "Новый Пассажир", "Тест", "ABC");
        assertThrows(IllegalArgumentException.class, () -> bookings.change(b, other.id(), last, replacement, false));
        var moved = bookings.change(b, other.id(), last, replacement, true);
        assertEquals(other, moved.trip());
        assertEquals(replacement.name(), moved.passenger().name());
        assertTrue(flights.seats(f.id()).getFirst().free());
        var id = moved.passenger().id();
        var change = new Person(id, "Исправлено", "Тип", "NEW");
        assertThrows(IllegalArgumentException.class, () -> passengers.correct(change, false));
        passengers.correct(change, true);
        assertEquals(change, passengers.details(id));
        consistent();
    }

    @Test
    void timings() {
        var f = setupFlight();
        catalog.save(new Plane(f.type().id(), "Стандарт", 100));
        for (int i = 1; i < 50; i++) {
            flights.save(new Trip(null, "FX" + i, f.origin(), f.destination(),
                    f.departure().plusHours(i), f.arrival().plusHours(i), f.type()));
        }
        as("OPERATOR");
        var filter = new FlightService.Filter(day, day.plusDays(29), f.origin(), null, null, "");
        for (Trip trip : flights.schedule(filter)) {
            bookings.create(trip.id(), flights.seats(trip.id()).getFirst().id(), person, true);
        }
        var seats = flights.seats(f.id());
        long[] max = new long[5];
        for (int i = 1; i <= 11; i++) {
            long[] times = new long[6];
            times[0] = System.nanoTime();
            assertEquals(50, flights.schedule(filter).size());
            times[1] = System.nanoTime();
            assertEquals(1, passengers.search("Тестов").size());
            times[2] = System.nanoTime();
            bookings.create(f.id(), seats.get(i).id(), person, true);
            times[3] = System.nanoTime();
            assertEquals(50, flights.occupancy(filter).size());
            times[4] = System.nanoTime();
            assertEquals(50 + i, bookings.report(day.minusDays(1), day.plusDays(28)).size());
            times[5] = System.nanoTime();
            if (i > 1) for (int j = 0; j < max.length; j++) {
                max[j] = Math.max(max[j], times[j + 1] - times[j]);
            }
        }
        System.out.println("Max ms schedule/search/create/load/report: " +
                Arrays.stream(max).mapToDouble(ns -> ns / 1e6).boxed().toList());
    }

    @Test
    void allFlightsOrNone() {
        var first = setupFlight();
        var last = flights.save(new Trip(null, "BB", first.destination(), first.origin(), day.atTime(23, 59),
                day.plusDays(1).atTime(2, 0), first.type()));
        var filter = new FlightService.Filter(day, day, null, null, null, "");
        assertEquals(2, flights.schedule(filter).size());
        catalog.save(new Plane(first.type().id(), "Увеличен", 5));
        assertEquals(5, flights.seats(first.id()).size());
        as("OPERATOR");
        var b = bookings.create(last.id(), flights.seats(last.id()).getLast().id(), person, true);
        as("ADMIN");
        assertThrows(IllegalArgumentException.class, () -> catalog.save(new Plane(first.type().id(), "Уменьшен", 2)));
        assertEquals(5, catalog.planes().getFirst().capacity());
        for (var trip : flights.schedule(filter)) assertEquals(5, flights.seats(trip.id()).size());
        assertEquals(b.code(), bookings.report(day.minusDays(1), day).getFirst().code());
        assertThrows(IllegalArgumentException.class, () -> bookings.search(day.minusDays(1), day, ""));
        var small = catalog.save(new Plane(null, "Мини", 2));
        flights.save(new Trip(first.id(), "NEW", first.origin(), first.destination(), first.departure(),
                first.arrival(), small));
        assertEquals(2, flights.seats(first.id()).size());
        consistent();
    }

    @Autowired RequestService requests;

    @Test
    void publicRequestAndApproval() {
        var trip = setupFlight();
        int seat = flights.seats(trip.id()).getFirst().id();
        session.logout();
        assertThrows(IllegalArgumentException.class, () -> requests.submit(trip, seat,
                new Person(null, "Пассажир", "Тест", " ")));
        String code = requests.submit(trip, seat, person);
        assertTrue(requests.own(code, person.type(), person.number()).pending());
        assertTrue(flights.seats(trip.id()).getFirst().free());
        assertEquals(0, db.queryForObject("select count(*) from passengers", Integer.class));
        assertEquals(0, db.queryForObject("select count(*) from bookings", Integer.class));
        assertThrows(IllegalArgumentException.class, requests::pending);
        assertThrows(IllegalArgumentException.class, () -> requests.own(code, person.type(), "wrong"));
        as("OPERATOR");
        var row = requests.pending().getFirst();
        assertNotEquals(person.number(), row.person().number());
        assertEquals(person, requests.details(row.id()));
        assertThrows(IllegalArgumentException.class, () -> requests.approve(row, false));
        as("ADMIN");
        assertThrows(IllegalArgumentException.class, requests::pending);
        assertThrows(IllegalArgumentException.class, () -> requests.details(row.id()));
        assertThrows(IllegalArgumentException.class, () -> requests.approve(row, true));
        assertThrows(IllegalArgumentException.class, () -> requests.reject(row.id()));
        as("OPERATOR");
        var ticket = requests.approve(row, true);
        assertTrue(requests.pending().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> requests.reject(row.id()));
        session.logout();
        assertEquals(ticket.code(), requests.own(code, person.type(), person.number()).bookingCode());
        assertEquals(ticket, bookings.own(ticket.code(), person.type(), person.number()));
        assertThrows(IllegalArgumentException.class, () -> requests.own(code, "Другой", person.number()));
        as("OPERATOR");
        var changed = bookings.change(ticket, trip.id(), seat, new Person(null, "Замена", "Тест", "TEST-02"), true);
        session.logout();
        assertNull(requests.own(code, person.type(), person.number()).bookingCode());
        as("OPERATOR");
        bookings.cancel(changed);
        session.logout();
        assertNull(requests.own(code, person.type(), person.number()).bookingCode());
        consistent();
    }

    @Test
    void rejectionAndRemovedSeat() {
        var trip = setupFlight();
        int seat = flights.seats(trip.id()).getLast().id();
        session.logout();
        String rejected = requests.submit(trip, seat, person);
        as("OPERATOR");
        var row = requests.pending().getFirst();
        requests.reject(row.id());
        assertThrows(IllegalArgumentException.class, () -> requests.approve(row, true));
        assertTrue(passengers.search("").isEmpty());
        assertTrue(flights.seats(trip.id()).getLast().free());
        session.logout();
        assertFalse(requests.own(rejected, person.type(), person.number()).pending());
        String removed = requests.submit(trip, seat, person);
        as("ADMIN");
        catalog.save(new Plane(trip.type().id(), "Мини", 1));
        as("OPERATOR");
        assertTrue(requests.pending().isEmpty());
        session.logout();
        assertFalse(requests.own(removed, person.type(), person.number()).pending());
        assertEquals(1, db.queryForObject("select count(*) from audit_log where action='REJECT'", Integer.class));
    }

    @Test
    void twoOperatorsOneRequest() throws Exception {
        var trip = setupFlight();
        int seat = flights.seats(trip.id()).getFirst().id();
        session.logout();
        String code = requests.submit(trip, seat, person);
        var other = new Person(null, "Второй", "Тип", "DEMO-B");
        String competing = requests.submit(trip, seat, other);
        as("OPERATOR");
        var row = requests.pending().stream().filter(r -> code.equals(r.code())).findFirst().orElseThrow();
        try (var second = client("OPERATOR")) {
            var desk = second.getBean(RequestService.class);
            var results = compete(List.of(() -> requests.approve(row, true), () -> desk.approve(row, true)));
            assertEquals(1, Collections.frequency(results, true));
        }
        assertTrue(requests.pending().isEmpty());
        session.logout();
        assertNotNull(requests.own(code, person.type(), person.number()).bookingCode());
        var lost = requests.own(competing, other.type(), other.number());
        assertFalse(lost.pending());
        assertNull(lost.bookingCode());
        assertEquals(1, db.queryForObject("select count(*) from bookings", Integer.class));
        assertEquals(1, db.queryForObject("select count(*) from audit_log where action='APPROVE'", Integer.class));
        consistent();
    }

    @Test
    void requestRollback() {
        var trip = setupFlight();
        int seat = flights.seats(trip.id()).getFirst().id();
        session.logout();
        requests.submit(trip, seat, person);
        as("OPERATOR");
        var row = requests.pending().getFirst();
        db.execute("alter table audit_log add constraint simulate_failure check (action <> 'APPROVE')");
        try {
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> requests.approve(row, true));
        } finally {
            db.execute("alter table audit_log drop constraint simulate_failure");
        }
        assertEquals(List.of(row), requests.pending());
        assertTrue(passengers.search("").isEmpty());
        assertTrue(flights.seats(trip.id()).getFirst().free());
        bookings.create(trip.id(), seat, person, true);
        assertTrue(requests.pending().isEmpty());
        consistent();
    }

    @Test
    void demoMigration() {
        var off = Flyway.configure().dataSource(datasource).schemas("demo_check")
                .placeholders(Map.of("demo", "false")).load();
        off.migrate();
        assertEquals(0, db.queryForObject("select count(*) from demo_check.users", Integer.class));

        var on = Flyway.configure().dataSource(datasource).schemas("demo_check")
                .placeholders(Map.of("demo", "true")).load();
        on.migrate();
        assertEquals(List.of("admin/ADMIN", "operator/OPERATOR"), db.queryForList(
                "select username || '/' || role from demo_check.users order by username", String.class));
        assertEquals(2, db.queryForObject("""
                select count(distinct password_hash) from demo_check.users
                where length(password_hash) = 60 and password_hash like '$2%'
                """, Integer.class));
        assertEquals(376, db.queryForObject("select count(*) from demo_check.flight_seats", Integer.class));
        assertEquals(3, db.queryForObject("select count(*) from demo_check.bookings", Integer.class));
        assertEquals(0, on.migrate().migrationsExecuted);
    }

    @Test
    void migrateExistingStaffWithoutBreakingAudit() {
        // Воспроизводим старую базу только с V1 и V2, до появления повторяемых миграций.
        Flyway.configure().dataSource(datasource).schemas("upgrade_check").target("2")
                .repeatableSqlMigrationPrefix("SKIP").load().migrate();
        db.update("""
                insert into upgrade_check.users (id, username, password_hash, role)
                values (17, 'admin', 'old', 'ADMIN'), (32, 'operator', 'old', 'OPERATOR')
                """);
        db.update("""
                insert into upgrade_check.audit_log (user_id, action, entity_type)
                values (17, 'UPDATE', 'flight'), (32, 'CREATE', 'booking')
                """);
        Flyway.configure().dataSource(datasource).schemas("upgrade_check")
                .placeholders(Map.of("demo", "true")).load().migrate();
        assertEquals(List.of(17, 32), db.queryForList("""
                select u.id from upgrade_check.users u join upgrade_check.audit_log a on a.user_id = u.id
                where u.password_hash <> 'old' order by u.id
                """, Integer.class));
        assertEquals(2, db.queryForObject("select count(*) from upgrade_check.users", Integer.class));
        assertEquals(0, db.queryForObject("select count(*) from upgrade_check.flights", Integer.class));
    }

    @Test
    void schema() {
        assertEquals(0, db.queryForObject("select count(*) from bookings", Integer.class));
    }
}
