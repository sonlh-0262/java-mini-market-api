select version() as mysql_version, database() as db;

show tables;

select table_name, column_name, column_type, is_nullable, column_key
from information_schema.columns
where table_schema = database() and table_name = 'products'
order by ordinal_position;

select table_name, column_name, referenced_table_name, referenced_column_name, constraint_name
from information_schema.key_column_usage
where table_schema = database() and referenced_table_name is not null
order by table_name, column_name;

select index_name, column_name, non_unique
from information_schema.statistics
where table_schema = database() and table_name = 'products'
order by index_name;

select p.id, p.type, p.code, p.name, p.quantity, p.price, c.name as category, s.name as supplier
from products p
join categories c on c.id = p.category_id
left join suppliers s on s.id = p.supplier_id
order by p.id;

select type, count(*) as products from products group by type order by type;

select c.name as category, count(p.id) as product_count, sum(p.quantity) as total_quantity,
       sum(p.price * p.quantity) as stock_value
from products p join categories c on c.id = p.category_id
group by c.name
order by c.name;

select s.name as supplier, count(p.id) as foods
from suppliers s left join products p on p.supplier_id = s.id
group by s.name
order by s.name;

select code, name, price from products where type = 'FOOD' order by price desc, id limit 2 offset 0;

select code, name, price from products where type = 'FOOD' order by price desc, id limit 2 offset 2;

select code, name, price from products where type = 'FOOD' order by price desc, id limit 2 offset 4;

select count(*) as total_food from products where type = 'FOOD';

select code, name, quantity from products where quantity < 10 order by quantity limit 3 offset 0;

select code, name, quantity from products where quantity < 10 order by quantity limit 3 offset 3;
