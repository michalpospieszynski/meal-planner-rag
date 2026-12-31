-- Właściciel przepisu. NULL oznacza przepis wspólny, widoczny dla wszystkich.
-- Przepisy własne znikają razem z kontem.
alter table recipe add column owner_id bigint references app_user (id) on delete cascade;

-- Import dotyczy tylko przepisów wspólnych, więc nie nadpisze czyjegoś.
alter table recipe add constraint recipe_import_is_shared check (owner_id is null or import_key is null);
