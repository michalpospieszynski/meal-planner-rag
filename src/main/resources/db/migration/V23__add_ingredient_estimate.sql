-- Składnik dodany z przepisem uzupełnia w tle model językowy.
alter table ingredient
    -- Model, który oszacował alergeny, grupy i wagę sztuki. NULL: podał je człowiek albo jeszcze nikt.
    add column estimated_by      text check (estimated_by <> ''),
    add column estimate_attempts int  not null default 0,
    -- Po nieudanej próbie następna jest dopiero po tym czasie. NULL: od razu.
    add column estimate_after    timestamptz;
