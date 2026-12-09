create table departments (
    id               uuid                     primary key,
    name             varchar(100)             not null,
    name_key         varchar(100)             not null,
    cost_center_code varchar(12)              not null,
    created_at       timestamp with time zone not null,
    constraint uk_departments_name_key unique (name_key),
    constraint uk_departments_cost_center_code unique (cost_center_code)
);
