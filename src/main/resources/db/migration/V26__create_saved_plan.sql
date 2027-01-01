-- Ulubiony plan: pełna kopia z chwili zapisu, żeby zgadzał się z tym, co już kupiono (ADR 0013). Znika razem z kontem.
create table saved_plan (
    user_id  bigint      not null references app_user (id) on delete cascade,
    -- Nadaje je strona, więc ponowiony zapis nie tworzy drugiego planu. Jest niepowtarzalne tylko u jednej osoby.
    id       uuid        not null,
    plan     jsonb       not null,
    saved_at timestamptz not null default now(),
    primary key (user_id, id)
);
