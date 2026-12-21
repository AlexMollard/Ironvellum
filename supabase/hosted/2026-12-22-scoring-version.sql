-- Apply after schema 39. Lets a new strength-score formula restate a lifter's lifetime strength.
--
-- push_aggregates merges lifetime_strength with greatest(), so a rescore that LOWERS a total (strength
-- score v4 lowers most Novice totals) never reached the board. profiles.scoring_version records which
-- formula the stored total was computed under, and the RPC takes the client's:
--   * a higher version replaces the total and the version;
--   * the same version keeps the greatest() rule that protects a reinstall;
--   * a lower version (an older build) leaves the total alone: it is on another scale.
-- Older builds keep working: they call without p_scoring_version, which defaults to 3, the formula
-- every stored total was computed under. The leaderboard view gains scoring_version so a client can
-- rank strength only among totals on one scale. Safe to reapply.
begin;

alter table profiles add column if not exists scoring_version int not null default 3
    check (scoring_version between 1 and 1000);

-- A new argument is a new signature: drop the old one so a six-argument call from an older build
-- resolves to this function (through the default) instead of finding two candidates.
drop function if exists public.push_aggregates(bigint, bigint, int, bigint, int, double precision);

create or replace function push_aggregates(
    p_total_xp bigint,
    p_lifetime_strength bigint,
    p_streak_days int,
    p_shadow_essence bigint,
    p_shadow_count int,
    p_shadow_rate double precision,
    p_scoring_version int default 3
)
returns void
language plpgsql
security definer
set search_path = pg_catalog, public
as $$
declare
    uid uuid := auth.uid();
    derived_titles int;
    claimed_xp bigint;
    claimed_strength bigint;
    claimed_version int;
begin
    if uid is null then
        raise exception 'push_aggregates requires a signed-in hunter';
    end if;

    select count(*) into derived_titles from earned_titles where user_id = uid;

    claimed_xp := least(greatest(coalesce(p_total_xp, 0), 0), 100000000);
    claimed_strength := least(greatest(coalesce(p_lifetime_strength, 0), 0), 100000000);
    claimed_version := least(greatest(coalesce(p_scoring_version, 3), 1), 1000);

    update profiles p set
        total_xp          = greatest(p.total_xp, claimed_xp),
        level             = monarch_level(greatest(p.total_xp, claimed_xp)),
        titles_count      = derived_titles,
        lifetime_strength = case
            when claimed_version > p.scoring_version then claimed_strength
            when claimed_version = p.scoring_version then greatest(p.lifetime_strength, claimed_strength)
            else p.lifetime_strength
        end,
        scoring_version   = greatest(p.scoring_version, claimed_version),
        streak_days       = least(greatest(coalesce(p_streak_days, 0), 0), 3650),
        shadow_essence    = greatest(p.shadow_essence, least(greatest(coalesce(p_shadow_essence, 0), 0), 1000000000)),
        shadow_count      = greatest(p.shadow_count, least(greatest(coalesce(p_shadow_count, 0), 0), 100000)),
        shadow_rate       = least(greatest(coalesce(p_shadow_rate, 0), 0), 1000000)
    where p.id = uid;
end;
$$;
revoke execute on function public.push_aggregates(bigint, bigint, int, bigint, int, double precision, int) from public, anon;
grant execute on function public.push_aggregates(bigint, bigint, int, bigint, int, double precision, int) to authenticated;

create or replace view leaderboard with (security_invoker = true) as
select
    p.id,
    p.display_name,
    p.current_title_id,
    p.level,
    p.total_xp,
    p.streak_days,
    p.titles_count,
    p.lifetime_strength,
    (select count(*) from sessions s
      where s.user_id = p.id
        and s.completed_at > now() - interval '7 days') as sessions_last_7d,
    p.current_crest_id,
    -- Appended last: create or replace view can only add columns at the end.
    p.scoring_version
from profiles p;

create or replace function public.schema_version() returns int language sql stable as $$ select 40 $$;
revoke execute on function public.schema_version() from public;
grant execute on function public.schema_version() to anon,authenticated;

commit;
