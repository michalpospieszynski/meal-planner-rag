create table recipe (
    id                 bigint generated always as identity primary key,
    title              text    not null,
    instructions       text    not null,
    total_time_minutes integer not null check (total_time_minutes > 0),
    servings           integer not null check (servings > 0),
    -- Posiłki, do których przepis pasuje: śniadanie, obiad, kolacja. Co najmniej jeden.
    meal_types         text[]  not null check (
        cardinality(meal_types) > 0
        and meal_types <@ array ['BREAKFAST', 'LUNCH', 'DINNER']
    )
);
