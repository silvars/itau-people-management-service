create table employees (
    id            uuid                     primary key,
    name          varchar(120)             not null,
    email         varchar(254)             not null,
    department_id uuid                     not null,
    position_id   uuid                     not null,
    status        varchar(10)              not null,
    created_at    timestamp with time zone not null,
    version       bigint                   not null,
    constraint uk_employees_email unique (email),
    constraint fk_employees_department foreign key (department_id) references departments (id),
    constraint fk_employees_position foreign key (position_id) references positions (id)
);

create index idx_employees_department_status on employees (department_id, status);
