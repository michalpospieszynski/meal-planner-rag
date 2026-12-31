-- Tylko dla kopii bazy. Oddaje użytkownikowi z profilu local-login 15% wylosowanych przepisów, jakby sam je dodał.
-- Użytkownik musi już istnieć, czyli aplikacja działała choć raz z tym profilem.
-- Losowanie jest stałe dla podanego ziarna: psql -v seed=1 -f own.sql
update recipe set owner_id = (select id from app_user where subject = 'local-user'), import_key = null
where id in (select id from recipe order by md5(title || :'seed') limit (select round(count(*) * 0.15) from recipe));
