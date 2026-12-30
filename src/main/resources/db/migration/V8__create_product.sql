-- Produkty ze sklepów. Jedynym źródłem jest plik, a import zastępuje całą zawartość tabeli.
create table product (
    id             bigint        generated always as identity primary key,
    ingredient_id  bigint        not null references ingredient (id),
    store          text          not null check (store in ('BIEDRONKA', 'LIDL')),
    name           text          not null check (name <> ''),
    package_amount numeric(9, 3) not null check (package_amount > 0),
    package_unit   text          not null check (package_unit in ('GRAM', 'MILLILITRE', 'PIECE')),
    -- Trwały produkt po otwarciu trafia do spiżarni, a nie do resztek.
    durable        boolean       not null,
    -- true: typowa wielkość opakowania, a nie konkretny produkt znaleziony w danych.
    estimated      boolean       not null,
    -- NULL oznacza cenę nieznaną. Cena bez daty byłaby bezużyteczna, bo ceny się zmieniają.
    price          numeric(8, 2) check (price > 0),
    price_date     date,
    check ((price is null) = (price_date is null)),
    unique (store, name, package_amount, package_unit)
);
