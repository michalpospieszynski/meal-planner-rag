create extension if not exists vector;

-- Embedding zapisujemy razem z nazwą modelu, bo wektorów z różnych modeli nie da się porównywać.
create table recipe_embedding (
    recipe_id bigint       primary key references recipe (id) on delete cascade,
    model     text         not null,
    embedding vector(1024) not null
);
