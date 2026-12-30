create table public.devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null,
  created_at timestamptz not null default now(),
  unique (id, user_id)
);

create table public.locations (
  id bigint generated always as identity primary key,
  device_id uuid not null,
  user_id uuid not null default auth.uid(),
  latitude double precision not null check (latitude between -90 and 90),
  longitude double precision not null check (longitude between -180 and 180),
  accuracy real,
  battery smallint check (battery between 0 and 100),
  created_at timestamptz not null default now(),
  foreign key (device_id, user_id)
    references public.devices (id, user_id) on delete cascade
);

create index on public.locations (device_id, created_at desc);

alter table public.devices enable row level security;
alter table public.locations enable row level security;
alter table public.devices add column if not exists lost_mode boolean not null default false;

grant select, insert, update, delete on public.devices to authenticated;
grant select, insert, delete on public.locations to authenticated;

create policy "meus dispositivos" on public.devices
  for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());

create policy "minhas localizacoes" on public.locations
  for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());
delete from public.devices
where name = 'HUAWEI COL-L29'
and id not in (
  select id from public.devices
  where name = 'HUAWEI COL-L29'
  order by created_at desc
  limit 1
);