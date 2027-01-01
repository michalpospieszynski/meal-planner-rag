-- Typowe opakowanie składnika, którego nie ma w katalogu produktów. Podaje je model językowy.
-- Osobna tabela, bo import zastępuje całą tabelę product.
create table package_estimate (
    ingredient_id  bigint  primary key references ingredient (id) on delete cascade,
    model          text    not null check (model <> ''),
    -- Trzy razy NULL: zwykły supermarket tego nie sprzedaje, więc nie pytamy ponownie.
    package_amount numeric(9, 3) check (package_amount > 0),
    package_unit   text    check (package_unit in ('GRAM', 'MILLILITRE', 'PIECE')),
    durable        boolean,
    check ((package_amount is null) = (package_unit is null) and (package_amount is null) = (durable is null))
);

-- Produkty z pliku oraz szacunki modelu. Szacunek nie mówi, w którym sklepie jest produkt, więc obowiązuje w obu,
-- i znika, gdy składnik ma w pliku choć jeden produkt.
create view available_product as
select id, ingredient_id, store, name, package_amount, package_unit, durable, estimated
from product
union all
select null, e.ingredient_id, s.store, i.name, e.package_amount, e.package_unit, e.durable, true
from package_estimate e
join ingredient i on i.id = e.ingredient_id
cross join (values ('BIEDRONKA'), ('LIDL')) s (store)
where e.package_amount is not null
  and not exists (select from product p where p.ingredient_id = e.ingredient_id);
