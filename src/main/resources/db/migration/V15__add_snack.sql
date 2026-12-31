-- Przekąska jest czwartym posiłkiem, planowanym tylko na życzenie.
alter table recipe
    drop constraint recipe_meal_types_check,
    add constraint recipe_meal_types_check check (
        cardinality(meal_types) > 0
        and meal_types <@ array ['BREAKFAST', 'LUNCH', 'SNACK', 'DINNER']
    );
