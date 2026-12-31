-- Zapisane preferencje. Znikają razem z kontem.
create table user_preference (
    user_id             bigint primary key references app_user (id) on delete cascade,
    people              integer check (people between 1 and 20),
    diet                text check (diet in ('VEGETARIAN', 'VEGAN')),
    without_groups      text[]  not null,
    -- Nazwy, a nie id: po połączeniu składników stara nazwa zostaje odmianą i nadal działa.
    without_ingredients text[]  not null,
    without_allergens   text[]  not null,
    -- Kiedy użytkownik zgodził się na zapis alergenów, które mogą być danymi o zdrowiu. NULL: brak zgody.
    allergen_consent_at timestamptz,
    check (cardinality(without_allergens) = 0 or allergen_consent_at is not null)
);
