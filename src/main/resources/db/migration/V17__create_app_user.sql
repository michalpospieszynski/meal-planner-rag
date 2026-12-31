-- Konta osób, które zalogowały się przez dostawcę tożsamości. Haseł nie przechowujemy.
create table app_user (
    id             bigint      primary key generated always as identity,
    -- Dostawca i jego stały numer konta. Adres e-mail może się zmienić, więc nie rozpoznajemy po nim osoby.
    issuer         text        not null,
    subject        text        not null,
    -- Tylko po to, żeby administrator wiedział, kogo zatwierdza.
    email          text,
    email_verified boolean     not null,
    name           text,
    status         text        not null check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    created_at     timestamptz not null default now(),
    unique (issuer, subject)
);
