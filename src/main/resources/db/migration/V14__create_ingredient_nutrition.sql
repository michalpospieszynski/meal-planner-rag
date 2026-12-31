-- Wartości odżywcze 100 g składnika. Jedynym źródłem jest plik, a import zastępuje całą zawartość tabeli.
create table ingredient_nutrition (
    ingredient_id        bigint        primary key references ingredient (id) on delete cascade,
    energy_kcal          numeric(5, 2) not null check (energy_kcal between 0 and 900),
    protein              numeric(5, 2) not null check (protein between 0 and 100),
    fat                  numeric(5, 2) not null check (fat between 0 and 100),
    -- Bez błonnika, tak jak na etykietach w UE.
    carbohydrates        numeric(5, 2) not null check (carbohydrates between 0 and 100),
    fibre                numeric(5, 2) not null check (fibre between 0 and 100),
    -- NULL: przepisy nie podają tego składnika w mililitrach.
    grams_per_millilitre numeric(5, 3) check (grams_per_millilitre > 0),
    source               text          not null check (source <> ''),
    source_id            text          not null check (source_id <> '')
);
