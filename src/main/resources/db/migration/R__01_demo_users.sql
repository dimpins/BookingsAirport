-- Учётные записи только для учебного режима. При переходе с Java-инициализации
-- сохраняем первичные ключи, на которые ссылается журнал действий.
insert into users (username, password_hash, role)
select username, password_hash, role
from (values
    ('admin', '$2a$10$ASiPiIj.kK7YitJzaykiB.zj8qXTjq1VNi0r9rX3MDN5UBURbJQ0m', 'ADMIN'),
    ('operator', '$2a$10$6o27A4NcjypjRsBLqHK1PeJnXtIAf1Y7Y6GzCe/8qVs3qo2da0dGy', 'OPERATOR')
) as demo_users(username, password_hash, role)
where '${demo}' = 'true'
on conflict (username) do update
set password_hash = excluded.password_hash, role = excluded.role;
