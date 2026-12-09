create table positions (
    id          uuid                     primary key,
    title       varchar(100)             not null,
    title_key   varchar(100)             not null,
    level       varchar(10)              not null,
    created_at  timestamp with time zone not null,
    constraint uk_positions_title_key_level unique (title_key, level)
);
