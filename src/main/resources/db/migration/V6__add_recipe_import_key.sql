-- Stały klucz przepisu z pliku. Ponowny import aktualizuje przepis zamiast tworzyć duplikat.
-- NULL oznacza przepis dodany przez API. Takich może być wiele.
alter table recipe add column import_key text unique check (import_key <> '');
