-- Shared data for the "Our Time" widgets. Run once in Supabase > SQL Editor.
-- Nobody can read the table directly; the two widgets use the functions below,
-- and only with the secret pair code.
create table if not exists public.widget_pair (
  code text primary key,
  her jsonb,
  chris jsonb,
  updated_at timestamptz not null default now()
);
alter table public.widget_pair enable row level security;
revoke all on public.widget_pair from anon, authenticated;

create or replace function public.widget_put(p_code text, p_who text, p_data jsonb)
returns void language plpgsql security definer set search_path = public as $$
begin
  if p_code is null or length(p_code) < 16 then raise exception 'bad code'; end if;
  if p_who = 'her' then
    insert into widget_pair(code, her) values (p_code, p_data)
    on conflict (code) do update set her = excluded.her, updated_at = now();
  elsif p_who = 'chris' then
    insert into widget_pair(code, chris) values (p_code, p_data)
    on conflict (code) do update set chris = excluded.chris, updated_at = now();
  else
    raise exception 'bad who';
  end if;
end $$;

create or replace function public.widget_get(p_code text)
returns jsonb language sql security definer stable set search_path = public as $$
  select jsonb_build_object('her', her, 'chris', chris) from widget_pair where code = p_code;
$$;

revoke all on function public.widget_put(text, text, jsonb) from public;
revoke all on function public.widget_get(text) from public;
grant execute on function public.widget_put(text, text, jsonb) to anon, authenticated;
grant execute on function public.widget_get(text) to anon, authenticated;
