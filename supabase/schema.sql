-- Sleeper Build backend schema (Supabase / PostgreSQL)
-- Paste this whole file into Supabase > SQL Editor > New query > Run.
-- Safe to run more than once.

-- ============ Tables ============
create table if not exists public.organizations (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text,
  role text not null default 'client' check (role in ('client', 'coach', 'admin')),
  org_id uuid references public.organizations(id) on delete set null,
  created_at timestamptz not null default now()
);

-- Links a coach to the clients they are allowed to see (used by the future coach dashboard)
create table if not exists public.coach_clients (
  coach_id uuid not null references public.profiles(id) on delete cascade,
  client_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (coach_id, client_id)
);

-- One synced snapshot per user (workouts, meals, measurements, plan, groceries)
create table if not exists public.user_data (
  user_id uuid primary key references auth.users(id) on delete cascade,
  data jsonb not null,
  updated_at timestamptz not null default now()
);

-- ============ Triggers ============
create or replace function public.touch_updated_at()
returns trigger language plpgsql as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

drop trigger if exists user_data_touch on public.user_data;
create trigger user_data_touch
  before insert or update on public.user_data
  for each row execute function public.touch_updated_at();

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into public.profiles (id, display_name)
  values (new.id, coalesce(new.raw_user_meta_data->>'display_name', split_part(new.email, '@', 1)))
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ============ Row level security ============
alter table public.organizations enable row level security;
alter table public.profiles enable row level security;
alter table public.coach_clients enable row level security;
alter table public.user_data enable row level security;

drop policy if exists "profiles: read own" on public.profiles;
create policy "profiles: read own" on public.profiles
  for select using (auth.uid() = id);

drop policy if exists "profiles: update own" on public.profiles;
create policy "profiles: update own" on public.profiles
  for update using (auth.uid() = id) with check (auth.uid() = id);

-- Users may only change their display name; role and organisation are set by you (admin).
revoke update on public.profiles from authenticated;
grant update (display_name) on public.profiles to authenticated;

drop policy if exists "coach_clients: read own links" on public.coach_clients;
create policy "coach_clients: read own links" on public.coach_clients
  for select using (auth.uid() = coach_id or auth.uid() = client_id);

drop policy if exists "user_data: read own" on public.user_data;
create policy "user_data: read own" on public.user_data
  for select using (auth.uid() = user_id);

drop policy if exists "user_data: insert own" on public.user_data;
create policy "user_data: insert own" on public.user_data
  for insert with check (auth.uid() = user_id);

drop policy if exists "user_data: update own" on public.user_data;
create policy "user_data: update own" on public.user_data
  for update using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "user_data: coach reads clients" on public.user_data;
create policy "user_data: coach reads clients" on public.user_data
  for select using (
    exists (
      select 1 from public.coach_clients cc
      where cc.coach_id = auth.uid() and cc.client_id = user_data.user_id
    )
  );

-- ============ In-app account deletion (required by Google Play) ============
create or replace function public.delete_my_account()
returns void language plpgsql security definer set search_path = public, auth as $$
begin
  delete from auth.users where id = auth.uid();
end;
$$;

revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;
