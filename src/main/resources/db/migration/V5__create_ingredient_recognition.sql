-- Wynik rozpoznania składnika. Dzięki niemu za każdą nazwę płacimy modelowi tylko raz.
create table ingredient_recognition (
    ingredient_id bigint primary key references ingredient (id) on delete cascade,
    verdict       text   not null check (verdict in ('SAME', 'NEW', 'UNCERTAIN')),
    -- Po połączeniu lub usunięciu wskazanego składnika wynik jest nieaktualny, więc znika.
    suggested_id  bigint references ingredient (id) on delete cascade,
    -- NULL oznacza decyzję człowieka.
    model         text,
    check (suggested_id <> ingredient_id),
    check (verdict <> 'SAME' or suggested_id is not null),
    check (verdict <> 'NEW' or suggested_id is null)
);

-- Model, który sam połączył odmianę ze składnikiem. NULL oznacza decyzję człowieka.
alter table ingredient_alias add column model text;
