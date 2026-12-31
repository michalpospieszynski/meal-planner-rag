-- Rdzenie słów przepisu do wyszukiwania pełnotekstowego. Wagi: tytuł A, składniki B, opis D.
-- Konfiguracja 'polish' istnieje od PostgreSQL 19.
-- Funkcja, a nie kolumna wyliczana, bo nazwy składników są w innej tabeli.
create function recipe_search_vector(searched_recipe_id bigint) returns tsvector
    language sql stable
begin atomic
    select setweight(to_tsvector('polish', r.title), 'A')
               || setweight(to_tsvector('polish', coalesce(
                      (select string_agg(i.name, ' ' order by ri.position)
                       from recipe_ingredient ri
                       join ingredient i on i.id = ri.ingredient_id
                       where ri.recipe_id = r.id), '')), 'B')
               || setweight(to_tsvector('polish', r.instructions), 'D')
    from recipe r
    where r.id = searched_recipe_id;
end;

alter table recipe add column search_vector tsvector not null default '';

update recipe set search_vector = recipe_search_vector(id);

create index recipe_search_vector_idx on recipe using gin (search_vector);
