-- Ocena dania na plus albo minus. Brak wiersza oznacza brak oceny. Znika razem z kontem albo przepisem.
create table recipe_rating (
    user_id   bigint  not null references app_user (id) on delete cascade,
    recipe_id bigint  not null references recipe (id) on delete cascade,
    liked     boolean not null,
    primary key (user_id, recipe_id)
);

-- Bez tego usunięcie przepisu przeglądałoby wszystkie oceny.
create index recipe_rating_recipe_id_idx on recipe_rating (recipe_id);
