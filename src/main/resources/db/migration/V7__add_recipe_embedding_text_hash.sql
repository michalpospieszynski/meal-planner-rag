-- Skrót tekstu, z którego powstał embedding. Ponowne indeksowanie pomija przepisy, w których tekst się nie zmienił.
-- NULL: embedding sprzed tej migracji, do przeliczenia.
alter table recipe_embedding add column text_hash text;
