create table categories (
    id bigint not null auto_increment primary key,
    name varchar(100) not null unique,
    description varchar(255)
);

create table suppliers (
    id bigint not null auto_increment primary key,
    name varchar(100) not null,
    phone varchar(20),
    email varchar(100)
);

create table supplier_phones (
    supplier_id bigint not null,
    phone varchar(20),
    unique (supplier_id, phone),
    foreign key (supplier_id) references suppliers (id)
);

create table supplier_categories (
    supplier_id bigint not null,
    category_id bigint not null,
    primary key (supplier_id, category_id),
    foreign key (supplier_id) references suppliers (id),
    foreign key (category_id) references categories (id)
);

create table products (
    id bigint not null auto_increment primary key,
    type varchar(31) not null check (type in ('FOOD', 'CROCKERY', 'ELECTRONICS')),
    code varchar(20) not null unique,
    name varchar(100) not null,
    quantity int not null,
    price decimal(12, 2) not null,
    category_id bigint not null,
    version bigint not null,
    mfg_date date,
    exp_date date,
    supplier_id bigint,
    producer varchar(100),
    import_date date,
    warranty_months int,
    power_kw double,
    foreign key (category_id) references categories (id),
    foreign key (supplier_id) references suppliers (id)
);

create table app_user (
    id bigint not null auto_increment primary key,
    username varchar(50) not null unique,
    password varchar(100) not null,
    role enum('ADMIN', 'STAFF') not null,
    enabled bit not null
);

create table orders (
    id bigint not null auto_increment primary key,
    created_by varchar(50) not null,
    created_at datetime(6) not null
);

create table order_items (
    id bigint not null auto_increment primary key,
    order_id bigint not null,
    product_id bigint not null,
    quantity int not null,
    price decimal(12, 2) not null,
    vat decimal(20, 0) not null,
    foreign key (order_id) references orders (id),
    foreign key (product_id) references products (id)
);

create table stock_movements (
    id bigint not null auto_increment primary key,
    type enum('IN', 'OUT') not null,
    product_id bigint not null,
    quantity int not null,
    created_by varchar(50) not null,
    created_at datetime(6) not null,
    supplier_invoice_no varchar(50),
    foreign key (product_id) references products (id)
);

create table audit_logs (
    id bigint not null auto_increment primary key,
    action varchar(50) not null,
    detail varchar(255) not null,
    created_at datetime(6) not null
);

create table shedlock (
    name varchar(64) not null primary key,
    lock_until timestamp(3) not null,
    locked_at timestamp(3) not null default current_timestamp(3),
    locked_by varchar(255) not null
);
