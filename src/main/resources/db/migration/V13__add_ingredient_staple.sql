-- Składnik podstawowy, np. cebula, może powtarzać się w planie bez ograniczeń.
alter table ingredient add column staple boolean not null default false;
