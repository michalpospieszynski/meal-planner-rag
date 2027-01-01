-- Wywołania modeli językowych: ile kosztowały, ile trwały i czy się udały. Bez użytkownika i bez treści.
create table model_call (
    id            bigint generated always as identity primary key,
    called_at     timestamptz   not null default now(),
    task          text          not null,
    model         text          not null,
    duration_ms   bigint        not null,
    -- Zera, gdy wywołanie się nie udało i dostawca nie podał liczb.
    input_tokens  int           not null,
    output_tokens int           not null,
    -- NULL: w konfiguracji nie ma ceny tego modelu.
    cost_usd      numeric(12, 8),
    -- NULL: udane.
    failure       text
);

create index model_call_called_at_idx on model_call (called_at);
