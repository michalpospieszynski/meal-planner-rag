-- Alergeny, które zawierają tylko produkty niektórych producentów, np. mleko w chlebie żytnim.
-- NULL oznacza, że nikt tego nie sprawdził, a pusta lista, że takich alergenów nie ma.
alter table ingredient
    add column possible_allergens text[] check (
        possible_allergens <@ array [
            'GLUTEN', 'CRUSTACEANS', 'EGGS', 'FISH', 'PEANUTS', 'SOYBEANS', 'MILK',
            'NUTS', 'CELERY', 'MUSTARD', 'SESAME', 'SULPHITES', 'LUPIN', 'MOLLUSCS'
        ]
    );
