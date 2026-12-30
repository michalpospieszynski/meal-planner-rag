-- Flyway uruchamia ten plik przed migracjami, tylko w profilu evaluate.
-- Rozszerzenie musi trafić do public, bo inaczej nie zobaczyłaby go aplikacja bez tego profilu.
create extension if not exists vector schema public;
