# Complete Supabase Setup & SQL Guide for KaChing

Follow these step-by-step instructions to create your Supabase project, set up your database, and connect it to your Android app.

---

## Step 1: Create a New Supabase Project

1. Go to [supabase.com](https://supabase.com/) and log in or sign up.
2. Click **New Project**.
3. Fill in your project details:
   - **Name**: `kaching-pos` (or any name you prefer)
   - **Database Password**: Choose a secure password and save it.
   - **Region**: Choose the region closest to you.
4. Click **Create New Project** and wait a minute for Supabase to provision your database.

---

## Step 2: Get Your API Credentials

1. Once your project is ready, go to **Project Settings** (the gear icon at the bottom left).
2. Click on **API** under Project Settings.
3. Copy the following two values:
   - **Project URL** (e.g., `https://abcdefghijk.supabase.co`)
   - **anon / public Key** (e.g., `eyJhbGciOiJIUzI1...`)
4. You will paste these into your Android project shortly.

---

## Step 3: Run the Database SQL Script

1. In your Supabase dashboard, click on **SQL Editor** in the left sidebar.
2. Click **New Query**.
3. **Copy and paste** the entire SQL script below into the editor, then click **Run**:

```sql
-- 1. Profiles table (stores user roles and names linked to Auth)
create table public.profiles (
    id uuid references auth.users on delete cascade primary key,
    full_name text not null,
    email text not null,
    is_admin boolean default false,
    is_active boolean default true,
    created_at timestamp with time zone default timezone('utc'::text, now()) not null
);

-- 2. Products table
create table public.products (
    id serial primary key,
    name text not null,
    barcode text unique not null,
    category text not null,
    selling_price numeric(10,2) not null,
    cost_price numeric(10,2) not null,
    stock_qty integer not null default 0,
    reorder_level integer not null default 10,
    created_at timestamp with time zone default timezone('utc'::text, now()) not null
);

-- 3. Transactions table
create table public.transactions (
    id serial primary key,
    txn_no text unique not null,
    cashier_name text not null,
    payment_method text not null,
    status text not null default 'Completed',
    vatable numeric(10,2) not null,
    vat numeric(10,2) not null,
    discount numeric(10,2) not null default 0.00,
    total numeric(10,2) not null,
    amount_paid numeric(10,2) not null,
    change numeric(10,2) not null,
    created_at timestamp with time zone default timezone('utc'::text, now()) not null
);

-- 4. Transaction Items table
create table public.transaction_items (
    id serial primary key,
    txn_no text references public.transactions(txn_no) on delete cascade,
    product_name text not null,
    quantity integer not null,
    unit_price numeric(10,2) not null,
    line_total numeric(10,2) not null
);

-- 5. Inventory Logs table
create table public.inventory_logs (
    id serial primary key,
    product_name text not null,
    qty_change integer not null,
    movement_type text not null,
    staff_name text not null,
    reference_note text,
    created_at timestamp with time zone default timezone('utc'::text, now()) not null
);

-- 6. Insert sample store products so your POS starts with inventory
insert into public.products (name, barcode, category, selling_price, cost_price, stock_qty, reorder_level) values
('Iced Coffee 350ml', '4801234500456', 'Drinks', 65.00, 48.50, 42, 12),
('Bottled Water 500ml', '4801234500789', 'Drinks', 25.00, 18.00, 8, 24),
('Siopao Asado', '4801234500123', 'Hot Foods', 45.00, 32.00, 4, 10),
('Hotdog Sandwich', '4801234501014', 'Hot Foods', 59.00, 42.00, 18, 10),
('Potato Chips 60g', '4801234502011', 'Snacks', 38.00, 27.50, 55, 20),
('Ice Cream Cup', '4801234503018', 'Frozen', 35.00, 24.00, 26, 15),
('Toothpaste 50g', '4801234504015', 'Personal Care', 49.00, 35.00, 31, 10);
```

---

## Step 4: Create Test Users in Supabase Authentication

1. Go to **Authentication** -> **Users** in your Supabase sidebar.
2. Click **Add User** -> **Create User**:
   - **Admin User**:
     - Email: `admin@kaching.store`
     - Password: `password123`
     - Auto Confirm: Enabled
   - **Employee User**:
     - Email: `employee@kaching.store`
     - Password: `password123`
     - Auto Confirm: Enabled

3. **Link Users to Profiles**:
   Go back to **SQL Editor**, paste and run this SQL to assign their roles in the `profiles` table:
   *(Note: Replace the UUIDs with the actual UUIDs generated for your users in the Authentication tab)*

   ```sql
   -- Insert profiles for your test users (update UUIDs from Authentication tab)
   -- Example:
   -- insert into public.profiles (id, full_name, email, is_admin) values
   -- ('YOUR_ADMIN_UUID_HERE', 'Carlo Dela Cruz', 'admin@kaching.store', true),
   -- ('YOUR_EMPLOYEE_UUID_HERE', 'Maria Santos', 'employee@kaching.store', false);
   ```
   *(Alternatively, you can write a Supabase Database Trigger so profiles are created automatically upon signup).*
