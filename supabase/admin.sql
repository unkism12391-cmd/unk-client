-- UNK ELO admin mode. Run in Supabase > SQL Editor after ranked-rules.sql (safe to run again).
-- Admins are listed by Minecraft account ID (not name), and only the edge function can read the list.

create table if not exists admins (uuid text primary key);
alter table admins enable row level security; -- no policies: nobody but the edge function can see or change it
insert into admins (uuid) values ('6e71accc7e87413389d59df516187db6') on conflict do nothing; -- UNKISM

alter table players add column if not exists banned boolean not null default false;
alter table players add column if not exists badge  text check (badge is null or char_length(badge) <= 16);
update players set badge = 'Owner' where uuid = '6e71accc7e87413389d59df516187db6' and badge is null;

-- Banned players' kills and deaths never count.
create or replace function report_kill(p_killer text, p_victim text, p_reporter text, p_server text, p_queue boolean, p_ip text)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
  other_side text := case when p_reporter = p_killer then p_victim else p_killer end;
  m   kill_reports%rowtype;
  rk integer; rv integer; expected double precision; delta integer;
  server_key text := lower(coalesce(p_server, ''));
begin
  if p_killer = p_victim or p_reporter not in (p_killer, p_victim) then
    return null;
  end if;
  if server_key = '' or server_key = 'singleplayer' or server_key ~ '^(localhost|127\.|192\.168\.|10\.)' then
    return null;
  end if;
  if exists (select 1 from players where uuid in (p_killer, p_victim) and banned) then
    return null;
  end if;
  if exists (select 1 from kill_reports where killer = p_killer and victim = p_victim and reporter = p_reporter
             and created_at > now() - interval '3 minutes') then
    return null;
  end if;
  select * into m from kill_reports
    where killer = p_killer and victim = p_victim and reporter = other_side and created_at > now() - interval '3 minutes'
    order by created_at limit 1 for update skip locked;
  if not found then
    insert into kill_reports (killer, victim, reporter, server, queue, ip_hash)
      values (p_killer, p_victim, p_reporter, server_key, coalesce(p_queue, false), p_ip);
    return null;
  end if;
  delete from kill_reports where id = m.id;
  delete from kill_reports where created_at < now() - interval '10 minutes';

  if m.server is distinct from server_key or not m.queue or not coalesce(p_queue, false) then
    return null;
  end if;
  if m.ip_hash is not null and m.ip_hash = p_ip then
    return null;
  end if;

  select elo into rk from players where uuid = p_killer for update;
  select elo into rv from players where uuid = p_victim for update;
  if rk is null or rv is null then
    return null;
  end if;
  if exists (select 1 from kills where change > 0 and created_at > now() - interval '5 hours'
             and ((killer = p_killer and victim = p_victim) or (killer = p_victim and victim = p_killer))) then
    delta := 0;
  else
    expected := 1.0 / (1.0 + power(10.0, (rv - rk) / 400.0));
    delta := greatest(1, round(32 * (1 - expected)));
  end if;
  update players set elo = elo + delta, kills = kills + 1 where uuid = p_killer;
  update players set elo = greatest(100, elo - delta), deaths = deaths + 1 where uuid = p_victim;
  insert into kills (killer, victim, change, server) values (p_killer, p_victim, delta, server_key);
  return delta;
end;
$$;
revoke all on function report_kill(text, text, text, text, boolean, text) from public, anon, authenticated;

-- Admin: undo one ranked kill (gives the Elo back and removes the kill and the death).
create or replace function admin_undo_kill(p_id bigint)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare k kills%rowtype;
begin
  select * into k from kills where id = p_id for update;
  if not found then
    return false;
  end if;
  update players set elo = elo - k.change, kills = greatest(0, kills - 1) where uuid = k.killer;
  update players set elo = elo + k.change, deaths = greatest(0, deaths - 1) where uuid = k.victim;
  delete from kills where id = p_id;
  return true;
end;
$$;
revoke all on function admin_undo_kill(bigint) from public, anon, authenticated;
