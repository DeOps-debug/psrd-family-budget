-- ПСРД family sync schema. Apply in a dedicated Supabase project.
-- Financial records are synced as opaque JSON payloads; the client remains offline-first.
create extension if not exists pgcrypto;

create table if not exists public.families (
  id uuid primary key default gen_random_uuid(),
  name text not null check (length(trim(name)) between 1 and 80),
  owner_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);

create table if not exists public.family_members (
  family_id uuid not null references public.families(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null check (role in ('owner','member')),
  joined_at timestamptz not null default now(),
  primary key (family_id, user_id)
);

create table if not exists public.family_invites (
  id uuid primary key default gen_random_uuid(),
  family_id uuid not null references public.families(id) on delete cascade,
  token_hash text not null unique,
  created_by uuid not null references auth.users(id) on delete cascade,
  expires_at timestamptz not null,
  redeemed_by uuid references auth.users(id) on delete set null,
  redeemed_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.sync_records (
  family_id uuid not null references public.families(id) on delete cascade,
  entity_type text not null check (entity_type in ('entry','category','account','debt','goal','planned_payment','budget','recurring_rule','receipt')),
  entity_id text not null,
  payload jsonb not null,
  version bigint not null default 1,
  updated_by uuid not null references auth.users(id),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  primary key (family_id, entity_type, entity_id)
);

create index if not exists sync_records_updated_idx on public.sync_records(family_id, updated_at);

create or replace function public.is_family_member(target_family uuid)
returns boolean
language sql stable security definer
set search_path = public
as $$
  select exists (
    select 1 from public.family_members
    where family_id = target_family and user_id = auth.uid()
  );
$$;

create or replace function public.add_family_owner()
returns trigger
language plpgsql security definer
set search_path = public
as $$
begin
  insert into public.family_members(family_id, user_id, role)
  values (new.id, new.owner_id, 'owner')
  on conflict do nothing;
  return new;
end;
$$;

drop trigger if exists families_add_owner on public.families;
create trigger families_add_owner after insert on public.families
for each row execute function public.add_family_owner();

alter table public.families enable row level security;
alter table public.family_members enable row level security;
alter table public.family_invites enable row level security;
alter table public.sync_records enable row level security;

create policy "family members can read their families" on public.families
for select to authenticated using (public.is_family_member(id));
create policy "users create own family" on public.families
for insert to authenticated with check (owner_id = auth.uid());
create policy "owners update family" on public.families
for update to authenticated using (owner_id = auth.uid()) with check (owner_id = auth.uid());
create policy "owners delete family" on public.families
for delete to authenticated using (owner_id = auth.uid());

create policy "members see membership" on public.family_members
for select to authenticated using (public.is_family_member(family_id));
create policy "owners add members" on public.family_members
for insert to authenticated with check (
  exists (select 1 from public.families f where f.id = family_id and f.owner_id = auth.uid())
  and role = 'member'
);
create policy "owners remove members" on public.family_members
for delete to authenticated using (
  exists (select 1 from public.families f where f.id = family_id and f.owner_id = auth.uid())
  or user_id = auth.uid()
);

-- Invite tokens are created/redeemed only through a server-side Edge Function.
create policy "owners read invites" on public.family_invites
for select to authenticated using (
  exists (select 1 from public.families f where f.id = family_id and f.owner_id = auth.uid())
);
create policy "owners revoke invites" on public.family_invites
for delete to authenticated using (
  exists (select 1 from public.families f where f.id = family_id and f.owner_id = auth.uid())
);

create policy "family members read sync records" on public.sync_records
for select to authenticated using (public.is_family_member(family_id));
create policy "family members add sync records" on public.sync_records
for insert to authenticated with check (
  public.is_family_member(family_id) and updated_by = auth.uid()
);
create policy "family members update sync records" on public.sync_records
for update to authenticated using (public.is_family_member(family_id))
with check (public.is_family_member(family_id) and updated_by = auth.uid());
create policy "family members delete sync records" on public.sync_records
for delete to authenticated using (public.is_family_member(family_id));

-- Enable Realtime on sync records. If already published, ignore duplicate membership.
do $$
begin
  alter publication supabase_realtime add table public.sync_records;
exception when duplicate_object then null;
end $$;

grant select, insert, update, delete on public.families, public.family_members, public.family_invites, public.sync_records to authenticated;
