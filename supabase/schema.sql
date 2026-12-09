-- UNK Client ELO: paste all of this into Supabase > SQL Editor > New query, then Run.
-- Anyone can READ players (the tier list and profiles). Only the unk-elo edge function can WRITE,
-- after it has checked with Mojang who the player is, and only when both players confirm a kill.

create table if not exists players (
  uuid          text primary key check (uuid ~ '^[0-9a-f]{32}$'),
  name          text not null check (char_length(name) between 1 and 16),
  elo           integer not null default 1000,
  kills         integer not null default 0,
  deaths        integer not null default 0,
  play_seconds  bigint  not null default 0,
  first_seen    timestamptz not null default now(),
  last_seen     timestamptz not null default now()
);
create index if not exists players_elo on players (elo desc);

-- One side's report of a kill. A kill only counts when the other side reports the same one.
create table if not exists kill_reports (
  id         bigserial primary key,
  killer     text not null,
  victim     text not null,
  reporter   text not null,
  created_at timestamptz not null default now()
);
create index if not exists kill_reports_pair on kill_reports (killer, victim, created_at);

-- Confirmed kills (kept for profiles and anti-farming).
create table if not exists kills (
  id         bigserial primary key,
  killer     text not null references players(uuid),
  victim     text not null references players(uuid),
  change     integer not null,
  created_at timestamptz not null default now()
);
create index if not exists kills_killer on kills (killer, created_at desc);
create index if not exists kills_victim on kills (victim, created_at desc);

alter table players      enable row level security;
alter table kill_reports enable row level security;
alter table kills        enable row level security;

drop policy if exists "anyone can read players" on players;
create policy "anyone can read players" on players for select using (true);
drop policy if exists "anyone can read kills" on kills;
create policy "anyone can read kills" on kills for select using (true);
-- No insert/update/delete policies: only the edge function (service role) can write.

-- Records one side's report; if the other side already reported the same kill in the last
-- 3 minutes, applies it: Elo with K = 32, and no Elo for farming the same player
-- (more than 3 counted kills on them in an hour). Returns the killer's Elo change, or null.
create or replace function report_kill(p_killer text, p_victim text, p_reporter text)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
  other_side text := case when p_reporter = p_killer then p_victim else p_killer end;
  match_id   bigint;
  rk integer; rv integer; expected double precision; delta integer;
  recent integer;
begin
  if p_killer = p_victim or p_reporter not in (p_killer, p_victim) then
    return null;
  end if;
  -- Already reported by this side recently: ignore the duplicate.
  if exists (select 1 from kill_reports where killer = p_killer and victim = p_victim and reporter = p_reporter
             and created_at > now() - interval '3 minutes') then
    return null;
  end if;
  select id into match_id from kill_reports
    where killer = p_killer and victim = p_victim and reporter = other_side and created_at > now() - interval '3 minutes'
    order by created_at limit 1 for update skip locked;
  if match_id is null then
    insert into kill_reports (killer, victim, reporter) values (p_killer, p_victim, p_reporter);
    return null;
  end if;
  delete from kill_reports where id = match_id;
  delete from kill_reports where created_at < now() - interval '10 minutes';

  select elo into rk from players where uuid = p_killer for update;
  select elo into rv from players where uuid = p_victim for update;
  if rk is null or rv is null then
    return null;
  end if;
  select count(*) into recent from kills where killer = p_killer and victim = p_victim and created_at > now() - interval '1 hour';
  if recent >= 3 then
    delta := 0;
  else
    expected := 1.0 / (1.0 + power(10.0, (rv - rk) / 400.0));
    delta := greatest(1, round(32 * (1 - expected)));
  end if;
  update players set elo = elo + delta, kills = kills + 1 where uuid = p_killer;
  update players set elo = greatest(100, elo - delta), deaths = deaths + 1 where uuid = p_victim;
  insert into kills (killer, victim, change) values (p_killer, p_victim, delta);
  return delta;
end;
$$;

revoke all on function report_kill(text, text, text) from public, anon, authenticated;
