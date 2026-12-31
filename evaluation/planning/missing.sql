-- Tylko dla kopii bazy. Zamienia 8 losowych składników w takie, jakie powstają z przepisu użytkownika: bez produktu,
-- wartości odżywczych, alergenów i grup. Losowanie jest stałe, więc pomiar można powtórzyć.
create temporary table unknown as
select id from ingredient where not staple and name <> 'woda' order by md5(name) limit 8;

delete from product where ingredient_id in (select id from unknown);
delete from ingredient_nutrition where ingredient_id in (select id from unknown);
update ingredient set allergens = null, possible_allergens = null, food_groups = null where id in (select id from unknown);

select i.name, count(ri.recipe_id) as recipes
from unknown join ingredient i using (id) left join recipe_ingredient ri on ri.ingredient_id = i.id group by i.name;
select count(distinct recipe_id) as recipes from recipe_ingredient where ingredient_id in (select id from unknown);
