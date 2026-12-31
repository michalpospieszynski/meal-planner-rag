-- Witaminy i składniki mineralne w 100 g składnika. NULL: źródło nie podaje wartości.
alter table ingredient_nutrition
    add column calcium     numeric(6, 2) check (calcium >= 0),     -- mg
    add column iron        numeric(6, 2) check (iron >= 0),        -- mg
    add column magnesium   numeric(6, 2) check (magnesium >= 0),   -- mg
    add column potassium   numeric(6, 2) check (potassium >= 0),   -- mg
    add column vitamin_c   numeric(6, 2) check (vitamin_c >= 0),   -- mg
    add column folate      numeric(6, 2) check (folate >= 0),      -- µg
    add column vitamin_b12 numeric(6, 2) check (vitamin_b12 >= 0), -- µg
    add column vitamin_d   numeric(6, 2) check (vitamin_d >= 0);   -- µg
