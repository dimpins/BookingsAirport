-- Примеры загружаются однократно в пустую базу без входа от имени сотрудников.
do $$
declare
    tomorrow date := (current_timestamp at time zone 'Europe/Moscow')::date + 1;
    led integer;
    svo integer;
    aer integer;
    jet integer;
    airbus integer;
    admin_id integer;
    operator_id integer;
begin
    if '${demo}' <> 'true' or exists (select 1 from airports)
        or exists (select 1 from aircraft_types) or exists (select 1 from passengers)
        or exists (select 1 from audit_log) then
        return;
    end if;

    select id into admin_id from users where username = 'admin';
    select id into operator_id from users where username = 'operator';

    insert into airports (iata_code, name, city) values ('LED', 'Пулково', 'Санкт-Петербург') returning id into led;
    insert into airports (iata_code, name, city) values ('SVO', 'Шереметьево', 'Москва') returning id into svo;
    insert into airports (iata_code, name, city) values ('AER', 'Сочи', 'Сочи') returning id into aer;
    insert into aircraft_types (type_name, capacity) values ('Superjet 100', 98) returning id into jet;
    insert into aircraft_types (type_name, capacity) values ('Airbus A320', 180) returning id into airbus;

    insert into flights (flight_number, departure_airport_id, destination_airport_id,
                         departure_datetime, arrival_datetime, aircraft_type_id) values
        ('DM101', led, svo, tomorrow + time '09:00', tomorrow + time '10:30', jet),
        ('DM202', led, aer, tomorrow + time '21:15', tomorrow + 1 + time '01:25', airbus),
        ('DM102', svo, led, tomorrow + time '14:00', tomorrow + time '15:30', jet);

    insert into flight_seats (flight_id, seat_number, status)
    select f.id, n::text, 'free'
    from flights f join aircraft_types t on t.id = f.aircraft_type_id
    cross join lateral generate_series(1, t.capacity) n;

    insert into passengers (full_name, document_type, document_number) values
        ('Примерова Алиса Тестовна', 'Учебный', 'DEMO-001'),
        ('Макетнов Роман Тестович', 'Учебный', 'DEMO-002'),
        ('Учебная Мира Примеровна', 'Учебный', 'DEMO-003');

    insert into bookings (passenger_id, flight_seat_id, booking_code, booking_datetime)
    select p.id, s.id, upper(left(replace(gen_random_uuid()::text, '-', ''), 16)),
           current_timestamp at time zone 'Europe/Moscow'
    from (values ('DEMO-001', 'DM101', '1'), ('DEMO-002', 'DM101', '98'), ('DEMO-003', 'DM202', '5'))
        as sample(document, flight, seat)
    join passengers p on p.document_number = sample.document
    join flights f on f.flight_number = sample.flight
    join flight_seats s on s.flight_id = f.id and s.seat_number = sample.seat;

    update flight_seats set status = 'booked' where id in (select flight_seat_id from bookings);

    insert into audit_log (user_id, action, entity_type, entity_id, created_at)
    select actor, 'CREATE', kind, id, current_timestamp at time zone 'Europe/Moscow'
    from (
        select admin_id as actor, 'airport' as kind, id from airports
        union all select admin_id, 'aircraft_type', id from aircraft_types
        union all select admin_id, 'flight', id from flights
        union all select operator_id, 'passenger', id from passengers
        union all select operator_id, 'booking', id from bookings
    ) as records;
end $$;
