-- Grupy, które ludzie wykluczają z diety, np. feta to nabiał i ser. Osobno od alergenów, bo mięso ani miód nimi nie są.
-- NULL oznacza grupy nieznane, a pusta lista składnik spoza wszystkich grup.
alter table ingredient
    add column food_groups text[] check (
        food_groups <@ array ['MEAT', 'FISH', 'SEAFOOD', 'DAIRY', 'CHEESE', 'EGGS', 'HONEY']
    );
