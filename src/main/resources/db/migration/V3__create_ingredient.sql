create table ingredient (
    id        bigint generated always as identity primary key,
    name      text   not null unique check (name <> ''),
    -- 14 grup alergenów z rozporządzenia UE 1169/2011.
    -- NULL oznacza alergeny nieznane, pusta lista oznacza sprawdzony składnik bez alergenów.
    allergens text[] check (
        allergens <@ array [
            'GLUTEN', 'CRUSTACEANS', 'EGGS', 'FISH', 'PEANUTS', 'SOYBEANS', 'MILK',
            'NUTS', 'CELERY', 'MUSTARD', 'SESAME', 'SULPHITES', 'LUPIN', 'MOLLUSCS'
        ]
    )
);

create table recipe_ingredient (
    recipe_id     bigint        not null references recipe (id) on delete cascade,
    -- Kolejność w przepisie. Ten sam składnik może wystąpić więcej niż raz.
    position      integer       not null,
    ingredient_id bigint        not null references ingredient (id),
    amount        numeric(9, 3) not null check (amount > 0),
    unit          text          not null check (unit in ('GRAM', 'MILLILITRE', 'PIECE')),
    primary key (recipe_id, position)
);
