-- Cele w kcal na dzień kolejnych osób. NULL w tablicy to osoba bez celu, a pusta tablica: nikt go nie ma.
alter table user_preference
    add column energy_kcal integer[] not null default '{}',
    add check (cardinality(energy_kcal) = 0 or people is not null and cardinality(energy_kcal) = people),
    add check (1000 <= all (energy_kcal) and 5000 >= all (energy_kcal));
