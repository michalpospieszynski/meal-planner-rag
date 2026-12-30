-- Odmiany i synonimy nazw, np. "jajka" wskazuje na składnik "jajko".
-- Nazwa jest albo składnikiem, albo odmianą, nigdy jednym i drugim. Pilnuje tego IngredientService.
create table ingredient_alias (
    name          text   primary key check (name <> ''),
    ingredient_id bigint not null references ingredient (id) on delete cascade
);
