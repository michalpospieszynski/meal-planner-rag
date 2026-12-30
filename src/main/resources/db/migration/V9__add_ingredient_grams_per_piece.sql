-- Przeciętna waga jednej sztuki. Potrzebna, gdy przepis liczy sztuki, a sklep sprzedaje na gramy, lub odwrotnie.
-- NULL: nieznana albo niepotrzebna.
alter table ingredient add column grams_per_piece numeric(7, 2) check (grams_per_piece > 0);
