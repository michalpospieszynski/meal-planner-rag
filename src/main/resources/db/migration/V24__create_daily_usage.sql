-- Ile razy użytkownik skorzystał dziś z tego, co kosztuje. Nowy dzień nadpisuje poprzedni, więc historii tu nie ma.
create table daily_usage (
    user_id bigint not null references app_user (id) on delete cascade,
    kind    text   not null check (kind in ('AI_REQUEST', 'SAVED_RECIPE')),
    day     date   not null,
    used    int    not null check (used > 0),
    primary key (user_id, kind)
);
