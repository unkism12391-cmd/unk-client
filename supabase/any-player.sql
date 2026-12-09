-- UNK ELO: kills against ANY player count (queue fights only). Run after admin.sql (safe to run again).
--  * Opponent also on UNK Client: both clients must report it (so their Ranked OFF is respected).
--  * Opponent not on UNK Client: your own report counts (the edge function checks with Mojang that the
--    account is real). At most 20 counted kills a day this way, and once per 5 hours per opponent.
-- Non-UNK players get a hidden rating (unk = false) and don't show on the tier list.

-- Everyone already in the table signed in with UNK Client, so they're UNK players.
do $m$
begin
  if not exists (select 1 from information_schema.columns where table_name = 'players' and column_name = 'unk') then
    alter table players add column unk boolean not null default false;
    update players set unk = true;
  end if;
end
$m$;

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
  other_unk boolean;
  today_count integer;
begin
  if p_killer = p_victim or p_reporter not in (p_killer, p_victim) then
    return null;
  end if;
  if server_key = '' or server_key = 'singleplayer' or server_key ~ '^(localhost|127\.|192\.168\.|10\.)' then
    return null;
  end if;
  if not coalesce(p_queue, false) then
    return null;
  end if;
  if exists (select 1 from players where uuid in (p_killer, p_victim) and banned) then
    return null;
  end if;
  select unk into other_unk from players where uuid = other_side;
  if other_unk is null then
    return null;
  end if;

  if other_unk then
    -- Both on UNK Client: wait for the other side's report.
    if exists (select 1 from kill_reports where killer = p_killer and victim = p_victim and reporter = p_reporter
               and created_at > now() - interval '3 minutes') then
      return null;
    end if;
    select * into m from kill_reports
      where killer = p_killer and victim = p_victim and reporter = other_side and created_at > now() - interval '3 minutes'
      order by created_at limit 1 for update skip locked;
    if not found then
      insert into kill_reports (killer, victim, reporter, server, queue, ip_hash)
        values (p_killer, p_victim, p_reporter, server_key, true, p_ip);
      return null;
    end if;
    delete from kill_reports where id = m.id;
    delete from kill_reports where created_at < now() - interval '10 minutes';
    if m.server is distinct from server_key or not m.queue then
      return null;
    end if;
    if m.ip_hash is not null and m.ip_hash = p_ip then
      return null;
    end if;
  else
    -- Opponent not on UNK Client: this report alone counts, up to 20 a day.
    select count(*) into today_count from kills k join players o on o.uuid = case when k.killer = p_reporter then k.victim else k.killer end
      where (k.killer = p_reporter or k.victim = p_reporter) and not o.unk and k.created_at > now() - interval '1 day';
    if today_count >= 20 then
      return null;
    end if;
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
