create table employee_events (
    id             uuid                     primary key,
    event_id       uuid                     not null,
    employee_id    uuid                     not null,
    event_type     varchar(100)             not null,
    schema_version int                      not null,
    payload        text                     not null,
    occurred_at    timestamp with time zone not null,
    recorded_at    timestamp with time zone not null,
    constraint uk_employee_events_event_id unique (event_id)
);

create index idx_employee_events_employee_occurred on employee_events (employee_id, occurred_at);
