-- Backend assertion suite. Exits non-zero on the first broken guarantee, so it
-- can gate CI the way the instrumented suite gates the app.
--
-- The probes beside this file are for reading: they print values a human
-- compares. This one decides. Every check restates a guarantee the baseline
-- deliberately establishes, so an edit that quietly undoes one fails here
-- instead of in production.
--
--   docker run -d --rm --name pg -e POSTGRES_PASSWORD=probe -p 5432:5432 postgres:16
--   psql -f supabase/test/supabase_stub.sql
--   psql -v ON_ERROR_STOP=1 -f supabase/migrations/0001_baseline.sql
--   psql -v ON_ERROR_STOP=1 -f supabase/test/assert_all.sql
--
-- Order matters: helpers, then a schema-presence guard (so an unapplied
-- baseline fails on its own line rather than as a scatter of denials that look
-- like the guarantees holding), then fixtures, then the checks.
\set ON_ERROR_STOP 1

-- ------------------------------------------------------------------- helpers
create or replace function assert_true(ok boolean, what text)
returns void language plpgsql as $$
begin
    if ok is not true then
        raise exception 'ASSERTION FAILED: %', what;
    end if;
end;
$$;

-- Runs a statement as a hunter and reports whether it was refused FOR THE
-- EXPECTED REASON.
--
-- An earlier version caught `when others` and returned true, which meant any
-- error read as "refused": a typo, a missing table, or a migration that never
-- applied would have turned most of this suite vacuously green. The SQLSTATE
-- must match; anything else is re-raised so it surfaces as a failure.
--
--   42501  insufficient_privilege  - a revoked grant, or an RLS refusal
--   23514  check_violation         - a bounding CHECK constraint
--   P0001  raise_exception         - a guard trigger saying no
create or replace function refused_as(uid uuid, stmt text, expected text[])
returns boolean language plpgsql as $$
declare
    state text;
    msg text;
begin
    perform set_config('probe.uid', uid::text, true);
    execute 'set local role authenticated';
    begin
        execute stmt;
        execute 'reset role';
        return false;
    exception when others then
        get stacked diagnostics state = returned_sqlstate, msg = message_text;
        execute 'reset role';
        if state = any (expected) then
            return true;
        end if;
        raise exception 'unexpected failure (SQLSTATE %) while checking a refusal: % [%]',
            state, msg, stmt;
    end;
end;
$$;

-- The refusal's SQLSTATE and message, or null when the statement ran. For the
-- rate limits the message IS the contract: the app shows it verbatim.
create or replace function refusal(uid uuid, stmt text)
returns text language plpgsql as $$
declare
    state text;
    msg text;
begin
    perform set_config('probe.uid', uid::text, true);
    execute 'set local role authenticated';
    begin
        execute stmt;
        execute 'reset role';
        return null;
    exception when others then
        get stacked diagnostics state = returned_sqlstate, msg = message_text;
        execute 'reset role';
        return state || ': ' || msg;
    end;
end;
$$;

-- A statement the lifter is entitled to run; the error text surfaces if not.
create or replace function must_run(uid uuid, stmt text, what text)
returns void language plpgsql as $$
declare
    r text := refusal(uid, stmt);
begin
    if r is not null then
        raise exception 'ASSERTION FAILED: % [%]', what, r;
    end if;
end;
$$;

-- The first column of the first row of [q], read as the lifter.
create or replace function value_as(uid uuid, q text)
returns text language plpgsql as $$
declare
    v text;
begin
    perform set_config('probe.uid', uid::text, true);
    execute 'set local role authenticated';
    execute q into v;
    execute 'reset role';
    return v;
end;
$$;

-- The same, as the shipped publishable key: the anon role.
create or replace function refused_as_anon(stmt text, expected text[])
returns boolean language plpgsql as $$
declare
    state text;
    msg text;
begin
    execute 'set local role anon';
    begin
        execute stmt;
        execute 'reset role';
        return false;
    exception when others then
        get stacked diagnostics state = returned_sqlstate, msg = message_text;
        execute 'reset role';
        if state = any (expected) then
            return true;
        end if;
        raise exception 'unexpected failure (SQLSTATE %) while checking an anon refusal: % [%]',
            state, msg, stmt;
    end;
end;
$$;

-- Signs a lifter up the way GoTrue does: one auth.users row, with the sign-up
-- metadata, and nothing else. Returns the display_name of the profile the
-- sign-up trigger made for it (null when it made none).
create or replace function sign_up(uid uuid, meta jsonb)
returns text language plpgsql as $$
begin
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, raw_user_meta_data, created_at, updated_at)
    values ('00000000-0000-0000-0000-000000000000', uid, 'authenticated', 'authenticated',
            uid || '@m.test', '', meta, now(), now());
    return (select p.display_name from profiles p where p.id = uid);
end;
$$;

-- ---------------------------------------------------------- schema is present
do $$
begin
    perform assert_true(to_regclass('auth.users') is not null, 'auth.users missing: apply supabase/test/supabase_stub.sql first');
    perform assert_true(to_regclass('public.profiles') is not null, 'profiles missing: the baseline did not apply');
    perform assert_true(to_regclass('public.session_likes') is not null, 'session_likes missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.find_hunter') is not null, 'find_hunter missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.push_aggregates') is not null, 'push_aggregates missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.monarch_level') is not null, 'monarch_level missing: the baseline did not apply completely');
    perform assert_true(to_regclass('public.session_comments') is not null, 'session_comments missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.my_inbox') is not null, 'my_inbox missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.handle_new_user') is not null, 'handle_new_user missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.display_name_available') is not null, 'display_name_available missing: the baseline did not apply completely');
    perform assert_true(to_regclass('public.circles') is not null, 'circles missing: the baseline did not apply completely');
    perform assert_true(to_regclass('public.circle_members') is not null, 'circle_members missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.create_circle') is not null, 'create_circle missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.join_circle') is not null, 'join_circle missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.leave_circle') is not null, 'leave_circle missing: the baseline did not apply completely');
    perform assert_true(to_regproc('public.my_circle') is not null, 'my_circle missing: the baseline did not apply completely');
    perform assert_true(
        exists (select 1 from pg_trigger t where t.tgrelid = 'auth.users'::regclass and t.tgname = 'on_auth_user_created' and not t.tgisinternal),
        'on_auth_user_created is not on auth.users: no profile is made at sign-up');
end $$;

-- ------------------------------------------------------------------ fixtures
-- do UPDATE, not nothing: the checks below mutate these rows, so a second run
-- has to start from the same place or it fails on its own leftovers.
insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
values ('00000000-0000-0000-0000-000000000000','a5500000-0000-4000-8000-000000000001','authenticated','authenticated','one@m.test','',now(),now()),
       ('00000000-0000-0000-0000-000000000000','a5500000-0000-4000-8000-000000000002','authenticated','authenticated','two@m.test','',now(),now()),
       ('00000000-0000-0000-0000-000000000000','a5500000-0000-4000-8000-000000000003','authenticated','authenticated','three@m.test','',now(),now())
on conflict (id) do nothing;

insert into profiles (id, display_name, visibility) values
    ('a5500000-0000-4000-8000-000000000001','Ayla','friends'),
    ('a5500000-0000-4000-8000-000000000002','Borin','friends'),
    ('a5500000-0000-4000-8000-000000000003','Cass','friends')
on conflict (id) do update set
    display_name = excluded.display_name,
    visibility = excluded.visibility;

insert into friendships (requester_id, addressee_id, accepted)
values ('a5500000-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000002', true)
on conflict do nothing;

insert into sessions (id, user_id, local_id, label, started_at, completed_at, strength_score)
values ('a5511111-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000001',
        1,'Pull', now() - interval '2 hour', now() - interval '1 hour', 42)
on conflict (id) do nothing;

insert into earned_titles (user_id, title_id, unlocked_at)
values ('a5500000-0000-4000-8000-000000000001','first-blood', now())
on conflict do nothing;

-- 1.4 "Talk" runs on lifters of its own, so a block or mute can never
-- mask a visibility leak the older checks exist to catch. Deleting the
-- identities first cascades everything they touched, so a re-run starts clean.
-- Dara is public and allied with Eli, Gus and Hale; Fenn is a private
-- stranger; Ivo is the rate-limit lifter.
delete from auth.users where id in (
    'a5500000-0000-4000-8000-000000000041','a5500000-0000-4000-8000-000000000042',
    'a5500000-0000-4000-8000-000000000043','a5500000-0000-4000-8000-000000000044',
    'a5500000-0000-4000-8000-000000000045','a5500000-0000-4000-8000-000000000046');
insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
select '00000000-0000-0000-0000-000000000000', ('a5500000-0000-4000-8000-0000000000' || n)::uuid,
       'authenticated', 'authenticated', 'talk' || n || '@m.test', '', now(), now()
from unnest(array['41','42','43','44','45','46']) n;
insert into profiles (id, display_name, visibility) values
    ('a5500000-0000-4000-8000-000000000041','Dara','public'),
    ('a5500000-0000-4000-8000-000000000042','Eli','public'),
    ('a5500000-0000-4000-8000-000000000043','Fenn','private'),
    ('a5500000-0000-4000-8000-000000000044','Gus','public'),
    ('a5500000-0000-4000-8000-000000000045','Hale','public'),
    ('a5500000-0000-4000-8000-000000000046','Ivo','public')
-- The sign-up trigger already made a neutral profile for each identity above.
on conflict (id) do update set
    display_name = excluded.display_name,
    visibility = excluded.visibility;
insert into friendships (requester_id, addressee_id, accepted) values
    ('a5500000-0000-4000-8000-000000000041','a5500000-0000-4000-8000-000000000042', true),
    ('a5500000-0000-4000-8000-000000000041','a5500000-0000-4000-8000-000000000044', true),
    ('a5500000-0000-4000-8000-000000000041','a5500000-0000-4000-8000-000000000045', true);
insert into sessions (id, user_id, local_id, label, title, note, started_at, completed_at, audience) values
    ('a5522222-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000041',1,'Pull','Open day','felt strong', now() - interval '3 hour', now() - interval '2 hour','profile'),
    ('a5522222-0000-4000-8000-000000000002','a5500000-0000-4000-8000-000000000041',2,'Push','','', now() - interval '3 hour', now() - interval '2 hour','friends'),
    ('a5522222-0000-4000-8000-000000000003','a5500000-0000-4000-8000-000000000041',3,'Legs','','', now() - interval '3 hour', now() - interval '2 hour','private'),
    ('a5522222-0000-4000-8000-000000000004','a5500000-0000-4000-8000-000000000042',1,'Pull','','', now() - interval '3 hour', now() - interval '2 hour','profile'),
    ('a5522222-0000-4000-8000-000000000005','a5500000-0000-4000-8000-000000000044',1,'Pull','','', now() - interval '3 hour', now() - interval '2 hour','profile'),
    ('a5522222-0000-4000-8000-000000000006','a5500000-0000-4000-8000-000000000045',1,'Pull','','', now() - interval '3 hour', now() - interval '2 hour','profile'),
    ('a5522222-0000-4000-8000-000000000007','a5500000-0000-4000-8000-000000000046',1,'Pull','','', now() - interval '3 hour', now() - interval '2 hour','profile');
insert into session_sets (session_id, exercise_name, set_index, reps, done)
values ('a5522222-0000-4000-8000-000000000003','Squat',0,5,true);
insert into session_likes (session_id, user_id, kind) values
    ('a5522222-0000-4000-8000-000000000003','a5500000-0000-4000-8000-000000000041','salute'),
    ('a5522222-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000044','iron'),
    ('a5522222-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000045','flame');
insert into session_comments (id, session_id, user_id, body) values
    ('a5533333-0000-4000-8000-000000000001','a5522222-0000-4000-8000-000000000003','a5500000-0000-4000-8000-000000000041','private note'),
    ('a5533333-0000-4000-8000-000000000002','a5522222-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000044','gus on pub'),
    ('a5533333-0000-4000-8000-000000000003','a5522222-0000-4000-8000-000000000004','a5500000-0000-4000-8000-000000000041','dara on eli'),
    ('a5533333-0000-4000-8000-000000000004','a5522222-0000-4000-8000-000000000004','a5500000-0000-4000-8000-000000000044','gus on eli'),
    ('a5533333-0000-4000-8000-000000000005','a5522222-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000045','hale on pub'),
    ('a5533333-0000-4000-8000-000000000006','a5522222-0000-4000-8000-000000000004','a5500000-0000-4000-8000-000000000045','hale on eli'),
    ('a5533333-0000-4000-8000-000000000007','a5522222-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000042','eli on pub');

-- Ayla holds a row in every 1.4 table, on both sides of each pair, so the
-- erase-account check at the end covers them.
insert into blocks (blocker_id, blocked_id)
values ('a5500000-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000046')
on conflict do nothing;
insert into mutes (muter_id, muted_id) values
    ('a5500000-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000043'),
    ('a5500000-0000-4000-8000-000000000045','a5500000-0000-4000-8000-000000000001')
on conflict do nothing;
insert into session_comments (session_id, user_id, body)
values ('a5511111-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000001','ayla note');
insert into session_likes (session_id, user_id, kind)
values ('a5511111-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000001','iron')
on conflict do nothing;
insert into inbox_seen (user_id) values ('a5500000-0000-4000-8000-000000000001') on conflict do nothing;
insert into reports (reporter_id, target_user_id, reason) values
    ('a5500000-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000003','spam'),
    ('a5500000-0000-4000-8000-000000000003','a5500000-0000-4000-8000-000000000001','other');

-- -------------------------------------------------------------- row security
do $$
declare
    n int;
    leaky text;
begin
    -- 0001: RLS is the only gate in this schema, so every table must have it on.
    select count(*) into n
    from pg_tables t
    where t.schemaname = 'public'
      and t.tablename in ('profiles','friendships','sessions','session_sets','earned_titles','level_ups','session_likes','comment_reactions',
                          'blocks','mutes','session_comments','inbox_seen','reports','friend_request_log','cloud_archives','lift_marks',
                          'session_set_details','imported_sessions','imported_session_sets','web_snapshots',
                          'circles','circle_members','circle_join_log','circle_weeks','circle_week_members','circle_events')
      and not t.rowsecurity;
    perform assert_true(n = 0, format('%s public table(s) have RLS disabled', n));

    perform assert_true(
        has_function_privilege('service_role','public.ironvellum_mcp_gateway(text,jsonb)','execute')
        and not has_function_privilege('anon','public.ironvellum_mcp_gateway(text,jsonb)','execute')
        and not has_function_privilege('authenticated','public.ironvellum_mcp_gateway(text,jsonb)','execute')
        and not has_schema_privilege('anon','ironvellum_mcp','usage')
        and not has_schema_privilege('authenticated','ironvellum_mcp','usage'),
        'MCP gateway must be private to its service role');
    perform assert_true(
        has_function_privilege('authenticated','public.ironvellum_mcp_drafts_page(integer,text)','execute')
        and not has_function_privilege('anon','public.ironvellum_mcp_drafts_page(integer,text)','execute')
        and not has_function_privilege('service_role','public.ironvellum_mcp_drafts_page(integer,text)','execute'),
        'MCP draft paging requires the authenticated app role');
    perform assert_true(not exists (
        select from pg_class c
        where c.relnamespace='ironvellum_mcp'::regnamespace and c.relkind='r' and
          (not c.relrowsecurity or has_table_privilege('anon',c.oid,'select,insert,update,delete')
                                or has_table_privilege('authenticated',c.oid,'select,insert,update,delete'))
    ), 'MCP tables require RLS and no direct user privileges');

    -- 0004/0007/0008: a view without security_invoker bypasses the RLS of the
    -- tables beneath it.
    select string_agg(c.relname, ', ') into leaky
    from pg_class c
    join pg_namespace ns on ns.oid = c.relnamespace
    where ns.nspname = 'public'
      and c.relkind = 'v'
      and coalesce((
            select o.option_value
            from pg_options_to_table(c.reloptions) o
            where o.option_name = 'security_invoker'
      ), 'false') <> 'true';
    perform assert_true(leaky is null, format('view(s) without security_invoker: %s', leaky));
end $$;

-- ------------------------------------------------------------------ 1.4 talk
do $$
declare
    dara uuid := 'a5500000-0000-4000-8000-000000000041';
    eli  uuid := 'a5500000-0000-4000-8000-000000000042';
    fenn uuid := 'a5500000-0000-4000-8000-000000000043';
    gus  uuid := 'a5500000-0000-4000-8000-000000000044';
    hale uuid := 'a5500000-0000-4000-8000-000000000045';
    ivo  uuid := 'a5500000-0000-4000-8000-000000000046';
    w_pub  uuid := 'a5522222-0000-4000-8000-000000000001';
    w_fr   uuid := 'a5522222-0000-4000-8000-000000000002';
    w_priv uuid := 'a5522222-0000-4000-8000-000000000003';
    w_eli  uuid := 'a5522222-0000-4000-8000-000000000004';
    w_ivo  uuid := 'a5522222-0000-4000-8000-000000000007';
    c_hale_pub uuid := 'a5533333-0000-4000-8000-000000000005';
    c_hale_eli uuid := 'a5533333-0000-4000-8000-000000000006';
    r text;
    t text;
    i int;
    missing text;
begin
    -- ------------------------------------------------ grants
    -- blocked_between is an oracle for who blocked whom: no client role at all.
    perform assert_true(
        not has_function_privilege('public', 'public.blocked_between(uuid, uuid)', 'execute')
            and not has_function_privilege('anon', 'public.blocked_between(uuid, uuid)', 'execute')
            and not has_function_privilege('authenticated', 'public.blocked_between(uuid, uuid)', 'execute'),
        'blocked_between() is callable by a client role: anyone can ask who blocked whom'
    );
    perform assert_true(
        refused_as(eli, format('select blocked_between(%L, %L)', dara, gus), array['42501']),
        'blocked_between() answers a signed-in lifter'
    );
    -- The shipped publishable key is anon: none of the 1.4 RPCs may answer it,
    -- and the ones the app or the policies call must answer authenticated.
    foreach t in array array['public.mark_inbox_seen()', 'public.my_inbox()',
                             'public.can_view_session(uuid, text)', 'public.can_see_author(uuid)'] loop
        perform assert_true(not has_function_privilege('anon', t, 'execute'),
            format('anon can execute %s with the shipped key', t));
        perform assert_true(has_function_privilege('authenticated', t, 'execute'),
            format('authenticated cannot execute %s: the app or a read policy breaks', t));
    end loop;
    -- Every 1.4 table is closed to the anon key outright.
    foreach t in array array['blocks', 'mutes', 'session_comments', 'inbox_seen', 'reports', 'friend_request_log'] loop
        perform assert_true(
            not has_table_privilege('anon', t, 'select') and not has_table_privilege('anon', t, 'insert'),
            format('anon holds privileges on %s', t));
    end loop;

    -- ------------------------------------------------ audience
    -- A private workout is the owner's alone, even for an ally, and so is
    -- everything hanging off it.
    perform assert_true(value_as(eli, format('select count(*) from sessions where id = %L', w_priv))::int = 0,
        'a private workout is served to an ally');
    perform assert_true(value_as(eli, format('select count(*) from session_sets where session_id = %L', w_priv))::int = 0,
        'the sets of a private workout are served to an ally');
    perform assert_true(value_as(eli, format('select count(*) from session_likes where session_id = %L', w_priv))::int = 0,
        'the reactions on a private workout are served to an ally');
    perform assert_true(value_as(eli, format('select count(*) from session_comments where session_id = %L', w_priv))::int = 0,
        'the comments on a private workout are served to an ally');
    perform assert_true(value_as(eli, format('select count(*) from public_feed where session_id = %L', w_priv))::int = 0,
        'a private workout reaches an ally''s feed');
    perform assert_true(
        refused_as(eli, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''hi'')', w_priv, eli), array['42501']),
        'an ally can comment on a private workout they cannot see');
    perform assert_true(
        refused_as(eli, format('insert into session_likes (session_id, user_id) values (%L, %L)', w_priv, eli), array['42501']),
        'an ally can react to a private workout they cannot see');
    -- ...but the owner still sees it all, or the zeros above prove nothing.
    perform assert_true(value_as(dara, format('select count(*) from sessions where id = %L', w_priv))::int = 1
            and value_as(dara, format('select count(*) from session_sets where session_id = %L', w_priv))::int = 1
            and value_as(dara, format('select count(*) from session_comments where session_id = %L', w_priv))::int = 1,
        'the owner cannot see their own private workout');

    -- 'friends' narrows a public profile to allies.
    perform assert_true(value_as(fenn, format('select count(*) from sessions where id = %L', w_fr))::int = 0,
        'a friends-audience workout is served to a stranger because the profile is public');
    perform assert_true(value_as(fenn, format('select count(*) from public_feed where session_id = %L', w_fr))::int = 0,
        'a friends-audience workout reaches a stranger''s feed');
    perform assert_true(value_as(eli, format('select count(*) from sessions where id = %L', w_fr))::int = 1,
        'a friends-audience workout is hidden from an ally');
    perform assert_true(value_as(fenn, format('select count(*) from sessions where id = %L', w_pub))::int = 1,
        'a profile-audience workout on a public profile is hidden from a stranger (the 1.3 behaviour broke)');

    -- ------------------------------------------------ reactions
    -- A 1.3 client inserts without a kind, with ignoreDuplicates.
    perform must_run(eli, format('insert into session_likes (session_id, user_id) values (%L, %L) on conflict do nothing', w_pub, eli),
        'a 1.3 like (no kind) is refused');
    perform must_run(eli, format('insert into session_likes (session_id, user_id) values (%L, %L) on conflict do nothing', w_pub, eli),
        'a repeated 1.3 like is refused');
    perform assert_true((select kind from session_likes where session_id = w_pub and user_id = eli) = 'salute',
        'a like without a kind does not read as salute');
    -- 1.4 upserts the kind; PostgREST SETs every sent column on conflict.
    perform must_run(eli, format(
        'insert into session_likes (session_id, user_id, kind) values (%L, %L, ''flame'') '
        'on conflict (session_id, user_id) do update set session_id = excluded.session_id, '
        'user_id = excluded.user_id, kind = excluded.kind', w_pub, eli),
        'the reaction upsert is refused: the kind can never change');
    perform assert_true((select kind from session_likes where session_id = w_pub and user_id = eli) = 'flame',
        'the reaction upsert did not change the kind');
    perform must_run(fenn, format('update session_likes set kind = ''iron'' where session_id = %L and user_id = %L', w_pub, eli),
        'a no-op update by a stranger errored');
    perform assert_true((select kind from session_likes where session_id = w_pub and user_id = eli) = 'flame',
        'another lifter changed someone else''s reaction');
    perform assert_true(
        refused_as(eli, format('update session_likes set session_id = %L where session_id = %L and user_id = %L', w_fr, w_pub, eli), array['P0001']),
        'a reaction can be moved onto another workout');
    perform assert_true(
        refused_as(eli, format('insert into session_likes (session_id, user_id, kind) values (%L, %L, ''heart'')', w_fr, eli), array['23514']),
        'session_likes accepts an unknown kind');

    -- ------------------------------------------------ comments
    perform assert_true(
        refused_as(eli, format('insert into session_comments (session_id, user_id, body) values (%L, %L, '''')', w_pub, eli), array['23514'])
            and refused_as(eli, format('insert into session_comments (session_id, user_id, body) values (%L, %L, E''  \n '')', w_pub, eli), array['23514'])
            and refused_as(eli, format('insert into session_comments (session_id, user_id, body) values (%L, %L, repeat(''x'', 281))', w_pub, eli), array['23514']),
        'session_comments.body accepts an empty, blank or over-280 body');
    perform must_run(eli, format('insert into session_comments (session_id, user_id, body) values (%L, %L, repeat(''y'', 280))', w_pub, eli),
        'a 280-character comment is refused');
    perform must_run(eli, format('delete from session_comments where user_id = %L and body = repeat(''y'', 280)', eli),
        'an author cannot delete their own comment');
    perform assert_true(not exists (select 1 from session_comments where user_id = eli and body = repeat('y', 280)),
        'an author''s delete of their own comment removed nothing');

    -- The name on a comment is the author's, never the request's.
    perform assert_true(
        refused_as(eli, format('insert into session_comments (session_id, user_id, author_name, body) values (%L, %L, ''Dara'', ''hi'')', w_pub, eli), array['42501']),
        'a client can write session_comments.author_name: a comment can be signed with an ally''s name');
    perform assert_true(
        refused_as(eli, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''hi'')', w_pub, dara), array['42501']),
        'a comment can be posted under another lifter''s id');
    insert into session_comments (session_id, user_id, author_name, body, created_at)
    values (w_pub, eli, 'Dara', 'forged', '2000-01-01')
    returning author_name, created_at::text into r, t;
    delete from session_comments where user_id = eli and body = 'forged';
    perform assert_true(r = 'Eli', format('author_name is taken from the insert (stored %s), not the profile', r));
    perform assert_true(t::timestamptz > now() - interval '1 minute',
        format('created_at is taken from the insert (stored %s): a comment can be backdated', t));
    -- A rename reaches every old comment.
    update profiles set display_name = 'Halden' where id = hale;
    select author_name into r from session_comments where id = c_hale_pub;
    update profiles set display_name = 'Hale' where id = hale;
    perform assert_true(r = 'Halden', format('a rename left the old name on a comment (%s)', r));

    -- ------------------------------------------------ comment reactions
    perform must_run(eli, format(
        'insert into comment_reactions (comment_id, user_id, kind) values (%L, %L, ''iron'') '
        'on conflict (comment_id, user_id) do update set comment_id = excluded.comment_id, '
        'user_id = excluded.user_id, kind = excluded.kind', c_hale_pub, eli),
        'a lifter cannot react to a comment they can read');
    perform must_run(eli, format(
        'insert into comment_reactions (comment_id, user_id, kind) values (%L, %L, ''flame'') '
        'on conflict (comment_id, user_id) do update set comment_id = excluded.comment_id, '
        'user_id = excluded.user_id, kind = excluded.kind', c_hale_pub, eli),
        'the comment reaction upsert is refused');
    perform assert_true((select kind from comment_reactions where comment_id = c_hale_pub and user_id = eli) = 'flame',
        'the comment reaction upsert did not change the kind');
    perform assert_true(
        refused_as(eli, format('insert into comment_reactions (comment_id, user_id, kind) values (%L, %L, ''iron'')', 'a5533333-0000-4000-8000-000000000001', eli), array['42501']),
        'an ally can react to a comment on a private workout');
    perform assert_true(
        refused_as(eli, format('insert into comment_reactions (comment_id, user_id, kind) values (%L, %L, ''iron'')', c_hale_pub, dara), array['42501']),
        'a comment reaction can be posted under another lifter''s id');
    perform assert_true(
        refused_as(eli, format('insert into comment_reactions (comment_id, user_id, kind) values (%L, %L, ''wave'')', c_hale_pub, eli), array['23514']),
        'comment_reactions.kind accepts an unknown kind');
    perform assert_true(
        (select count(*) from comment_reactions where comment_id = c_hale_pub) = 1
        and value_as(hale, 'select count(*) from my_comment_reactions()')::int = 1
        and value_as(eli, 'select count(*) from my_comment_reactions()')::int = 0,
        'the comment author is not the only one told of a reaction to their comment');
    delete from comment_reactions where comment_id = c_hale_pub;

    -- ------------------------------------------------ mute
    perform must_run(eli, format('insert into mutes (muter_id, muted_id) values (%L, %L)', eli, hale), 'a lifter cannot mute');
    perform assert_true((select muted_name from mutes where muter_id = eli and muted_id = hale) = 'Hale',
        'muted_name is not filled from the profile');
    perform assert_true(value_as(eli, format('select count(*) from session_comments where id = %L', c_hale_pub))::int = 0,
        'a muted lifter''s comment is still shown to the muter');
    perform assert_true(value_as(fenn, format('select count(*) from session_comments where id = %L', c_hale_pub))::int = 1
            and value_as(dara, format('select count(*) from session_comments where id = %L', c_hale_pub))::int = 1,
        'a mute hid the comment from everyone, not only the muter');
    perform assert_true(value_as(eli, format('select count(*) from public_feed where user_id = %L', hale))::int = 0,
        'a muted lifter''s workouts still reach the muter''s feed');
    perform assert_true(value_as(fenn, format('select count(*) from public_feed where user_id = %L', hale))::int = 1,
        'a mute hid the lifter''s workouts from someone who did not mute them');
    perform assert_true(value_as(eli, format('select count(*) from my_inbox() where actor_id = %L', hale))::int = 0,
        'a muted lifter''s comment still reaches the muter''s inbox');
    perform assert_true(value_as(eli, format('select count(*) from my_inbox() where actor_id = %L and kind = ''comment''', dara))::int = 1,
        'the inbox drops a comment by a lifter nobody muted');
    perform assert_true(value_as(hale, format('select count(*) from mutes where muted_id = %L', hale))::int = 0,
        'the muted lifter can see that they were muted');

    -- ------------------------------------------------ block
    -- Before: Gus is Dara's ally and both see each other, so every zero after
    -- the block is the block's doing.
    perform assert_true(value_as(gus, format('select count(*) from sessions where id = %L', w_pub))::int = 1
            and value_as(dara, format('select count(*) from session_comments where user_id = %L', gus))::int = 2
            and value_as(dara, format('select count(*) from my_inbox() where actor_id = %L', gus))::int = 3,
        'block fixtures are not visible before the block, so its checks would be vacuous');
    perform must_run(dara, format('insert into blocks (blocker_id, blocked_id) values (%L, %L)', dara, gus), 'a lifter cannot block');
    perform assert_true((select blocked_name from blocks where blocker_id = dara and blocked_id = gus) = 'Gus',
        'blocked_name is not filled from the profile (the BLOCKED list would show nothing)');
    perform assert_true(not exists (select 1 from friendships
                                    where least(requester_id, addressee_id) = least(dara, gus)
                                      and greatest(requester_id, addressee_id) = greatest(dara, gus)),
        'blocking left the friendship in place');
    perform assert_true(value_as(gus, format('select count(*) from profiles where id = %L', dara))::int = 0
            and value_as(dara, format('select count(*) from profiles where id = %L', gus))::int = 0,
        'a block does not hide both public profiles from each other');
    perform assert_true(value_as(gus, format('select count(*) from sessions where user_id = %L', dara))::int = 0
            and value_as(dara, format('select count(*) from sessions where user_id = %L', gus))::int = 0,
        'a block does not hide the workouts both ways');
    -- Both on a workout the reader can still see: Dara's own, and Eli's.
    perform assert_true(value_as(dara, format('select count(*) from session_comments where user_id = %L', gus))::int = 0,
        'the blocked lifter''s comments are still shown to the blocker');
    perform assert_true(value_as(gus, format('select count(*) from session_comments where user_id = %L', dara))::int = 0,
        'the blocker''s comments are still shown to the blocked lifter');
    perform assert_true(value_as(eli, format('select count(*) from session_comments where user_id in (%L, %L)', dara, gus))::int = 3,
        'a block between two lifters hid their comments from a third');
    perform assert_true(value_as(dara, format('select count(*) from session_likes where user_id = %L', gus))::int = 0,
        'the blocked lifter''s reaction is still shown to the blocker');
    perform assert_true(value_as(dara, format('select count(*) from my_inbox() where actor_id = %L', gus))::int = 0,
        'the blocked lifter still reaches the blocker''s inbox');
    perform assert_true(value_as(gus, 'select count(*) from blocks')::int = 0,
        'the blocked lifter can see who blocked them');
    r := refusal(gus, format('insert into friendships (requester_id, addressee_id) values (%L, %L)', gus, dara));
    perform assert_true(r = 'P0001: You can’t send an ally request to this Ironbound.',
        format('the blocked lifter can send the blocker an ally request (%s)', r));
    r := refusal(dara, format('insert into friendships (requester_id, addressee_id) values (%L, %L)', dara, gus));
    perform assert_true(r = 'P0001: You can’t send an ally request to this Ironbound.',
        format('the blocker can send the blocked lifter an ally request (%s)', r));

    -- ------------------------------------------------ friend request rate
    insert into friend_request_log (requester_id, sent_at)
    select ivo, now() - interval '1 hour' from generate_series(1, 19);
    perform must_run(ivo, format('insert into friendships (requester_id, addressee_id) values (%L, %L)', ivo, hale),
        'the 20th ally request of the day is refused');
    r := refusal(ivo, format('insert into friendships (requester_id, addressee_id) values (%L, %L)', ivo, eli));
    perform assert_true(r = 'P0001: Too many ally requests today — try again tomorrow.',
        format('the 21st ally request of the day is not refused (%s)', r));

    -- ------------------------------------------------ inbox
    -- Fenn is private, so Dara cannot read the profile; the request still
    -- has to say who is asking.
    perform must_run(fenn, format('insert into friendships (requester_id, addressee_id) values (%L, %L)', fenn, dara),
        'a stranger cannot send an ally request');
    perform assert_true(value_as(dara, format('select count(*) from profiles where id = %L', fenn))::int = 0,
        'fixture: the requester''s private profile is readable');
    perform assert_true(value_as(dara, format('select actor_name from my_inbox() where kind = ''request'' and actor_id = %L', fenn)) = 'Fenn',
        'an ally request in the inbox does not name the requester');
    perform assert_true(value_as(dara, 'select count(*) from my_inbox() where kind = ''comment''')::int = 2
            and value_as(dara, format('select count(*) from my_inbox() where kind = ''reaction'' and actor_id = %L and reaction = ''flame''', hale))::int = 1
            and value_as(dara, format('select count(*) from my_inbox() where kind = ''reaction'' and actor_id = %L and reaction = ''flame''', eli))::int = 1,
        'the inbox is missing a comment or reaction on the caller''s workout');
    -- Only the caller's items: nothing about anyone else's workouts or requests.
    perform assert_true(value_as(dara, format('select count(*) from my_inbox() where comment_id = %L', c_hale_eli))::int = 0
            and value_as(dara, format(
                'select count(*) from my_inbox() i where i.session_id is not null '
                'and not exists (select 1 from sessions s where s.id = i.session_id and s.user_id = %L)', dara))::int = 0
            and value_as(dara, format('select count(*) from my_inbox() where kind = ''request'' and actor_id <> %L', fenn))::int = 0,
        'my_inbox() returns another lifter''s comments, reactions or requests');
    -- Accepting stamps the server's clock, whatever the client sends.
    perform must_run(fenn, format('insert into friendships (requester_id, addressee_id) values (%L, %L)', fenn, eli),
        'a second ally request is refused');
    perform assert_true(refused_as(eli, format(
        'update friendships set accepted = true, requester_id = %L where requester_id = %L and addressee_id = %L',
        gus, fenn, eli), array['P0001']), 'accepting a request can rewrite its requester');
    perform assert_true(refused_as(eli, format(
        'update friendships set accepted = true, addressee_id = %L where requester_id = %L and addressee_id = %L',
        gus, fenn, eli), array['P0001']), 'accepting a request can rewrite its addressee');
    perform must_run(eli, format('update friendships set accepted = true, accepted_at = ''2000-01-01'' where requester_id = %L and addressee_id = %L', fenn, eli),
        'the addressee cannot accept');
    perform assert_true((select accepted_at from friendships where requester_id = fenn and addressee_id = eli) > now() - interval '1 minute',
        'accepted_at is not the server''s clock when a request is accepted');
    perform assert_true(value_as(fenn, format('select count(*) from my_inbox() where kind = ''accepted'' and actor_id = %L', eli))::int = 1,
        'an accepted request does not reach the requester''s inbox');
    perform assert_true(value_as(dara, 'select count(*) from friendships where accepted_at is null and accepted')::int = 0,
        'an accepted friendship has no accepted_at');
    -- Seen is the server's clock and the lifter's own.
    perform must_run(dara, 'select mark_inbox_seen()', 'mark_inbox_seen() is refused');
    perform assert_true((select seen_at from inbox_seen where user_id = dara) > now() - interval '1 minute',
        'mark_inbox_seen() did not record the server time');
    perform assert_true(refused_as(dara, format('insert into inbox_seen (user_id, seen_at) values (%L, ''2999-01-01'')', eli), array['42501'])
            and refused_as(dara, format('update inbox_seen set seen_at = ''2999-01-01'' where user_id = %L', dara), array['42501']),
        'inbox_seen is directly writable: the unread count can be forged');
    perform assert_true(value_as(eli, format('select count(*) from inbox_seen where user_id = %L', dara))::int = 0,
        'another lifter can read when someone last opened their inbox');

    -- Mixed metrics remain distinct in the public contract. The legacy wire name
    -- hardest_grade is retained, but now means the latest non-blank grade.
    update sessions set duration_override_sec=777 where id=w_pub;
    insert into session_sets
        (session_id,exercise_name,exercise_position,set_index,metric,reps,weight_kg,duration_sec,distance_m,grade,done)
    values
        (w_pub,'Squat',0,0,'REPS',5,100,null,null,null,true),
        (w_pub,'Weighted Plank',1,0,'HOLD',0,10,60,null,null,true),
        (w_pub,'Run',2,0,'DISTANCE_TIME',1,0,1200,5000,null,true),
        (w_pub,'Boulder',3,0,'ATTEMPTS_GRADE',3,null,null,null,'V4',true),
        (w_pub,'Boulder',3,1,'ATTEMPTS_GRADE',2,null,null,null,'V5',true)
    on conflict(session_id,exercise_name,set_index) do update set
        exercise_position=excluded.exercise_position,metric=excluded.metric,reps=excluded.reps,
        weight_kg=excluded.weight_kg,duration_sec=excluded.duration_sec,distance_m=excluded.distance_m,
        grade=excluded.grade,done=excluded.done;
    select string_agg(c, ', ') into missing
    from unnest(array['session_id', 'user_id', 'display_name', 'current_title_id', 'level', 'label', 'title',
                      'note', 'completed_at', 'started_at', 'xp_awarded', 'strength_score', 'sets_done',
                      'reps_done', 'held_seconds', 'like_count', 'liked_by_me', 'top_movements', 'best_set',
                      'distance_m', 'hardest_grade', 'movement_count', 'duration_sec',
                      'comment_count', 'reactions', 'my_reaction', 'edited_at', 'current_crest_id', 'feed_card',
                      'attempts_done']) c
    where not exists (select 1 from information_schema.columns ic
                      where ic.table_schema = 'public' and ic.table_name = 'public_feed' and ic.column_name = c);
    perform assert_true(missing is null, format('public_feed lost column(s) the app reads: %s', missing));
    perform assert_true((select array_agg(column_name::text order by ordinal_position) from information_schema.columns
                         where table_schema='public' and table_name='public_feed') = array[
        'session_id','user_id','display_name','current_title_id','level','label','title','note','completed_at','started_at',
        'xp_awarded','strength_score','sets_done','reps_done','held_seconds','like_count','liked_by_me','top_movements',
        'best_set','distance_m','hardest_grade','movement_count','duration_sec','comment_count','reactions','my_reaction',
        'edited_at','current_crest_id','feed_card','attempts_done'], 'public_feed column order changed');
    perform assert_true(value_as(eli,format('select concat_ws(''|'',reps_done,held_seconds,attempts_done,coalesce(best_set,''''),distance_m,hardest_grade,duration_sec) from public_feed where session_id=%L',w_pub)) = '5|60|5|5 x 100.0 kg|5000.00|V5|777',
        'public_feed conflates reps, attempts, hold/activity time, grade, distance or explicit duration');
    perform assert_true(refused_as(dara,format('update session_sets set metric=''PACE'' where session_id=%L',w_pub),array['23514']),
        'session_sets accepts a metric outside the client enum');
    r := value_as(eli, format(
        'select concat_ws(''|'', like_count, liked_by_me, my_reaction, reactions::text, comment_count) '
        'from public_feed where session_id = %L', w_pub));
    perform assert_true(r = '2|t|flame|{"iron": 1, "flame": 1}|2',
        format('public_feed counts, reactions or my_reaction are wrong for the reader: %s', r));
    perform assert_true(value_as(eli, format('select reactions::text from public_feed where session_id = %L', w_fr)) = '{}',
        'public_feed.reactions is not {} for a workout with no reactions');

    -- ------------------------------------------------ reports
    perform must_run(fenn, format(
        'insert into reports (reporter_id, target_user_id, comment_id, reason, note) values (%L, %L, %L, ''abuse'', ''rude'')',
        fenn, hale, c_hale_pub), 'a lifter cannot report a comment');
    perform assert_true(
        (select excerpt = 'hale on pub' and status = 'open' from reports where reporter_id = fenn and comment_id = c_hale_pub),
        'a report does not keep the comment body as evidence');
    perform must_run(fenn, format(
        'insert into reports (reporter_id, target_user_id, session_id, reason) values (%L, %L, %L, ''cheating'')',
        fenn, dara, w_pub), 'a lifter cannot report a workout');
    perform assert_true(
        (select excerpt from reports where reporter_id = fenn and session_id = w_pub) = 'Open day · felt strong',
        'a report does not keep the workout title and note as evidence');
    perform assert_true(
        refused_as(fenn, 'select count(*) from reports', array['42501'])
            and refused_as(fenn, 'update reports set status = ''dismissed''', array['42501'])
            and refused_as(fenn, 'delete from reports', array['42501']),
        'a client can read, edit or delete reports');
    perform assert_true(
        refused_as(fenn, format('insert into reports (reporter_id, target_user_id, reason) values (%L, %L, ''spam'')', fenn, fenn), array['23514']),
        'a lifter can report themselves');
    perform assert_true(
        refused_as(fenn, format('insert into reports (reporter_id, target_user_id, reason) values (%L, %L, ''spam'')', eli, hale), array['42501']),
        'a report can be filed under another lifter''s id');
    perform assert_true(
        refused_as(fenn, format('insert into reports (reporter_id, target_user_id, reason, status) values (%L, %L, ''spam'', ''dismissed'')', fenn, hale), array['42501']),
        'a reporter can set the status of their own report');
    perform assert_true(
        refused_as(fenn, format('insert into reports (reporter_id, target_user_id, reason, note) values (%L, %L, ''spam'', repeat(''n'', 281))', fenn, hale), array['23514'])
            and refused_as(fenn, format('insert into reports (reporter_id, target_user_id, reason) values (%L, %L, ''bored'')', fenn, hale), array['23514']),
        'reports accepts an unbounded note or an unknown reason');
    insert into reports (reporter_id, target_user_id, reason)
    select ivo, fenn, 'spam' from generate_series(1, 19);
    perform must_run(ivo, format('insert into reports (reporter_id, target_user_id, reason) values (%L, %L, ''spam'')', ivo, fenn),
        'the 20th report of the day is refused');
    r := refusal(ivo, format('insert into reports (reporter_id, target_user_id, reason) values (%L, %L, ''spam'')', ivo, fenn));
    perform assert_true(r = 'P0001: Too many reports today — try again tomorrow.',
        format('the 21st report of the day is not refused (%s)', r));

    -- ------------------------------------------------ comment rate limits
    for i in 1..10 loop
        perform must_run(ivo, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''c%s'')', w_ivo, ivo, i),
            format('comment %s of the minute is refused', i));
    end loop;
    r := refusal(ivo, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''eleven'')', w_ivo, ivo));
    perform assert_true(r = 'P0001: Too many remarks — wait a minute.',
        format('the 11th comment in a minute is not refused (%s)', r));
    -- Move those out of the minute and fill the day to 199. Replica mode
    -- skips the trigger, which would otherwise stamp now() on every row.
    update session_comments set created_at = now() - interval '2 hour' where user_id = ivo;
    perform set_config('session_replication_role', 'replica', true);
    insert into session_comments (session_id, user_id, author_name, body, created_at)
    select w_ivo, ivo, 'Ivo', 'fill ' || g, now() - interval '2 hour' from generate_series(1, 189) g;
    perform set_config('session_replication_role', 'origin', true);
    perform must_run(ivo, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''two hundred'')', w_ivo, ivo),
        'the 200th comment of the day is refused');
    r := refusal(ivo, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''too many'')', w_ivo, ivo));
    perform assert_true(r = 'P0001: Daily remark limit reached — try again tomorrow.',
        format('the 201st comment of the day is not refused (%s)', r));
    -- Ivo's workout now holds 200: the thread is full for everyone.
    r := refusal(hale, format('insert into session_comments (session_id, user_id, body) values (%L, %L, ''late'')', w_ivo, hale));
    perform assert_true(r = 'P0001: This trial has reached its remark limit.',
        format('the 201st comment on one workout is not refused (%s)', r));

    -- ------------------------------------------------ comment delete
    -- Fenn can read Hale's comment on Dara's workout but owns neither.
    perform must_run(fenn, format('delete from session_comments where id = %L', c_hale_pub), 'a no-op delete errored');
    perform assert_true(exists (select 1 from session_comments where id = c_hale_pub),
        'a lifter who neither wrote a comment nor owns the workout deleted it');
    perform must_run(dara, format('delete from session_comments where id = %L', c_hale_pub), 'the owner''s delete errored');
    perform assert_true(not exists (select 1 from session_comments where id = c_hale_pub),
        'the workout owner cannot delete a comment on their own workout');
    perform assert_true((select excerpt from reports where reporter_id = fenn and target_user_id = hale and reason = 'abuse') = 'hale on pub',
        'deleting a reported comment deleted the evidence');
    perform assert_true(
        refused_as(hale, format('update session_comments set body = ''edited'' where id = %L', c_hale_eli), array['42501']),
        'a comment can be edited after it was posted');

    perform set_config('probe.uid', '', true);
end $$;

-- ------------------------------------------------------------------ sign-up
-- The profile is made by the trigger on auth.users, never by the client: with
-- email confirmation ON there is no session at sign-up, so a client insert
-- would run as anon.
do $$
declare
    -- Sign-up identities, all removed at the end of this block.
    u1 uuid := 'a5500000-0000-4000-8000-000000000051';
    u2 uuid := 'a5500000-0000-4000-8000-000000000052';
    u3 uuid := 'a5500000-0000-4000-8000-000000000053';
    u4 uuid := 'a5500000-0000-4000-8000-000000000054';
    u5 uuid := 'a5500000-0000-4000-8000-000000000055';
    u6 uuid := 'a5500000-0000-4000-8000-000000000056';
    u7 uuid := 'a5500000-0000-4000-8000-000000000057';
    u8 uuid := 'a5500000-0000-4000-8000-000000000058';
    u9 uuid := 'a5500000-0000-4000-8000-000000000059';
    ux uuid := 'a5500000-0000-4000-8000-00000000005a';
    neutral constant text := '^Ironbound[0-9]{4}$';
    r text;
    ok boolean;
    n int;
    g int;
begin
    -- Idempotent re-runs: earlier runs' identities and any neutral handles they
    -- left behind must not collide with what is checked here.
    delete from auth.users where id::text like 'a5500000-0000-4000-8000-00000000005_';
    delete from auth.users where id::text like 'a5500000-0000-4000-9000-%';
    delete from profiles where display_name ~ neutral;

    -- ------------------------------------------------ the chosen name
    r := sign_up(u1, '{"display_name": "  Kestrel  "}');
    perform assert_true(r = 'Kestrel',
        format('sign-up did not create the profile with the trimmed display_name metadata (got %s)', r));
    perform assert_true((select count(*) from profiles where id = u1) = 1, 'sign-up made more than one profile');

    -- Exactly at the bounds, both ends.
    r := sign_up(u2, '{"display_name": "Ab"}');
    perform assert_true(r = 'Ab', format('a 2-character display_name was not used (got %s)', r));
    delete from auth.users where id = u2;
    r := sign_up(u2, jsonb_build_object('display_name', repeat('y', 24)));
    perform assert_true(r = repeat('y', 24), format('a 24-character display_name was not used (got %s)', r));
    delete from auth.users where id = u2;

    -- Google-style metadata alongside a chosen name: the chosen name wins.
    r := sign_up(u2, '{"display_name": "Corvid", "full_name": "Real Legal Name", "name": "Real Legal"}');
    perform assert_true(r = 'Corvid', format('display_name was ignored when full_name was present (got %s)', r));

    -- ------------------------------------------------ taken or out of bounds
    -- Taken in any case: the sign-up must SUCCEED with a neutral handle.
    r := sign_up(u3, '{"display_name": "KESTREL"}');
    perform assert_true(r ~ neutral, format('a taken name (other case) did not fall back to a neutral handle (got %s)', r));
    r := sign_up(u4, '{"display_name": "kestrel"}');
    perform assert_true(r ~ neutral, format('a taken name (lower case) did not fall back to a neutral handle (got %s)', r));
    r := sign_up(u5, '{"display_name": " Ayla "}');
    perform assert_true(r ~ neutral, format('a name taken by an existing lifter did not fall back (got %s)', r));
    perform assert_true((select display_name from profiles where id = u1) = 'Kestrel',
        'a taken name took the name from the lifter who owned it');
    delete from auth.users where id in (u3, u4, u5);

    foreach r in array array['A', repeat('x', 25), '   ', ''] loop
        ok := sign_up(u6, jsonb_build_object('display_name', r)) ~ neutral;
        delete from auth.users where id = u6;
        perform assert_true(ok, format('an out-of-bounds display_name (%s characters) did not fall back to a neutral handle', char_length(r)));
    end loop;

    -- ------------------------------------------------ never a legal name
    -- Google supplies full_name / name (and often email). None of it may become
    -- a public handle.
    r := sign_up(u6, '{"full_name": "Jane Q Public", "name": "Jane Public", "email": "jane@m.test", "avatar_url": "x"}');
    perform assert_true(r ~ neutral, format('Google metadata (full_name/name only) did not yield a neutral handle (got %s)', r));
    delete from auth.users where id = u6;
    r := sign_up(u6, null);
    perform assert_true(r ~ neutral, format('sign-up without any metadata did not yield a neutral handle (got %s)', r));
    delete from auth.users where id = u6;
    r := sign_up(u6, '{}');
    perform assert_true(r ~ neutral, format('sign-up with empty metadata did not yield a neutral handle (got %s)', r));
    delete from auth.users where id = u6;

    -- ------------------------------------------------ neutral handle collisions
    -- All but one of the 10000 handles are taken (rows written directly: the
    -- replica role skips the trigger, and is switched back before anything is
    -- deleted, or the cascades would be skipped too). The probe must walk past
    -- every collision to the single free one, wherever it starts.
    delete from auth.users where id in (u1, u2);
    perform set_config('session_replication_role', 'replica', true);
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
    select '00000000-0000-0000-0000-000000000000', ('a5500000-0000-4000-9000-' || lpad(to_hex(x), 12, '0'))::uuid,
           'authenticated', 'authenticated', 'fill' || x || '@m.test', '', now(), now()
    from generate_series(0, 9998) x;
    insert into profiles (id, display_name)
    select ('a5500000-0000-4000-9000-' || lpad(to_hex(x), 12, '0'))::uuid, 'Ironbound' || lpad(x::text, 4, '0')
    from generate_series(0, 9998) x;
    perform set_config('session_replication_role', 'origin', true);
    for g in 1..3 loop
        r := sign_up(u7, '{}');
        perform assert_true(r = 'Ironbound9999', format('the neutral handle probe did not find the one free handle (got %s)', r));
        delete from auth.users where id = u7;
    end loop;
    -- Every neutral handle taken: sign-up itself must still succeed.
    perform set_config('session_replication_role', 'replica', true);
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
    values ('00000000-0000-0000-0000-000000000000', u8, 'authenticated', 'authenticated', 'last@m.test', '', now(), now());
    insert into profiles (id, display_name) values (u8, 'Ironbound9999');
    perform set_config('session_replication_role', 'origin', true);
    r := sign_up(u7, '{}');
    perform assert_true(r is null and exists (select 1 from auth.users where id = u7),
        'sign-up failed, or invented a handle, when every neutral handle was taken');
    delete from auth.users where id in (u7, u8);
    delete from auth.users where id::text like 'a5500000-0000-4000-9000-%';
    perform assert_true(not exists (select 1 from profiles where display_name ~ neutral),
        'the neutral-handle fixtures were not cleaned up');

    -- ------------------------------------------------ display_name_available
    perform assert_true(
        has_function_privilege('anon', 'public.display_name_available(text)', 'execute')
            and has_function_privilege('authenticated', 'public.display_name_available(text)', 'execute')
            and not has_function_privilege('public', 'public.display_name_available(text)', 'execute'),
        'display_name_available() is not callable by anon and authenticated only: the app asks before sign-up');
    r := sign_up(u1, '{"display_name": "Kestrel"}');
    set local role anon;
    perform assert_true(display_name_available('Nobody Yet') is true, 'a free name reads as taken');
    perform assert_true(display_name_available('Kestrel') is false, 'a taken name reads as free');
    perform assert_true(display_name_available('kESTREL') is false, 'a taken name (other case) reads as free');
    perform assert_true(display_name_available('  Kestrel  ') is false, 'a taken name (padded) reads as free');
    perform assert_true(display_name_available('Ab') is true and display_name_available(repeat('z', 24)) is true,
        'a name exactly at the bounds reads as unavailable');
    perform assert_true(
        display_name_available('A') is false
            and display_name_available(repeat('z', 25)) is false
            and display_name_available('   ') is false
            and display_name_available('') is false
            and display_name_available(null) is false,
        'an out-of-bounds name reads as available');
    reset role;
    perform set_config('probe.uid', u1::text, true);
    set local role authenticated;
    perform assert_true(display_name_available('Nobody Yet') is true and display_name_available('Kestrel') is false,
        'display_name_available() answers wrongly for a signed-in lifter');
    reset role;
    perform set_config('probe.uid', '', true);

    -- ------------------------------------------------ clients never insert profiles
    delete from profiles where id = u1;   -- a lifter with no profile: the case a client insert used to serve
    perform assert_true(
        not exists (select 1 from pg_policies where schemaname = 'public' and tablename = 'profiles' and cmd = 'INSERT'),
        'profiles still has an insert policy');
    perform assert_true(
        not has_table_privilege('anon', 'public.profiles', 'insert')
            and not has_table_privilege('authenticated', 'public.profiles', 'insert')
            and not has_column_privilege('authenticated', 'public.profiles', 'display_name', 'insert')
            and not has_column_privilege('anon', 'public.profiles', 'display_name', 'insert'),
        'a client role still holds INSERT on profiles');
    perform assert_true(
        refused_as(u1, format('insert into profiles (id, display_name) values (%L, ''Sneaky'')', u1), array['42501']),
        'an authenticated client can insert its own profile');
    perform assert_true(
        refused_as_anon(format('insert into profiles (id, display_name) values (%L, ''Sneaky'')', u1), array['42501']),
        'the anon key can insert a profile: sign-up with email confirmation on would need this, and so could anyone');
    delete from auth.users where id = u1;

    -- ------------------------------------------------ the trigger function
    perform assert_true(
        not has_function_privilege('public', 'public.handle_new_user()', 'execute')
            and not has_function_privilege('anon', 'public.handle_new_user()', 'execute')
            and not has_function_privilege('authenticated', 'public.handle_new_user()', 'execute'),
        'handle_new_user() is executable by a client role');
    perform assert_true(
        refused_as(u9, 'select public.handle_new_user()', array['42501']),
        'a signed-in lifter can call handle_new_user()');
    perform assert_true(
        (select prosecdef from pg_proc where oid = 'public.handle_new_user()'::regprocedure)
            and exists (select 1 from pg_proc p, unnest(p.proconfig) c
                        where p.oid = 'public.handle_new_user()'::regprocedure and c like 'search_path=%'),
        'handle_new_user() is not SECURITY DEFINER with a pinned search_path');

    -- Nothing this block made survives it.
    perform assert_true(not exists (select 1 from auth.users where id::text like 'a5500000-0000-4000-8000-00000000005_'),
        'the sign-up fixtures were not cleaned up');
end $$;

-- ------------------------------------------------------------ strength boards
-- Lifters of their own again, so no earlier block, mute or friendship can mask a
-- lift_marks leak. Kit is the reader; Lux is an accepted ally; Moe only asked;
-- Nia is an ally Kit later blocked; Oz is an ally who blocked Kit; Pax is a
-- PUBLIC stranger (a public profile must still not open the strength board).
delete from auth.users where id::text like 'a5500000-0000-4000-8000-00000000006_';
insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
select '00000000-0000-0000-0000-000000000000', ('a5500000-0000-4000-8000-0000000000' || n)::uuid,
       'authenticated', 'authenticated', 'lift' || n || '@m.test', '', now(), now()
from unnest(array['61','62','63','64','65','66']) n;
insert into profiles (id, display_name, visibility) values
    ('a5500000-0000-4000-8000-000000000061','Kit','public'),
    ('a5500000-0000-4000-8000-000000000062','Lux','public'),
    ('a5500000-0000-4000-8000-000000000063','Moe','public'),
    ('a5500000-0000-4000-8000-000000000064','Nia','public'),
    ('a5500000-0000-4000-8000-000000000065','Oz','public'),
    ('a5500000-0000-4000-8000-000000000066','Pax','public')
on conflict (id) do update set display_name = excluded.display_name, visibility = excluded.visibility;
-- A block deletes the friendship and friendships_before_insert refuses an
-- allied pair across a block, so the "accepted ally, then blocked" rows are
-- written with triggers off (psql autocommits, so a transaction-local setting
-- would already be gone by the insert), the way a block landing after an accept leaves them.
insert into blocks (blocker_id, blocked_id) values
    ('a5500000-0000-4000-8000-000000000061','a5500000-0000-4000-8000-000000000064'),
    ('a5500000-0000-4000-8000-000000000065','a5500000-0000-4000-8000-000000000061');
set session_replication_role = replica;
insert into friendships (requester_id, addressee_id, accepted) values
    ('a5500000-0000-4000-8000-000000000061','a5500000-0000-4000-8000-000000000062', true),
    ('a5500000-0000-4000-8000-000000000063','a5500000-0000-4000-8000-000000000061', false),
    ('a5500000-0000-4000-8000-000000000061','a5500000-0000-4000-8000-000000000064', true),
    ('a5500000-0000-4000-8000-000000000065','a5500000-0000-4000-8000-000000000061', true);
set session_replication_role = origin;
insert into sessions (id, user_id, local_id, label, started_at, completed_at)
values ('a5566666-0000-4000-8000-000000000001','a5500000-0000-4000-8000-000000000061',1,'Pull',
        now() - interval '2 hour', now() - interval '1 hour');

do $$
declare
    kit uuid := 'a5500000-0000-4000-8000-000000000061';
    lux uuid := 'a5500000-0000-4000-8000-000000000062';
    moe uuid := 'a5500000-0000-4000-8000-000000000063';
    nia uuid := 'a5500000-0000-4000-8000-000000000064';
    oz  uuid := 'a5500000-0000-4000-8000-000000000065';
    pax uuid := 'a5500000-0000-4000-8000-000000000066';
    n int;
    r text;
    t timestamptz;
begin
    -- 20: the beacon of this schema level, and the new column.
    perform assert_true(
        exists (select 1 from information_schema.columns
                where table_schema = 'public' and table_name = 'session_sets' and column_name = 'exercise_position'
                  and is_nullable = 'YES'),
        'session_sets.exercise_position is missing or NOT NULL: the ally workout view cannot order exercises, or 1.4 clients cannot insert sets');
    perform assert_true(
        to_regclass('public.lift_marks') is not null and to_regclass('public.lift_board') is not null
            and to_regproc('public.is_ally') is not null,
        'lift_marks, lift_board or is_ally() is missing: the baseline did not apply completely');
    perform assert_true(
        (select rowsecurity from pg_tables where schemaname = 'public' and tablename = 'lift_marks'),
        'lift_marks has RLS disabled: every lifter''s tiers are readable by anyone');

    -- A 1.4-shaped set insert (no exercise_position) must still work, and the
    -- new column is bounded like the other client-sent numbers.
    perform must_run(kit,
        'insert into session_sets (session_id, exercise_name, set_index, reps, done) values (''a5566666-0000-4000-8000-000000000001'', ''Pull-up'', 0, 5, true)',
        'a 1.4 client set insert without exercise_position is refused: every old app would fail to sync');
    perform must_run(kit,
        'insert into session_sets (session_id, exercise_name, set_index, reps, done, exercise_position) values (''a5566666-0000-4000-8000-000000000001'', ''Dip'', 0, 5, true, 1)',
        'a set insert carrying exercise_position is refused');
    perform assert_true(
        refused_as(kit,
            'insert into session_sets (session_id, exercise_name, set_index, reps, exercise_position) values (''a5566666-0000-4000-8000-000000000001'', ''Dip'', 1, 5, -1)',
            array['23514']),
        'session_sets.exercise_position accepts a negative position');

    -- Amending a sealed workout: the owner stamps edited_at and deletes the set
    -- rows the device no longer has; nobody else can remove them.
    perform must_run(kit,
        'update sessions set edited_at = now() where id = ''a5566666-0000-4000-8000-000000000001''',
        'the owner cannot stamp their own workout amended');
    perform must_run(lux,
        'delete from session_sets where session_id = ''a5566666-0000-4000-8000-000000000001'' and exercise_name = ''Dip''',
        'a delete another lifter is not entitled to errored instead of matching nothing');
    perform assert_true(
        (select count(*) from session_sets
         where session_id = 'a5566666-0000-4000-8000-000000000001' and exercise_name = 'Dip') = 1,
        'another lifter deleted a set row from someone else''s workout');
    perform must_run(kit,
        'delete from session_sets where session_id = ''a5566666-0000-4000-8000-000000000001'' and exercise_name = ''Dip''',
        'the owner cannot delete a stale set row from their own workout');
    perform assert_true(
        (select count(*) from session_sets
         where session_id = 'a5566666-0000-4000-8000-000000000001' and exercise_name = 'Dip') = 0,
        'the owner''s delete of a stale set row left it in place');

    -- The lifters write their own marks (this is also the write path the app uses).
    perform must_run(kit, format(
        'insert into lift_marks (user_id, lift, step, recent_step, recent_at) values (%L, ''pull_up'', 6, 6, now())', kit),
        'a lifter cannot write their own lift mark');
    perform must_run(lux, format(
        'insert into lift_marks (user_id, lift, step, recent_step, recent_at) values (%L, ''pull_up'', 7, 7, now() - interval ''1 day''), (%L, ''bench'', 5, 5, now() - interval ''8 days''), (%L, ''squat'', 3, null, null)',
        lux, lux, lux),
        'an ally cannot write their own lift marks');
    insert into lift_marks (user_id, lift, step) values (moe, 'dip', 4), (nia, 'dip', 4), (oz, 'dip', 4), (pax, 'dip', 4);

    -- Reads. Each zero is paired with the ally's positive read below, so a
    -- table that simply reads empty for everyone cannot pass.
    perform set_config('probe.uid', kit::text, true);
    set local role authenticated;
    select count(*) into n from lift_marks where user_id = lux;
    perform assert_true(n = 3, format('an accepted ally''s lift marks are hidden from their ally (saw %s of 3): the board would always read empty', n));
    select count(*) into n from lift_marks where user_id = kit;
    perform assert_true(n = 1, 'a lifter cannot read their own lift marks');
    select count(*) into n from lift_marks where user_id = pax;
    perform assert_true(n = 0, 'a stranger with a PUBLIC profile can read my lift marks: the strength board is not allies-only');
    select count(*) into n from lift_marks where user_id = moe;
    perform assert_true(n = 0, 'a PENDING ally request already opens the requester''s lift marks');
    select count(*) into n from lift_marks where user_id = nia;
    perform assert_true(n = 0, 'a lifter I blocked can still read and be read through lift_marks (block ignored)');
    select count(*) into n from lift_marks where user_id = oz;
    perform assert_true(n = 0, 'a lifter who blocked me still shows on my strength board (block ignored the other way)');
    select count(*) into n from lift_board where user_id in (lux, kit);
    perform assert_true(n = 4, format('lift_board misses the reader or their ally (saw %s of 4)', n));
    select count(*) into n from lift_board where user_id in (pax, moe, nia, oz);
    perform assert_true(n = 0, 'lift_board shows a stranger, a pending requester or a blocked lifter: the view is not security_invoker over lift_marks');
    reset role;

    -- The other side of each block and the stranger's view of me.
    perform set_config('probe.uid', nia::text, true);
    set local role authenticated;
    select count(*) into n from lift_marks where user_id = kit;
    perform assert_true(n = 0, 'a lifter blocked by me can still read MY lift marks (block ignored)');
    reset role;
    perform set_config('probe.uid', pax::text, true);
    set local role authenticated;
    select count(*) into n from lift_marks where user_id in (kit, lux);
    perform assert_true(n = 0, 'a public stranger reads an ally group''s lift marks');
    reset role;
    perform set_config('probe.uid', lux::text, true);
    set local role authenticated;
    select count(*) into n from lift_marks where user_id = kit;
    perform assert_true(n = 1, 'an accepted ally cannot read the requester''s marks: is_ally() must hold in both directions of a friendship');
    reset role;

    -- recent window: Lux's bench set is 8 days old, pull-up 1 day.
    perform set_config('probe.uid', kit::text, true);
    set local role authenticated;
    select recent_step::text into r from lift_board where user_id = lux and lift = 'bench';
    perform assert_true(r is null, format('lift_board.recent_step still reads %s for a set 8 days old: the 7-day window is not applied', r));
    select recent_step::text into r from lift_board where user_id = lux and lift = 'pull_up';
    perform assert_true(r = '7', format('lift_board.recent_step hides a set from yesterday (read %s)', coalesce(r, 'null')));
    select step::text into r from lift_board where user_id = lux and lift = 'bench';
    perform assert_true(r = '5', 'lift_board dropped the row when its recent set aged out: the overall step must stay');
    reset role;

    perform assert_true(has_column_privilege('authenticated', 'public.lift_marks', 'recent_steps', 'UPDATE'),
        'authenticated cannot update rolling tier history');
    perform assert_true(has_column_privilege('authenticated', 'public.lift_marks', 'recent_steps', 'SELECT')
        and has_table_privilege('authenticated', 'public.lift_board', 'SELECT'),
        'authenticated cannot read rolling history through the security-invoker view');
    perform assert_true(not has_function_privilege('anon', 'public.push_lift_marks(uuid,jsonb)', 'EXECUTE'),
        'anonymous callers can invoke the rolling lift RPC');
    perform assert_true(not has_function_privilege('anon', 'public.lift_mark_caller()', 'EXECUTE'),
        'anonymous callers can invoke the rolling lift identity helper');
    perform assert_true(refused_as(kit, format(
        'select public.push_lift_marks(%L::uuid, ''[]''::jsonb)', lux), array['42501']),
        'the rolling lift RPC accepted a different captured account');
    perform assert_true(refused_as(kit,
        'select public.push_lift_marks(null::uuid, ''[]''::jsonb)', array['42501']),
        'the rolling lift RPC accepted a missing captured account');
    -- A higher tier has expired, but a newer lower tier remains visible to allies.
    perform must_run(lux, format(
        'select public.push_lift_marks(%L::uuid, jsonb_build_array(jsonb_build_object(''lift'', ''pull_up'', ''step'', 7, ''recent_step'', 7, ''recent_at'', now() - interval ''8 days'', ''recent_steps'', %L::bigint[])))',
        lux, array[0,0,0,0,0,(extract(epoch from now() - interval '1 day') * 1000)::bigint,0,(extract(epoch from now() - interval '8 days') * 1000)::bigint,0,0,0]),
        'a lifter cannot upload rolling tier history');
    perform set_config('probe.uid', kit::text, true);
    set local role authenticated;
    select recent_step::text into r from lift_board where user_id = lux and lift = 'pull_up';
    perform assert_true(r = '5', format('the unexpired lower tier disappeared: %s', coalesce(r, 'null')));
    select step::text into r from lift_board where user_id = lux and lift = 'pull_up';
    perform assert_true(r = '7', 'rolling tier history changed the all-time mark');
    reset role;
    perform must_run(lux, format(
        'update lift_marks set step = 7, recent_step = 6, recent_at = now() where user_id = %L and lift = ''pull_up''', lux),
        'a legacy client cannot update its mark');
    perform assert_true((select recent_steps is null from lift_marks where user_id = lux and lift = 'pull_up'),
        'a legacy update retained stale tier history');
    perform set_config('probe.uid', kit::text, true);
    set local role authenticated;
    select recent_step::text into r from lift_board where user_id = lux and lift = 'pull_up';
    perform assert_true(r = '6', 'the board did not fall back to the legacy mark');
    reset role;

    -- Writes across lifters and out of range.
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step) values (%L, ''ohp'', 3)', lux), array['42501']),
        'a lifter can write a mark under another lifter''s id');
    perform assert_true(
        refused_as(kit, format('update lift_marks set user_id = %L where user_id = %L and lift = ''pull_up''', lux, kit), array['42501']),
        'a lifter can re-home their mark onto another lifter''s id (update with-check missing)');
    perform must_run(kit, format('update lift_marks set step = 10 where user_id = %L', lux), 'update of another lifter''s mark errored instead of matching nothing');
    perform must_run(kit, format('delete from lift_marks where user_id = %L', lux), 'delete of another lifter''s marks errored instead of matching nothing');
    perform assert_true(
        (select count(*) from lift_marks where user_id = lux) = 3 and (select max(step) from lift_marks where user_id = lux) = 7,
        'a lifter can update or delete another lifter''s lift marks');
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step) values (%L, ''curl'', 3)', kit), array['23514']),
        'lift_marks accepts an unknown lift');
    perform must_run(kit, format(
        'insert into lift_marks (user_id, lift, step, recent_step, recent_at) values '
        '(%L, ''one_arm_pull'', 3, 3, now()), (%L, ''muscle_up'', 1, null, null), (%L, ''push_up'', 6, 6, now()), '
        '(%L, ''hspu'', 2, null, null), (%L, ''front_lever'', 5, 5, now()), (%L, ''back_lever'', 4, null, null), '
        '(%L, ''planche'', 6, null, null), (%L, ''handstand'', 4, null, null), (%L, ''l_sit'', 2, null, null), '
        '(%L, ''human_flag'', 3, null, null), (%L, ''pistol'', 5, 5, now())',
        kit, kit, kit, kit, kit, kit, kit, kit, kit, kit, kit),
        'a ladder board wire is refused by the lift check: the schema-21 boards cannot sync');
    perform assert_true(
        (select count(*) from lift_marks where user_id = kit and lift in ('one_arm_pull','muscle_up','push_up','hspu','front_lever','back_lever','planche','handstand','l_sit','human_flag','pistol')) = 11,
        'not every ladder board wire landed');
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step) values (%L, ''front_lever_2'', 3)', kit), array['23514']),
        'lift_marks accepts a near-miss ladder wire');
    delete from lift_marks where user_id = kit and lift <> 'pull_up';
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step) values (%L, ''ohp'', 11)', kit), array['23514']),
        'lift_marks accepts a step above 10: one PATCH tops the board');
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step) values (%L, ''ohp'', -1)', kit), array['23514']),
        'lift_marks accepts a negative step');
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step, recent_step) values (%L, ''ohp'', 3, 11)', kit), array['23514']),
        'lift_marks accepts a recent_step above 10');
    perform assert_true(
        refused_as(kit, format('insert into lift_marks (user_id, lift, step, updated_at) values (%L, ''ohp'', 3, now() + interval ''1 year'')', kit), array['42501']),
        'a lifter can set lift_marks.updated_at from the phone');

    -- updated_at is the server's: age the row, let the lifter update it, and it
    -- must have moved to now().
    update lift_marks set updated_at = now() - interval '30 days' where user_id = kit and lift = 'pull_up';
    perform must_run(kit, format('update lift_marks set step = 7 where user_id = %L and lift = ''pull_up''', kit),
        'a lifter cannot update their own mark');
    select updated_at into t from lift_marks where user_id = kit and lift = 'pull_up';
    perform assert_true(t > now() - interval '1 minute', 'lift_marks.updated_at is not server-set on update: the touch trigger is missing');

    -- is_ally: answers only about the caller, and never to the shipped key.
    perform assert_true(
        not has_function_privilege('anon', 'public.is_ally(uuid)', 'execute')
            and not has_function_privilege('public', 'public.is_ally(uuid)', 'execute'),
        'anon can execute is_ally(): the shipped key can probe the ally graph');
    perform assert_true(
        refused_as_anon(format('select public.is_ally(%L)', lux), array['42501']),
        'the anon key can call is_ally()');
    perform assert_true(
        not has_table_privilege('anon', 'public.lift_marks', 'select')
            and not has_table_privilege('anon', 'public.lift_marks', 'insert')
            and not has_column_privilege('anon', 'public.lift_marks', 'step', 'insert'),
        'anon holds a privilege on lift_marks');
    perform assert_true(
        (select prosecdef from pg_proc where oid = 'public.is_ally(uuid)'::regprocedure)
            and exists (select 1 from pg_proc p, unnest(p.proconfig) c
                        where p.oid = 'public.is_ally(uuid)'::regprocedure and c like 'search_path=%'),
        'is_ally() is not SECURITY DEFINER with a pinned search_path');
    perform set_config('probe.uid', kit::text, true);
    set local role authenticated;
    perform assert_true(public.is_ally(lux) and not public.is_ally(moe) and not public.is_ally(nia)
                            and not public.is_ally(oz) and not public.is_ally(pax),
        'is_ally() is wrong for an ally, a pending request, a blocked lifter or a stranger');
    reset role;

    -- Erased with the account, and only that account.
    perform set_config('probe.uid', lux::text, true);
    set local role authenticated;
    perform delete_my_account();
    reset role;
    perform assert_true(
        not exists (select 1 from lift_marks where user_id = lux),
        'delete_my_account() left lift_marks behind: the erase promise is broken');
    perform assert_true(
        exists (select 1 from lift_marks where user_id = kit),
        'delete_my_account() erased another lifter''s lift marks');
    perform set_config('probe.uid', '', true);

    delete from auth.users where id::text like 'a5500000-0000-4000-8000-00000000006_';
end $$;

-- -------------------------------------------------------------- the guarantees
do $$
declare
    ayla uuid := 'a5500000-0000-4000-8000-000000000001';
    borin uuid := 'a5500000-0000-4000-8000-000000000002';
    cass uuid := 'a5500000-0000-4000-8000-000000000003';
    n int;
    xp bigint;
begin
    -- 0009 F2: the friendship oracle must not be callable by a hunter.
    perform assert_true(
        refused_as(cass, format('select is_friend(%L, %L)', ayla, cass), array['42501']),
        'is_friend() is still callable by authenticated (the friendship oracle is open)'
    );

    -- 0009 F2: but can_view must remain callable, or every profile read breaks.
    perform assert_true(
        not refused_as(cass, format('select can_view(%L)', ayla), array['42501']),
        'can_view() is no longer callable, which breaks profiles_read'
    );

    -- 0009 F3: free text a feed row re-serves must be bounded. The session
    -- belongs to Ayla, so RLS permits the write and the CHECK is what refuses.
    perform assert_true(
        refused_as(ayla,
            'insert into session_sets (session_id, exercise_name, set_index, reps) values (''a5511111-0000-4000-8000-000000000001'', repeat(''x'', 5000), 90, 1)',
            array['23514']),
        'session_sets.exercise_name accepts unbounded text (one row floods every feed)'
    );

    -- 0009 F4: a future session would pin itself to the top of every feed.
    perform assert_true(
        refused_as(ayla, format(
            'insert into sessions (user_id, local_id, label, started_at, completed_at) values (%L, 999, ''pin'', ''9999-12-30'', ''9999-12-31'')',
            ayla), array['P0001']),
        'sessions accepts a future completed_at (a row can pin itself to every feed)'
    );

    -- 0010 F6: discovery must work for a stranger...
    perform set_config('probe.uid', cass::text, true);
    set local role authenticated;
    select count(*) into n from find_hunter('Ayla');
    perform assert_true(n = 1, 'find_hunter() cannot see a friends-only hunter: friend requests cannot bootstrap');
    -- ...without becoming a roster walker...
    select count(*) into n from find_hunter('Ay');
    perform assert_true(n = 0, 'find_hunter() matches a prefix, so the roster can be enumerated');
    -- ...and without leaking the profile behind the name.
    select count(*) into n from profiles where id = ayla;
    perform assert_true(n = 0, 'a stranger can read a friends-only profile');
    reset role;

    -- The boards are VIEWS over profiles, and the suite already asserts they
    -- carry security_invoker = true. That setting is necessary but not
    -- sufficient: a board wrapped in a SECURITY DEFINER function leaks every
    -- row while the setting still reads true (verified — that mutation is
    -- caught only here), and a narrowed can_view() makes the boards read empty
    -- for everyone while every refusal check still passes. So read the boards
    -- as a stranger, as a friend, and as the reader themselves.
    perform set_config('probe.uid', cass::text, true);
    set local role authenticated;

    select count(*) into n from leaderboard where id = ayla;
    perform assert_true(n = 0, 'leaderboard leaks a friends-only hunter to a stranger: the view is not security_invoker');
    select count(*) into n from shadow_board where id = ayla;
    perform assert_true(n = 0, 'shadow_board leaks a friends-only hunter to a stranger');

    -- ...and the same reader must still see their own row, or the boards are
    -- simply broken rather than private.
    select count(*) into n from leaderboard where id = cass;
    perform assert_true(n = 1, 'leaderboard hides the reader from themselves');
    select count(*) into n from shadow_board where id = cass;
    perform assert_true(n = 1, 'shadow_board hides the reader from themselves');
    reset role;

    -- A friend MUST be visible, otherwise the zero above would pass for the
    -- wrong reason (a board that shows nobody anything).
    perform set_config('probe.uid', borin::text, true);
    set local role authenticated;
    select count(*) into n from leaderboard where id = ayla;
    perform assert_true(n = 1, 'leaderboard hides an accepted friend: the board would always read empty');
    select count(*) into n from shadow_board where id = ayla;
    perform assert_true(n = 1, 'shadow_board hides an accepted friend');
    reset role;

    -- 0011 F1: no ranked column may be written directly.
    perform assert_true(
        refused_as(ayla, format('update profiles set total_xp = 9223372036854775807 where id = %L', ayla), array['42501']),
        'total_xp is directly writable: one PATCH tops the leaderboard'
    );
    perform assert_true(
        refused_as(ayla, format('update profiles set level = 99999 where id = %L', ayla), array['42501']),
        'level is directly writable'
    );

    -- 0011: the columns a hunter genuinely owns must still be writable. The
    -- values match the fixtures so the suite stays re-runnable.
    perform assert_true(
        not refused_as(ayla, format('update profiles set display_name = ''Ayla'', visibility = ''friends'' where id = %L', ayla), array['42501']),
        'a hunter can no longer rename themselves'
    );

    -- 0011: the RPC bounds a claim and derives what the server can know.
    perform set_config('probe.uid', ayla::text, true);
    set local role authenticated;
    perform push_aggregates(9223372036854775807, 9223372036854775807, 99999, 9223372036854775807, 99999, 1e12);
    reset role;
    select total_xp, titles_count into xp, n from profiles where id = ayla;
    perform assert_true(xp <= 100000000, format('total_xp ceiling does not hold (stored %s)', xp));
    perform assert_true(n = 1, format('titles_count is not derived from earned_titles (got %s)', n));

    -- 0011: and the monotonic rule protects a reinstall.
    perform set_config('probe.uid', ayla::text, true);
    set local role authenticated;
    perform push_aggregates(0, 0, 0, 0, 0, 0);
    reset role;
    select total_xp into xp from profiles where id = ayla;
    perform assert_true(xp > 0, 'a fresh install reporting zero walked a real total backwards');

    -- 2026-12-22: lifetime strength is monotonic per scoring version. A newer formula restates it
    -- (even downwards), an older build cannot touch it, and the version itself is not writable.
    perform set_config('probe.uid', ayla::text, true);
    set local role authenticated;
    perform push_aggregates(0, 500, 0, 0, 0, 0, 4);
    reset role;
    select lifetime_strength, scoring_version into xp, n from profiles where id = ayla;
    perform assert_true(xp = 500 and n = 4, format('a newer scoring version did not restate the total (got %s at v%s)', xp, n));
    perform set_config('probe.uid', ayla::text, true);
    set local role authenticated;
    perform push_aggregates(0, 9999, 0, 0, 0, 0, 3);
    perform push_aggregates(0, 9999, 0, 0, 0, 0);
    perform push_aggregates(0, 100, 0, 0, 0, 0, 4);
    reset role;
    select lifetime_strength, scoring_version into xp, n from profiles where id = ayla;
    perform assert_true(xp = 500 and n = 4, format('an older build or a lower same-version claim moved the total (got %s at v%s)', xp, n));
    perform set_config('probe.uid', ayla::text, true);
    set local role authenticated;
    perform push_aggregates(0, 700, 0, 0, 0, 0, 4);
    reset role;
    select lifetime_strength into xp from profiles where id = ayla;
    perform assert_true(xp = 700, format('the same version no longer raises the total (got %s)', xp));
    perform assert_true(
        refused_as(ayla, format('update profiles set scoring_version = 999 where id = %L', ayla), array['42501']),
        'scoring_version is directly writable: one PATCH freezes a total'
    );
    select total_xp into xp from profiles where id = ayla;

    -- 0011: level always follows the XP that justifies it.
    select level into n from profiles where id = ayla;
    perform assert_true(n = monarch_level(xp), 'level and total_xp disagree');

    -- Xp.progress() parity, both sides of every threshold.
    perform assert_true(
        (select bool_and(monarch_level(50::bigint * g * (g - 1)) = g
                     and monarch_level(50::bigint * g * (g - 1) - 1) = g - 1)
         from generate_series(2, 60) g),
        'the SQL level curve disagrees with Xp.progress()'
    );

    -- Without rows to erase, the cascade check below passes for any schema.
    perform assert_true(
        (select count(*) from blocks where blocker_id = ayla) > 0
            and (select count(*) from mutes where muter_id = ayla) > 0
            and (select count(*) from mutes where muted_id = ayla) > 0
            and (select count(*) from session_comments where user_id = ayla) > 0
            and (select count(*) from session_likes where user_id = ayla) > 0
            and (select count(*) from inbox_seen where user_id = ayla) > 0
            and (select count(*) from reports where reporter_id = ayla) > 0
            and (select count(*) from reports where target_user_id = ayla) > 0
            and (select count(*) from friend_request_log where requester_id = ayla) > 0,
        'the 1.4 cascade fixtures are missing, so the erase check would be vacuous'
    );

    -- The data-safety sheet promises in-app erasure: deleting the caller's
    -- profiles row must take every other row with it. A table added later
    -- without `on delete cascade` would leave a hunter's training behind
    -- while the app reported success.
    set local role authenticated;
    perform set_config('request.jwt.claims', json_build_object('sub', ayla)::text, true);
    delete from profiles where id = ayla;
    reset role;
    perform assert_true(
        (select count(*) from sessions where user_id = ayla) = 0
            and (select count(*) from session_sets s
                 where exists (select 1 from sessions x
                               where x.id = s.session_id and x.user_id = ayla)) = 0
            and (select count(*) from earned_titles where user_id = ayla) = 0
            and (select count(*) from friendships
                 where requester_id = ayla or addressee_id = ayla) = 0
            and (select count(*) from session_likes where user_id = ayla) = 0
            and (select count(*) from level_ups where user_id = ayla) = 0
            -- 0018: every 1.4 table, on both sides of every pair.
            and (select count(*) from blocks where blocker_id = ayla or blocked_id = ayla) = 0
            and (select count(*) from mutes where muter_id = ayla or muted_id = ayla) = 0
            and (select count(*) from session_comments where user_id = ayla) = 0
            and (select count(*) from inbox_seen where user_id = ayla) = 0
            and (select count(*) from reports where reporter_id = ayla or target_user_id = ayla) = 0
            and (select count(*) from friend_request_log where requester_id = ayla) = 0,
        'erasing a profile left rows behind in another table'
    );

    -- 0017: the cloud wipe deletes the whole account. Two hunters, each with
    -- a profile and a cloud archive; one erases themself.
    -- The other must be untouched, and nothing of the first may survive -
    -- least of all the archive, which hangs off auth.users, not profiles.
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
    values ('00000000-0000-0000-0000-000000000000','a5500000-0000-4000-8000-000000000017','authenticated','authenticated','gone@m.test','',now(),now()),
           ('00000000-0000-0000-0000-000000000000','a5500000-0000-4000-8000-000000000018','authenticated','authenticated','stays@m.test','',now(),now())
    on conflict (id) do update set email = excluded.email;
    insert into profiles (id, display_name)
    values ('a5500000-0000-4000-8000-000000000017','GoneHunter'),
           ('a5500000-0000-4000-8000-000000000018','StaysHunter')
    on conflict (id) do update set display_name = excluded.display_name;
    insert into cloud_archives (user_id, archive, size_bytes)
    values ('a5500000-0000-4000-8000-000000000017','{}',2),
           ('a5500000-0000-4000-8000-000000000018','{}',2)
    on conflict (user_id) do update set archive = excluded.archive;

    -- anon has no self to delete; the shipped key must not reach it at all.
    perform assert_true(
        not has_function_privilege('anon', 'public.delete_my_account()', 'execute')
            and has_function_privilege('authenticated', 'public.delete_my_account()', 'execute'),
        'delete_my_account() is callable by the wrong roles'
    );

    perform set_config('probe.uid', 'a5500000-0000-4000-8000-000000000017', true);
    set local role authenticated;
    perform delete_my_account();
    reset role;
    perform assert_true(
        not exists (select 1 from auth.users where id = 'a5500000-0000-4000-8000-000000000017')
            and not exists (select 1 from profiles where id = 'a5500000-0000-4000-8000-000000000017')
            and not exists (select 1 from cloud_archives where user_id = 'a5500000-0000-4000-8000-000000000017'),
        'delete_my_account() left the identity, the profile or the cloud archive behind'
    );
    perform assert_true(
        exists (select 1 from auth.users where id = 'a5500000-0000-4000-8000-000000000018')
            and exists (select 1 from profiles where id = 'a5500000-0000-4000-8000-000000000018')
            and exists (select 1 from cloud_archives where user_id = 'a5500000-0000-4000-8000-000000000018'),
        'delete_my_account() deleted another hunter'
    );
    perform set_config('probe.uid', '', true);

    -- The harness must look like Supabase: pgcrypto in the `extensions` schema,
    -- off every function's pinned search_path. Were it in public, a function
    -- calling gen_random_bytes() would pass here and fail 42883 on the project.
    perform assert_true(
        (select extnamespace::regnamespace::text from pg_extension where extname = 'pgcrypto') <> 'public'
            and to_regprocedure('public.gen_random_bytes(integer)') is null,
        'pgcrypto is installed in public: the stub no longer mirrors Supabase, so a search_path slip would pass unseen'
    );

    -- 0014: the version beacon is public and tells the truth. The app probes
    -- it as anon (Settings → CLOUD, TEST) before pointing a lifter's training
    -- at a custom backend, so both the number and the grant are load-bearing.
    perform assert_true(
        (select public.schema_version()) = 40,
        format('schema_version() reports %s, expected 40 for the scoring version', public.schema_version())
    );
    set local role anon;
    perform assert_true(
        (select public.schema_version()) = 40,
        'anon cannot execute schema_version() — the app probe would read 401'
    );
    reset role;

    -- 0015: the shipped publishable key is the `anon` role. Supabase grants it
    -- EXECUTE on every public function directly, so a `revoke ... from public`
    -- alone leaves each of these callable by anyone holding an APK.
    perform assert_true(
        not has_function_privilege('anon', 'public.is_friend(uuid, uuid)', 'execute'),
        'anon can execute is_friend(): the friendship oracle is open to the shipped key'
    );
    perform assert_true(
        not has_function_privilege('anon', 'public.can_view(uuid)', 'execute'),
        'anon can execute can_view(): any visibility setting can be probed without an account'
    );
    perform assert_true(
        not has_function_privilege('anon', 'public.find_hunter(text)', 'execute'),
        'anon can execute find_hunter(): names resolve to ids without an account'
    );
    perform assert_true(
        not has_function_privilege('anon', 'public.push_aggregates(bigint, bigint, int, bigint, int, double precision, int)', 'execute')
            and to_regprocedure('public.push_aggregates(bigint, bigint, int, bigint, int, double precision)') is null
            and not has_function_privilege('anon', 'public.monarch_level(bigint)', 'execute')
            and not has_function_privilege('authenticated', 'public.monarch_level(bigint)', 'execute'),
        '0011 functions are callable beyond their intended callers'
    );
    reset role;

    raise notice 'ALL BACKEND ASSERTIONS PASSED';
end $$;

-- ---------------------------------------------------------------- 1.6 circles
-- The circle path: anon is blind, membership is the only key, the code is the
-- only way in, the circle caps at 8, and leaving hands the circle over or ends it.
do $wb$
declare
    nova uuid := 'a5500000-0000-4000-8000-000000000051';
    rey  uuid := 'a5500000-0000-4000-8000-000000000052';
    sol  uuid := 'a5500000-0000-4000-8000-000000000053';
    ron  uuid := 'a5500000-0000-4000-8000-000000000054';
    finn uuid := 'a5500000-0000-4000-8000-000000000055';
    ivo  uuid := 'a5500000-0000-4000-8000-000000000046';
    pax  uuid := 'a5500000-0000-4000-8000-000000000056';
    filler uuid;
    circle text;
    code text;
    n int;
begin
    -- Fixtures: five fellow members plus the outsider Ivo (already signed up above).
    -- Names deliberately differ from the 1.4 block's roster: the display-name
    -- unique index is global, not per-fixture-family.
    delete from auth.users where id in (
        nova, rey, sol, ron, finn,
        'a5500000-0000-4000-8000-000000000056',
        'a5500000-0000-4000-8000-000000000057',
        'a5500000-0000-4000-8000-000000000058');
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated', u || '@m.test', '', now(), now()
    from unnest(array[nova, rey, sol, ron, finn,
        'a5500000-0000-4000-8000-000000000056',
        'a5500000-0000-4000-8000-000000000057',
        'a5500000-0000-4000-8000-000000000058']::uuid[]) u;
    insert into profiles (id, display_name, visibility) values
        (nova, 'Nova', 'public'),
        (rey,  'Rey',  'public'),
        (sol,  'Sol',  'public'),
        (ron,  'Ron',  'public'),
        (finn, 'Finn', 'public'),
        ('a5500000-0000-4000-8000-000000000056', 'Pax',  'public'),
        ('a5500000-0000-4000-8000-000000000057', 'Tess', 'public'),
        ('a5500000-0000-4000-8000-000000000058', 'Wade', 'public')
    on conflict (id) do update set display_name = excluded.display_name, visibility = excluded.visibility;
    delete from sessions where id in (
        'a5566666-0000-4000-8000-000000000001', 'a5566666-0000-4000-8000-000000000002',
        'a5566666-0000-4000-8000-000000000003');
    delete from circles where id in (select circle_id from circle_members where user_id in (nova, rey, sol, ron, finn));

    -- Grants: the four RPCs answer authenticated only; the tables answer no
    -- client write at all (membership moves only through the RPCs).
    perform assert_true(
        not has_function_privilege('anon', 'public.create_circle(text)', 'execute')
            and not has_function_privilege('anon', 'public.join_circle(text)', 'execute')
            and not has_function_privilege('anon', 'public.leave_circle()', 'execute')
            and not has_function_privilege('anon', 'public.my_circle()', 'execute')
            and not has_function_privilege('anon', 'public.set_circle_goal(int)', 'execute')
            and not has_function_privilege('anon', 'public.circle_member(uuid, uuid)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_member(uuid, uuid)', 'execute')
            and has_function_privilege('authenticated', 'public.in_my_circle(uuid)', 'execute')
            and has_function_privilege('authenticated', 'public.create_circle(text)', 'execute')
            and has_function_privilege('authenticated', 'public.join_circle(text)', 'execute')
            and has_function_privilege('authenticated', 'public.leave_circle()', 'execute')
            and has_function_privilege('authenticated', 'public.my_circle()', 'execute')
            and has_function_privilege('authenticated', 'public.set_circle_goal(int)', 'execute')
            and not has_function_privilege('anon', 'public.set_circle_name(text)', 'execute')
            and not has_function_privilege('anon', 'public.rotate_circle_code()', 'execute')
            and not has_function_privilege('anon', 'public.kick_circle_member(uuid)', 'execute')
            and has_function_privilege('authenticated', 'public.set_circle_name(text)', 'execute')
            and has_function_privilege('authenticated', 'public.rotate_circle_code()', 'execute')
            and has_function_privilege('authenticated', 'public.kick_circle_member(uuid)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_notify(uuid[], text, uuid, text)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_draw_code()', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_keeper_lock(text)', 'execute')
            and not has_function_privilege('anon', 'public.circle_notify(uuid[], text, uuid, text)', 'execute'),
        'circle functions are callable beyond their intended callers'
    );
    perform assert_true(
        not has_table_privilege('authenticated', 'circles', 'update')
            and not has_table_privilege('authenticated', 'circles', 'delete')
            and not has_table_privilege('authenticated', 'circles', 'insert')
            and not has_table_privilege('authenticated', 'circle_events', 'select')
            and not has_table_privilege('anon', 'circle_events', 'select'),
        'a client role can write a circle directly or read the roster missives'
    );
    perform assert_true(
        refused_as(rey, format('select public.circle_member(%L, %L)', 'a5500000-0000-4000-8000-000000000051', rey), array['42501']),
        'circle_member() answers a signed-in lifter'
    );
    perform assert_true(
        refused_as_anon('select count(*) from circles', array['42501'])
            and refused_as_anon('select count(*) from circle_members', array['42501']),
        'the shipped publishable key can read a circle table'
    );

    -- Create: happy path, code in the unambiguous alphabet, roster of one.
    perform must_run(nova, 'select public.create_circle(''North Gate'')', 'create_circle refuses its own owner');
    -- Everything in this block runs in one transaction, so every membership
    -- would carry the same joined_at: give the roster a real order.
    -- The Keeper is on this week's roster only if they were in before Monday.
    update circle_members set joined_at = circle_week_start(now()) - interval '3 weeks' where user_id = nova;
    code := value_as(nova, 'select code from my_circle()');
    perform assert_true(
        code ~ '^[2-9A-HJ-NP-Z]{8}$',
        format('create_circle drew a code outside the alphabet: %s', coalesce(code, '(null)'))
    );
    perform assert_true(
        value_as(nova, 'select jsonb_array_length(members) from my_circle()') = '1',
        'a fresh circle does not list exactly its owner'
    );

    -- One circle per lifter.
    perform assert_true(
        refused_as(nova, 'select public.create_circle(''Other'')', array['P0001']),
        'a lifter in a circle created a second one'
    );

    -- Weekly goal: days each member aims to train, 1-7, three by default. The
    -- Keeper's change is PARKED for next week (this week's goal is frozen when
    -- it opens), a member and the range bounds are refused.
    perform assert_true(
        value_as(nova, 'select per_member from my_circle()') = '3'
            and value_as(nova, 'select pending_per_member is null from my_circle()') = 'true',
        'a fresh circle did not default to three days each, with nothing parked'
    );
    perform assert_true(
        refused_as(rey, 'select public.set_circle_goal(3)', array['42501']),
        'a circle member set the weekly goal'
    );
    perform assert_true(
        refused_as(nova, 'select public.set_circle_goal(0)', array['P0001'])
            and refused_as(nova, 'select public.set_circle_goal(8)', array['P0001'])
            and refused_as(nova, 'select public.set_circle_goal(null)', array['P0001']),
        'set_circle_goal accepted an out-of-range or null target'
    );
    perform must_run(nova, 'select public.set_circle_goal(5)', 'the Keeper could not set the weekly goal');
    perform assert_true(
        value_as(nova, 'select per_member from my_circle()') = '3'
            and value_as(nova, 'select pending_per_member from my_circle()') = '5',
        'a change of target moved this week''s goal instead of parking for next week'
    );
    perform must_run(nova, 'select public.set_circle_goal(3)', 'the Keeper could not set the weekly goal back');
    perform assert_true(
        value_as(nova, 'select pending_per_member is null from my_circle()') = 'true',
        'setting the target the week already has did not clear the parked change'
    );

    -- Rename: Keeper-only through set_circle_name, stored trimmed, 1-24
    -- characters. There is no direct write left to try: a client update or
    -- delete of the circles row is refused outright.
    perform assert_true(
        refused_as(nova, 'update circles set name = ''Sneaky''', array['42501'])
            and refused_as(nova, 'delete from circles', array['42501']),
        'the Keeper can still write or delete the circles row directly'
    );
    perform must_run(nova, 'select public.set_circle_name(''  Gate House  '')', 'the Keeper could not rename the circle');
    perform assert_true(
        value_as(nova, 'select name from my_circle()') = 'Gate House',
        'a circle name was stored padded'
    );
    perform assert_true(
        refused_as(nova, 'select public.set_circle_name('''')', array['P0001'])
            and refused_as(nova, 'select public.set_circle_name(''   '')', array['P0001'])
            and refused_as(nova, 'select public.set_circle_name(null)', array['P0001'])
            and refused_as(nova, format('select public.set_circle_name(%L)', repeat('x', 25)), array['P0001'])
            and refused_as(rey, 'select public.set_circle_name(''Mine'')', array['42501'])
            and refused_as_anon('select public.set_circle_name(''Mine'')', array['42501']),
        'a circle was renamed to nothing or past 24, or by someone other than the Keeper'
    );
    perform must_run(nova, 'select public.set_circle_name(''North Gate'')', 'the Keeper could not rename the circle back');

    -- Join: by code, case-insensitively; unknown codes answer with a status.
    perform assert_true(
        value_as(rey, format('select public.join_circle(%L)', lower(code))) = 'joined',
        'join_circle did not answer joined for a valid code'
    );
    perform assert_true(
        value_as(sol, format('select public.join_circle(%L)', code)) = 'joined',
        'join_circle did not answer joined for a second joiner'
    );
    update circle_members set joined_at = now() - interval '2 days' where user_id = rey;
    update circle_members set joined_at = now() - interval '1 day' where user_id = sol;
    perform assert_true(
        value_as(nova, 'select jsonb_array_length(members) from my_circle()') = '3',
        'the roster did not grow to the two joiners'
    );
    -- And both joins knocked on the owner's inbox, like a request or an
    -- acceptance: the 30-minute worker turns them into phone notifications.
    perform assert_true(
        value_as(nova, 'select count(*) from my_inbox() where kind = ''band_join''') = '2',
        'circle joins did not reach the owner''s inbox'
    );
    -- Only TRUE joins: Rey joined before Sol, so Rey hears of Sol alone, and
    -- Sol, the newest, hears of nobody. Everyone already in the circle at the
    -- time is not "someone who just joined".
    perform assert_true(
        value_as(rey, 'select count(*) from my_inbox() where kind = ''band_join''') = '1'
            and value_as(rey, 'select actor_id::text from my_inbox() where kind = ''band_join''') = sol::text
            and value_as(sol, 'select count(*) from my_inbox() where kind = ''band_join''') = '0',
        'a lifter was told that members already in the circle when they arrived had just joined'
    );
    perform assert_true(
        value_as(ron, 'select public.join_circle(''ZZZZZZZZ'')') = 'no_such_code'
            and value_as(ron, 'select count(*) from circle_members') = '0',
        'an unknown code joined a circle, or did not say so'
    );

    -- The code door is throttled: fifty failed attempts a day per lifter, and
    -- the attempts are REAL calls. An earlier version raised on a failure, which
    -- rolled back the very row it had just logged, so nothing was ever counted
    -- and the test had to seed the fifty rows by hand. The status return commits
    -- the log row; the 51st call is refused by status, even for a real code.
    for n in 1..50 loop
        perform assert_true(
            value_as(pax, 'select public.join_circle(''AAAAAAAA'')') = 'no_such_code',
            format('failed code attempt %s did not answer no_such_code', n)
        );
    end loop;
    perform assert_true(
        (select count(*) from circle_join_log where user_id = pax) = 50,
        'fifty failed code attempts did not leave fifty rows in the attempt log'
    );
    perform assert_true(
        value_as(pax, 'select public.join_circle(''AAAAAAAA'')') = 'throttled'
            and value_as(pax, format('select public.join_circle(%L)', code)) = 'throttled'
            and value_as(pax, 'select count(*) from circle_members') = '0',
        'the 51st code attempt was not throttled, or joined a circle while throttled'
    );
    perform assert_true(
        (select count(*) from circle_join_log where user_id = pax) = 50,
        'a throttled attempt grew the log'
    );
    delete from circle_join_log where user_id = pax;

    -- RLS on, no policies: the attempt log answers no client role at all.
    -- The definer RPCs keep writing it, proven by the throttle above.
    perform assert_true(
        refused_as_anon('select count(*) from circle_join_log', array['42501'])
            and refused_as(rey, 'select count(*) from circle_join_log', array['42501']),
        'the circle attempt log is readable by a client role'
    );

    -- Rotate the code: Keeper-only, the old code stops working at once, the new
    -- one lets a lifter in, and members stay.
    perform assert_true(
        refused_as(rey, 'select public.rotate_circle_code()', array['42501'])
            and refused_as_anon('select public.rotate_circle_code()', array['42501']),
        'a circle member rotated the code'
    );
    circle := code;
    code := value_as(nova, 'select public.rotate_circle_code()');
    perform assert_true(
        code ~ '^[2-9A-HJ-NP-Z]{8}$' and code <> circle
            and value_as(nova, 'select code from my_circle()') = code
            and value_as(nova, 'select jsonb_array_length(members) from my_circle()') = '3',
        'rotating the code did not draw a new valid code, or cost the circle members'
    );
    perform assert_true(
        value_as(ron, format('select public.join_circle(%L)', circle)) = 'no_such_code',
        'a retired code still opens the circle'
    );
    delete from circle_join_log where user_id = ron;

    -- Remove a member: Keeper-only, never the Keeper, only someone in the circle.
    -- The removed lifter hears of it; the missive writer prunes what is past 30
    -- days; the lifter can come back with the code.
    insert into circle_events (user_id, kind, actor_id, circle_name, occurred_at)
    values (rey, 'circle_left', nova, 'stale', now() - interval '40 days');
    perform assert_true(
        refused_as(rey, format('select public.kick_circle_member(%L)', sol), array['42501'])
            and refused_as(nova, format('select public.kick_circle_member(%L)', nova), array['P0001'])
            and refused_as(nova, format('select public.kick_circle_member(%L)', ivo), array['P0001'])
            and refused_as(nova, 'select public.kick_circle_member(null)', array['P0001']),
        'kick_circle_member accepted a non-Keeper, the Keeper themselves, a stranger or nobody'
    );
    perform must_run(nova, format('select public.kick_circle_member(%L)', sol), 'the Keeper could not remove a member');
    perform assert_true(
        value_as(sol, 'select count(*) from circle_members') = '0'
            and value_as(nova, 'select jsonb_array_length(members) from my_circle()') = '2'
            and value_as(sol, 'select count(*) from my_inbox() where kind = ''circle_removed''') = '1'
            and value_as(sol, 'select body from my_inbox() where kind = ''circle_removed''') = 'North Gate'
            and value_as(sol, 'select actor_id::text from my_inbox() where kind = ''circle_removed''') = nova::text,
        'removing a member did not remove them, or did not tell them'
    );
    perform assert_true(
        not exists (select 1 from circle_events where circle_name = 'stale'),
        'the missive writer left a missive older than 30 days'
    );
    perform assert_true(
        value_as(sol, format('select public.join_circle(%L)', code)) = 'joined',
        'a removed lifter could not rejoin with the code'
    );
    update circle_members set joined_at = now() - interval '1 day' where user_id = sol;

    -- Blocked either way with a member: the circle is closed, neutrally, and the
    -- attempt is logged.
    insert into blocks (blocker_id, blocked_id) values (ivo, nova);
    perform assert_true(
        value_as(ivo, format('select public.join_circle(%L)', code)) = 'closed',
        'a lifter who blocked a member joined the circle, or was not told it is closed'
    );
    perform assert_true(
        value_as(ivo, 'select count(*) from circle_members') = '0',
        'a closed join still added a member'
    );
    perform assert_true(
        (select count(*) from circle_join_log where user_id = ivo) = 1,
        format('a closed join logged %s attempts, not one', (select count(*) from circle_join_log where user_id = ivo))
    );
    delete from blocks where blocker_id = ivo;
    insert into blocks (blocker_id, blocked_id) values (nova, ivo);
    perform assert_true(
        value_as(ivo, format('select public.join_circle(%L)', code)) = 'closed',
        'a lifter blocked by a member joined the circle'
    );
    delete from blocks where blocker_id = nova;
    delete from circle_join_log where user_id = ivo;

    -- trained-this-week: a count of DAYS trained, canonical for every viewer.
    -- Only the roster the week OPENED with counts (Nova, who was in before
    -- Monday): Rey and Sol joined this week, so they count from the next one.
    -- Whatever the audience of a trial, it counts alike, each needs a set to
    -- count, and only the time of a trial still follows the feed's visibility.
    -- Nova's trial is stamped exactly at the week's start and the others now,
    -- so the Monday anchor cannot drift across a week boundary mid-run.
    insert into sessions (id, user_id, local_id, label, started_at, completed_at, audience) values
        ('a5566666-0000-4000-8000-000000000003', nova, 1, 'Push', circle_week_start(now()) - interval '1 hour', circle_week_start(now()), 'profile'),
        ('a5566666-0000-4000-8000-000000000001', rey, 1, 'Pull', now() - interval '1 hour', now(), 'profile'),
        ('a5566666-0000-4000-8000-000000000002', sol, 1, 'Legs', now() - interval '1 hour', now(), 'private');
    perform assert_true(
        value_as(nova, 'select circle_total from my_circle()') = '0',
        'trials without a set counted toward the circle''s week'
    );
    insert into session_sets (session_id, exercise_name, set_index, reps) values
        ('a5566666-0000-4000-8000-000000000003', 'Press', 0, 5),
        ('a5566666-0000-4000-8000-000000000001', 'Row', 0, 8),
        ('a5566666-0000-4000-8000-000000000002', 'Squat', 0, 5);
    perform assert_true(
        value_as(nova, 'select circle_total from my_circle()') = '1'
            and value_as(nova, 'select roster from my_circle()') = '1'
            and value_as(nova, 'select goal from my_circle()') = '0',
        'a lifter who joined this week counted toward its goal, or a circle of one has a goal'
    );
    perform assert_true(
        value_as(nova, 'select members->0->>''days_this_week'' from my_circle()') = '1'
            and value_as(nova, 'select members->0->>''counts'' from my_circle()') = 'true'
            and value_as(nova, 'select members->1->>''days_this_week'' from my_circle()') = '1'
            and value_as(nova, 'select members->1->>''counts'' from my_circle()') = 'false'
            and value_as(nova, 'select members->2->>''days_this_week'' from my_circle()') = '1'
            and value_as(nova, 'select members->2->>''counts'' from my_circle()') = 'false',
        'a member''s days follow the audience of their trials, or the roster flag is wrong'
    );
    perform assert_true(
        value_as(nova, 'select circle_total from my_circle()') = '1'
            and value_as(rey, 'select circle_total from my_circle()') = '1'
            and value_as(sol, 'select circle_total from my_circle()') = '1',
        'two fellow members read different totals for the same week'
    );
    perform assert_true(
        value_as(nova, 'select (members->1->>''last_workout_at'') is not null from my_circle()') = 'true'
            and value_as(nova, 'select (members->2->>''last_workout_at'') is null from my_circle()') = 'true',
        'last_workout_at is null behind a visible trial, or hands over the time of a private one'
    );
    perform assert_true(
        not has_function_privilege('anon', 'public.circle_week_days(uuid, date)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_week_days(uuid, date)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_member_days(uuid, timestamptz, timestamptz)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_roll(uuid)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_open_week(uuid, date)', 'execute')
            and not has_function_privilege('authenticated', 'public.circle_settle_week(uuid, date)', 'execute')
            and not has_function_privilege('anon', 'public.circle_roll(uuid)', 'execute')
            and not has_function_privilege('anon', 'public.circle_member_days(uuid, timestamptz, timestamptz)', 'execute'),
        'an internal circle function is callable by a client role: an oracle on anyone''s training days'
    );
    perform assert_true(
        has_function_privilege('authenticated', 'public.circle_bonuses()', 'execute')
            and not has_function_privilege('anon', 'public.circle_bonuses()', 'execute')
            and refused_as_anon('select count(*) from circle_weeks', array['42501'])
            and refused_as(rey, 'select count(*) from circle_weeks', array['42501'])
            and refused_as(rey, 'select count(*) from circle_week_members', array['42501']),
        'the week records or the bonus are reachable beyond their intended callers'
    );

    -- The cap: fill to 8 server-side, the ninth joiner refuses. Ivo is still
    -- bandless here, so the refusal can only come from the cap, never from the
    -- one-circle rule.
    circle := value_as(nova, 'select id::text from my_circle()');
    perform assert_true(
        refused_as(nova, format('insert into circle_members (circle_id, user_id) values (%L, %L)', circle, ron), array['42501']),
        'an insert grant lets a client add a fellow member silently'
    );
    insert into circle_members (circle_id, user_id)
    select circle::uuid, u from unnest(array[ron, finn,
        'a5500000-0000-4000-8000-000000000056',
        'a5500000-0000-4000-8000-000000000057',
        'a5500000-0000-4000-8000-000000000058']::uuid[]) u;
    perform assert_true(
        value_as(ivo, format('select public.join_circle(%L)', code)) = 'full'
            and value_as(ivo, 'select count(*) from circle_members') = '0',
        'a ninth lifter joined a full circle, or was not told it is full'
    );

    -- Identity follows profile visibility inside the circle too: a fellow member who
    -- went private lists under the neutral handle with level and worn title
    -- withheld, while a public fellow member reads as themselves.
    update profiles set visibility = 'private' where id = finn;
    perform assert_true(
        value_as(nova, format(
            'select m->>''display_name'' from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L',
            finn::text)) = 'Ironbound0055'
            and value_as(nova, format(
            'select (m->>''level'') is null and (m->>''current_title_id'') is null and (m->>''current_crest_id'') is null from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L',
            finn::text)) = 'true'
            and value_as(nova, format(
            'select m->>''display_name'' from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L',
            rey::text)) = 'Rey',
        'a private fellow member leaked a name, level, title or crest'
    );
    update profiles set visibility = 'public' where id = finn;

    -- RLS: a member reads their circle and roster; an outsider reads nothing.
    perform must_run(ivo, 'select public.create_circle(''Ivo Cell'')', 'ivo could not create his own circle');
    perform assert_true(
        value_as(nova, 'select count(*) from circles') = '1'
            and value_as(ivo, 'select count(*) from circles') = '1',
        'a circle is readable from outside its roster'
    );
    perform assert_true(
        value_as(ivo, 'select count(*) from circle_members') = '1',
        'circle_members leaks rows to a non-member'
    );

    -- Leaving: ownership hands to the oldest remaining member...
    perform must_run(nova, 'select public.leave_circle()', 'the owner could not leave');
    perform assert_true(
        value_as(rey, 'select owner_id::text from my_circle()') = rey::text,
        'leaving did not hand ownership to the oldest remaining member'
    );
    -- ...and the rest are told: the successor that the keys are theirs, everyone
    -- else that Nova left.
    perform assert_true(
        value_as(rey, 'select count(*) from my_inbox() where kind = ''circle_keeper''') = '1'
            and value_as(rey, 'select body from my_inbox() where kind = ''circle_keeper''') = 'North Gate'
            and value_as(rey, 'select count(*) from my_inbox() where kind = ''circle_left''') = '1'
            and value_as(sol, 'select count(*) from my_inbox() where kind = ''circle_left''') = '1'
            and value_as(sol, 'select count(*) from my_inbox() where kind = ''circle_keeper''') = '0'
            and value_as(nova, 'select count(*) from my_inbox() where kind in (''circle_left'', ''circle_keeper'')') = '0',
        'leaving did not tell the new Keeper and the rest of the circle'
    );
    -- ...and the last member leaving deletes the circle.
    perform must_run(rey, 'select public.leave_circle()', 'rey could not leave');
    perform must_run(sol, 'select public.leave_circle()', 'sol could not leave');
    perform must_run(ron, 'select public.leave_circle()', 'ron could not leave');
    perform must_run(finn, 'select public.leave_circle()', 'finn could not leave');
    foreach filler in array array['a5500000-0000-4000-8000-000000000056',
                                  'a5500000-0000-4000-8000-000000000057',
                                  'a5500000-0000-4000-8000-000000000058']::uuid[] loop
        perform must_run(filler, 'select public.leave_circle()', 'a filler could not leave');
    end loop;
    perform assert_true(
        value_as(ron, 'select count(*) from circles') = '0',
        'the circle outlived its last member'
    );
    -- Ivo's separate circle is untouched by all of the above.
    perform must_run(ivo, 'select public.leave_circle()', 'ivo could not leave');
    select count(*) into n from circles;
    perform assert_true(n = 0, format('%s circle(s) survived the fixture teardown', n));

    delete from sessions where id in (
        'a5566666-0000-4000-8000-000000000001', 'a5566666-0000-4000-8000-000000000002',
        'a5566666-0000-4000-8000-000000000003');
    delete from auth.users where id in (
        nova, rey, sol, ron, finn,
        'a5500000-0000-4000-8000-000000000056',
        'a5500000-0000-4000-8000-000000000057',
        'a5500000-0000-4000-8000-000000000058');
end $wb$;

-- ------------------------------------------------------- inbox: replies, goals
-- Replies: a remark after the caller's own, in a thread on someone else's
-- workout, reaches the caller while that workout stays visible to them.
-- Goals: the circle's weekly goal falling is one inbox row per member, at the
-- workout that crossed it, counted the way my_circle() counts the banner.
do $rp$
declare
    ash  uuid := 'a5577777-0000-4000-8000-000000000001';
    bram uuid := 'a5577777-0000-4000-8000-000000000002';
    cole uuid := 'a5577777-0000-4000-8000-000000000003';
    w_ash uuid := 'a5577777-1111-4000-8000-000000000001';
    c_early uuid; c_bram uuid; c_ash uuid; c_cole uuid;
    code text;
    prev timestamptz := (date_trunc('week', now() at time zone 'utc')) at time zone 'utc' - interval '7 days';
begin
    perform sign_up(ash, '{"display_name": "Ashby"}');
    perform sign_up(bram, '{"display_name": "Bramwell"}');
    perform sign_up(cole, '{"display_name": "Colter"}');
    update profiles set visibility = 'public' where id in (ash, bram, cole);

    -- Old enough to sit outside the goal count below, while its remarks are new.
    insert into sessions (id, user_id, local_id, label, started_at, completed_at, audience)
    values (w_ash, ash, 1, 'Ash Day', now() - interval '40 days 1 hour', now() - interval '40 days', 'profile');
    insert into session_comments (session_id, user_id, body) values (w_ash, cole, 'first') returning id into c_early;
    insert into session_comments (session_id, user_id, body) values (w_ash, bram, 'mine') returning id into c_bram;
    insert into session_comments (session_id, user_id, body) values (w_ash, ash, 'thanks') returning id into c_ash;
    insert into session_comments (session_id, user_id, body) values (w_ash, cole, 'same') returning id into c_cole;
    -- The insert trigger stamps now(); spread them out as they would be.
    update session_comments set created_at = now() - interval '4 hours' where id = c_early;
    update session_comments set created_at = now() - interval '3 hours' where id = c_bram;
    update session_comments set created_at = now() - interval '2 hours' where id = c_ash;
    update session_comments set created_at = now() - interval '1 hour' where id = c_cole;

    perform assert_true(
        value_as(bram, 'select count(*) from my_inbox() where kind = ''reply''')::int = 2
            and value_as(bram, format('select count(*) from my_inbox() where kind = ''reply'' and comment_id in (%L, %L)', c_ash, c_cole))::int = 2,
        'a remark after the caller''s own, on someone else''s workout, does not reach the caller as a reply'
    );
    perform assert_true(
        value_as(bram, format('select count(*) from my_inbox() where comment_id = %L', c_early))::int = 0
            and value_as(bram, format('select count(*) from my_inbox() where comment_id = %L', c_bram))::int = 0,
        'a remark from before the caller joined the thread, or the caller''s own, reads as a reply'
    );
    perform assert_true(
        value_as(ash, 'select count(*) from my_inbox() where kind = ''reply''')::int = 0
            and value_as(ash, format('select count(*) from my_inbox() where kind = ''comment'' and session_id = %L', w_ash))::int = 3,
        'the workout''s owner gets its remarks as replies, or loses them as comments'
    );
    update sessions set audience = 'private' where id = w_ash;
    perform assert_true(
        value_as(bram, 'select count(*) from my_inbox() where kind = ''reply''')::int = 0,
        'replies on a workout made private still reach someone it is now hidden from'
    );
    delete from sessions where id = w_ash;

    perform must_run(ash, 'select public.create_circle(''Ember Ring'')', 'the replies fixture could not form a circle');
    code := value_as(ash, 'select code from my_circle()');
    perform must_run(bram, format('select public.join_circle(%L)', code), 'the replies fixture could not join the circle');
    -- The goal is days x the roster the week OPENED with: two members at the
    -- default three days is six. The circle formed weeks ago, so last week
    -- (complete, and always inside the inbox window) was opened with both.
    update circles set created_at = now() - interval '40 days'
    where id = (select circle_id from circle_members where user_id = ash);
    update circle_members set joined_at = now() - interval '30 days' where user_id in (ash, bram);
    delete from circle_weeks where circle_id = (select circle_id from circle_members where user_id = ash);
    perform circle_roll((select circle_id from circle_members where user_id = ash));
    insert into sessions (user_id, local_id, label, started_at, completed_at)
    select case when n % 2 = 0 then bram else ash end, 100 + n, 'Goal',
           prev + make_interval(days => n, hours => 9), prev + make_interval(days => n, hours => 10)
    from generate_series(0, 4) n;
    insert into session_sets (session_id, exercise_name, set_index, reps)
    select s.id, 'Press', 0, 5 from sessions s where s.label = 'Goal' and s.user_id in (ash, bram);
    perform assert_true(
        value_as(ash, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 0,
        'a circle five days short of a six-day goal reads as having met it'
    );
    -- A second trial on a day already counted is no new day.
    insert into sessions (user_id, local_id, label, started_at, completed_at)
    values (bram, 110, 'Goal', prev + interval '10 hours', prev + interval '11 hours');
    insert into session_sets (session_id, exercise_name, set_index, reps)
    select s.id, 'Press', 0, 5 from sessions s where s.user_id = bram and s.local_id = 110;
    perform assert_true(
        value_as(ash, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 0,
        'a second trial on the same day counted as another day toward the goal'
    );
    insert into sessions (user_id, local_id, label, started_at, completed_at)
    values (ash, 105, 'Goal', prev + interval '5 days 9 hours', prev + interval '5 days 10 hours');
    insert into session_sets (session_id, exercise_name, set_index, reps)
    select s.id, 'Press', 0, 5 from sessions s where s.user_id = ash and s.local_id = 105;
    perform assert_true(
        value_as(ash, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 1
            and value_as(bram, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 1
            and value_as(ash, 'select actor_id::text from my_inbox() where kind = ''band_goal''') = ash::text
            and value_as(ash, 'select body from my_inbox() where kind = ''band_goal''') = 'Ember Ring',
        'the circle''s goal falling is not one row per member, at the crossing day, naming the circle'
    );
    perform assert_true(
        value_as(cole, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 0,
        'a lifter outside the circle is told its goal fell'
    );
    -- The goal falling is the circle's news, not the actor's: a member who
    -- muted (or blocked) whoever trained that day still hears of it, and the
    -- actor is only left unnamed.
    perform must_run(bram, format('insert into mutes (muter_id, muted_id) values (%L, %L)', bram, ash), 'bram could not mute ash');
    perform assert_true(
        value_as(bram, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 1
            and value_as(bram, 'select actor_name from my_inbox() where kind = ''band_goal''') ~ '^Ironbound[0-9]{4}$',
        'muting the member who crossed the goal hides the circle''s goal missive, or names them'
    );
    delete from mutes where muter_id = bram and muted_id = ash;
    insert into blocks (blocker_id, blocked_id) values (bram, ash);
    perform assert_true(
        value_as(bram, 'select count(*) from my_inbox() where kind = ''band_goal''')::int = 1
            and value_as(bram, 'select actor_name from my_inbox() where kind = ''band_goal''') ~ '^Ironbound[0-9]{4}$',
        'blocking the member who crossed the goal hides the circle''s goal missive, or names them'
    );
    delete from blocks where blocker_id = bram and blocked_id = ash;

    perform must_run(bram, 'select public.leave_circle()', 'bram could not leave');
    perform must_run(ash, 'select public.leave_circle()', 'ash could not leave');
    delete from auth.users where id in (ash, bram, cole);
end $rp$;

-- ------------------------------------------------------------- circle counting
-- circle_week_days() on a fixed past week (Monday 2024-01-01, UTC), so every
-- boundary is exact and no assertion depends on the day the suite runs. The
-- end-to-end parity (every viewer reads the same total) uses the current week.
create or replace function circle_test_trial(uid uuid, at timestamptz, with_sets boolean, aud text)
returns void language plpgsql as $$
declare
    sid uuid;
begin
    insert into sessions (user_id, local_id, label, started_at, completed_at, audience)
    values (uid, (select coalesce(max(s.local_id), 0) + 1 from sessions s where s.user_id = uid),
            'Trial', at - interval '1 hour', at, aud)
    returning id into sid;
    if with_sets then
        insert into session_sets (session_id, exercise_name, set_index, reps) values (sid, 'Squat', 0, 5);
    end if;
end;
$$;

do $cnt$
declare
    ann uuid := 'a5599999-0000-4000-8000-000000000001';
    bob uuid := 'a5599999-0000-4000-8000-000000000002';
    cat uuid := 'a5599999-0000-4000-8000-000000000003';
    wk  date := '2024-01-01';
    wk2 date := '2024-01-08';
    ws0 timestamptz := circle_week_start(now());
    cur date := (circle_week_start(now()) at time zone 'utc')::date;
    cid uuid;
    code text;
    before_n int;
    settled timestamptz;
    v text;
begin
    perform sign_up(ann, '{"display_name": "Annika"}');
    perform sign_up(bob, '{"display_name": "Bobbie"}');
    perform sign_up(cat, '{"display_name": "Catriona"}');
    update profiles set visibility = 'public'  where id = ann;
    update profiles set visibility = 'private' where id = bob;
    update profiles set visibility = 'friends' where id = cat;
    perform must_run(ann, 'select public.create_circle(''Count Ring'')', 'the counting fixture could not form a circle');
    code := (select invite_code from circles c join circle_members m on m.circle_id = c.id where m.user_id = ann);
    perform assert_true(value_as(bob, format('select public.join_circle(%L)', code)) = 'joined', 'bob could not join');
    perform assert_true(value_as(cat, format('select public.join_circle(%L)', code)) = 'joined', 'cat could not join');
    cid := (select circle_id from circle_members where user_id = ann);
    update circle_members set joined_at = '2023-12-01 00:00:00+00' where user_id in (ann, bob);
    update circle_members set joined_at = '2024-01-03 12:00:00+00' where user_id = cat;
    -- Freeze the week as it would have been: Ann and Bob were in; Cat joined on the Wednesday.
    perform circle_open_week(cid, wk);
    perform assert_true(
        (select members from circle_weeks where circle_id = cid and week = wk) = 2
            and (select goal from circle_weeks where circle_id = cid and week = wk) = 6
            and not exists (select 1 from circle_week_members where circle_id = cid and week = wk and user_id = cat),
        'the week did not freeze a roster of the two who were in before it began, with a goal of three days each'
    );

    -- Ann: two trials on Monday are one day; Wednesday; Sunday at 23:59:59 is the last second of the week.
    perform circle_test_trial(ann, '2024-01-01 08:00:00+00', true, 'profile');
    perform circle_test_trial(ann, '2024-01-01 18:00:00+00', true, 'profile');
    perform circle_test_trial(ann, '2024-01-03 10:00:00+00', true, 'profile');
    perform circle_test_trial(ann, '2024-01-07 23:59:59+00', true, 'profile');
    -- Bob: a PRIVATE trial counts; one with no sets does not.
    perform circle_test_trial(bob, '2024-01-02 09:00:00+00', true, 'private');
    perform circle_test_trial(bob, '2024-01-04 09:00:00+00', false, 'profile');
    -- Cat joined after the week opened: nothing of Cat's counts in it, and a trial at exactly the
    -- next Monday 00:00:00 belongs to the NEXT week, where Cat is on the roster.
    perform circle_test_trial(cat, '2024-01-03 13:00:00+00', true, 'friends');
    perform circle_test_trial(cat, '2024-01-08 00:00:00+00', true, 'friends');

    perform assert_true((select count(*) from circle_week_days(cid, wk)) = 4, 'the week did not count 4 days');
    perform assert_true(
        (select count(*) from circle_week_days(cid, wk) where user_id = ann) = 3
            and (select count(*) from circle_week_days(cid, wk) where user_id = bob) = 1
            and (select count(*) from circle_week_days(cid, wk) where user_id = cat) = 0,
        'a member''s days were not one per UTC day with a set, or a lifter off the roster counted'
    );
    perform assert_true(
        (select array_agg(n order by n) from circle_week_days(cid, wk)) = array[1, 2, 3, 4]
            and (select user_id from circle_week_days(cid, wk) where n = 1) = ann,
        'the counted days are not numbered in the order they happened'
    );
    -- The boundary trial is counted once, in the week it falls in: not in both, not in neither.
    perform circle_open_week(cid, wk2);
    perform assert_true(
        (select members from circle_weeks where circle_id = cid and week = wk2) = 3
            and (select count(*) from circle_week_days(cid, wk2)) = 1
            and (select user_id from circle_week_days(cid, wk2)) = cat,
        'the trial at the week boundary was counted in the wrong week, or twice'
    );
    -- Opening a week that is already open changes nothing.
    perform circle_open_week(cid, wk);
    perform assert_true((select count(*) from circle_week_members where circle_id = cid and week = wk) = 2, 'reopening a week rewrote its roster');

    -- A member's days are capped at their share: three days each, however many they train.
    perform circle_test_trial(ann, '2024-01-02 10:00:00+00', true, 'profile');
    perform circle_test_trial(ann, '2024-01-04 10:00:00+00', true, 'profile');
    perform assert_true(
        (select count(*) from circle_week_days(cid, wk) where user_id = ann) = 3
            and (select count(*) from circle_week_days(cid, wk)) = 4
            and not exists (select 1 from circle_week_days(cid, wk) where user_id = ann and day = '2024-01-07'),
        'one lifter carried more than their share, or the cap kept the latest days instead of the earliest'
    );
    -- A member who left counts up to the moment they left and no further.
    update circle_week_members set left_at = '2024-01-02 12:00:00+00' where circle_id = cid and week = wk and user_id = ann;
    perform assert_true(
        (select count(*) from circle_week_days(cid, wk) where user_id = ann) = 2,
        'days after a member left still counted for them'
    );
    update circle_week_members set left_at = null where circle_id = cid and week = wk and user_id = ann;

    -- Settlement: Bob trains his share too, so the six-day goal is met by exactly the six days.
    perform circle_test_trial(bob, '2024-01-05 09:00:00+00', true, 'private');
    perform circle_test_trial(bob, '2024-01-06 09:00:00+00', true, 'private');
    perform circle_settle_week(cid, wk);
    perform assert_true(
        (select met from circle_weeks where circle_id = cid and week = wk)
            and (select total from circle_weeks where circle_id = cid and week = wk) = 6
            and (select settled_at from circle_weeks where circle_id = cid and week = wk) is not null
            and (select days from circle_week_members where circle_id = cid and week = wk and user_id = ann) = 3
            and (select days from circle_week_members where circle_id = cid and week = wk and user_id = bob) = 3,
        'a week in which every member trained their share did not settle as met'
    );
    -- Settled once: more trials and another settle leave the record exactly as it was.
    settled := (select settled_at from circle_weeks where circle_id = cid and week = wk);
    perform circle_test_trial(bob, '2024-01-07 09:00:00+00', true, 'private');
    perform circle_settle_week(cid, wk);
    perform assert_true(
        (select settled_at from circle_weeks where circle_id = cid and week = wk) = settled
            and (select total from circle_weeks where circle_id = cid and week = wk) = 6,
        'a settled week was settled again'
    );
    -- A week one member short is not met.
    perform circle_settle_week(cid, wk2);
    perform assert_true(
        (select met from circle_weeks where circle_id = cid and week = wk2) is false
            and (select total from circle_weeks where circle_id = cid and week = wk2) = 1,
        'a week with one lifter''s one day settled as met'
    );

    -- The future never counts: a trial stamped half a day ahead leaves the current week's count alone.
    perform circle_open_week(cid, cur);
    select count(*) into before_n from circle_week_days(cid, cur);
    perform circle_test_trial(ann, now() + interval '12 hours', true, 'profile');
    perform assert_true(
        (select count(*) from circle_week_days(cid, cur)) = before_n,
        'a trial stamped in the future counted toward the week'
    );
    delete from sessions where user_id = ann and completed_at > now();

    -- Parity: each viewer reads the same total and the same per-member days for the current
    -- week, whether the trials behind them are public, friends-only or private, and whether or
    -- not the viewer may see the member's profile. The week was opened above with all three on
    -- the roster (Cat joined weeks before it).
    perform circle_test_trial(ann, ws0, true, 'profile');
    perform circle_test_trial(bob, ws0, true, 'private');
    perform circle_test_trial(cat, ws0, true, 'friends');
    foreach v in array array[ann::text, bob::text, cat::text] loop
        perform assert_true(
            value_as(v::uuid, 'select circle_total from my_circle()') = '3'
                and value_as(v::uuid, 'select members->0->>''days_this_week'' from my_circle()') = '1'
                and value_as(v::uuid, 'select members->1->>''days_this_week'' from my_circle()') = '1'
                and value_as(v::uuid, 'select members->2->>''days_this_week'' from my_circle()') = '1',
            'a viewer read a different total or per-member breakdown for the same week'
        );
    end loop;

    delete from sessions where user_id in (ann, bob, cat);
    perform must_run(cat, 'select public.leave_circle()', 'cat could not leave');
    perform must_run(bob, 'select public.leave_circle()', 'bob could not leave');
    perform must_run(ann, 'select public.leave_circle()', 'ann could not leave');
    delete from auth.users where id in (ann, bob, cat);
end $cnt$;

-- ------------------------------------------------------- circle safety (schema 27)
do $sf$
declare
    kay  uuid := 'a5588888-0000-4000-8000-000000000001';
    lou  uuid := 'a5588888-0000-4000-8000-000000000002';
    mac  uuid := 'a5588888-0000-4000-8000-000000000003';
    code text;
    circle uuid;
begin
    perform assert_true(
        to_regclass('public.circle_members_circle_joined_idx') is not null
            and to_regclass('public.circles_owner_idx') is not null,
        'the roster or owner index is missing'
    );
    perform assert_true(
        exists (select 1 from pg_constraint where conname = 'circles_name_trimmed'),
        'the trimmed-name check is missing'
    );

    perform sign_up(kay, '{"display_name": "Kayden"}');
    perform sign_up(lou, '{"display_name": "Louis"}');
    perform sign_up(mac, '{"display_name": "Mackenzie"}');
    perform must_run(kay, 'select public.create_circle(''Keeper Test'')', 'the handover fixture could not form a circle');
    code := value_as(kay, 'select code from my_circle()');
    perform assert_true(value_as(lou, format('select public.join_circle(%L)', code)) = 'joined', 'the handover fixture could not join');
    perform assert_true(value_as(mac, format('select public.join_circle(%L)', code)) = 'joined', 'the handover fixture could not join');
    update circle_members set joined_at = now() - interval '3 days' where user_id = kay;
    update circle_members set joined_at = now() - interval '2 days' where user_id = lou;
    update circle_members set joined_at = now() - interval '1 day' where user_id = mac;
    circle := (select circle_id from circle_members where user_id = kay);

    -- The Keeper's account goes (the cascade path, e.g. from the dashboard):
    -- the circle survives and the longest-standing member holds the keys.
    delete from auth.users where id = kay;
    perform assert_true(
        exists (select 1 from circles where id = circle)
            and (select owner_id from circles where id = circle) = lou
            and (select count(*) from circle_members where circle_id = circle) = 2,
        'deleting the Keeper took the circle, or did not hand it to the longest-standing member'
    );

    -- delete_my_account() leaves first: the new Keeper deletes theirs and the
    -- keys pass on again.
    perform must_run(lou, 'select public.delete_my_account()', 'the Keeper could not delete their account');
    perform assert_true(
        (select owner_id from circles where id = circle) = mac
            and (select count(*) from circle_members where circle_id = circle) = 1,
        'delete_my_account did not hand the circle over'
    );

    -- The last member's account ends the circle.
    perform must_run(mac, 'select public.delete_my_account()', 'the last member could not delete their account');
    perform assert_true(
        not exists (select 1 from circles where id = circle),
        'a circle outlived its last member''s account'
    );
end $sf$;

-- ------------------------------------------------------- circle weeks: settlement, bonus, farming
-- The weekly bonus must be settled once on the server, the same for every
-- member, and impossible to collect by shuffling membership. Every week here
-- is relative to the current one, from fixtures backdated the way real time
-- would have left them, so nothing depends on the day the suite runs. The
-- weeks used for settlement are at least two back: a closed week settles a
-- day after it closes, so the previous one may or may not be due yet.
do $wk$
declare
    ava uuid := 'a55aaaaa-0000-4000-8000-000000000001';
    ben uuid := 'a55aaaaa-0000-4000-8000-000000000002';
    cy  uuid := 'a55aaaaa-0000-4000-8000-000000000003';
    dee uuid := 'a55aaaaa-0000-4000-8000-000000000004';
    eli uuid := 'a55aaaaa-0000-4000-8000-000000000005';
    fay uuid := 'a55aaaaa-0000-4000-8000-000000000006';
    gus uuid := 'a55aaaaa-0000-4000-8000-000000000007';
    ws0 timestamptz := circle_week_start(now());
    ws1 timestamptz := circle_week_start(now()) - interval '7 days';
    ws2 timestamptz := circle_week_start(now()) - interval '14 days';
    ws3 timestamptz := circle_week_start(now()) - interval '21 days';
    cur date := (circle_week_start(now()) at time zone 'utc')::date;
    cid uuid;
    solo uuid;
    gone uuid;
    code text;
    k int;
    v text;
    settled timestamptz;
begin
    perform sign_up(ava, '{"display_name": "Avalon"}');
    perform sign_up(ben, '{"display_name": "Benedict"}');
    perform sign_up(cy,  '{"display_name": "Cyrus"}');
    perform sign_up(dee, '{"display_name": "Delphine"}');
    perform sign_up(eli, '{"display_name": "Elio"}');
    perform sign_up(fay, '{"display_name": "Fabian"}');
    perform sign_up(gus, '{"display_name": "Gustav"}');
    update profiles set visibility = 'public' where id in (ava, ben, cy, dee, eli, fay, gus);

    -- A circle of three that has been going for five weeks.
    perform must_run(ava, 'select public.create_circle(''Week Ring'')', 'the weeks fixture could not form a circle');
    cid := (select circle_id from circle_members where user_id = ava);
    code := (select invite_code from circles where id = cid);
    perform assert_true(value_as(ben, format('select public.join_circle(%L)', code)) = 'joined', 'ben could not join');
    perform assert_true(value_as(cy, format('select public.join_circle(%L)', code)) = 'joined', 'cy could not join');
    update circles set created_at = ws0 - interval '5 weeks' where id = cid;
    update circle_members set joined_at = ws0 - interval '5 weeks' where circle_id = cid;

    -- Three weeks back: all three trained three days. Two back: the same, and Ava
    -- trained a fourth day. Last week: Cy did not train.
    foreach v in array array[ava::text, ben::text, cy::text] loop
        for k in 0..2 loop
            perform circle_test_trial(v::uuid, ws3 + make_interval(days => k, hours => 10), true, 'profile');
            perform circle_test_trial(v::uuid, ws2 + make_interval(days => k, hours => 10), true, 'profile');
            if v::uuid <> cy then
                perform circle_test_trial(v::uuid, ws1 + make_interval(days => k, hours => 10), true, 'profile');
            end if;
        end loop;
    end loop;
    perform circle_test_trial(ava, ws2 + interval '3 days 10 hours', true, 'profile');

    -- The first read after the weeks closed settles them, for everyone.
    perform value_as(ava, 'select id from my_circle()');
    perform assert_true(
        (select met from circle_weeks where circle_id = cid and week = cur - 21)
            and (select met from circle_weeks where circle_id = cid and week = cur - 14)
            and (select members from circle_weeks where circle_id = cid and week = cur - 14) = 3
            and (select goal from circle_weeks where circle_id = cid and week = cur - 14) = 9
            and (select total from circle_weeks where circle_id = cid and week = cur - 14) = 9
            and (select days from circle_week_members where circle_id = cid and week = cur - 14 and user_id = ava) = 3,
        'weeks in which every member trained their share did not settle as met (or Ava''s fourth day counted)'
    );
    perform assert_true(
        not exists (select 1 from circle_weeks where circle_id = cid and week < cur - 21 and met)
            and (select met from circle_weeks where circle_id = cid and week = cur - 35) is false
            and (select members from circle_weeks where circle_id = cid and week = cur - 35) = 0,
        'a week with nobody on it settled as met, or the circle''s first week had a roster'
    );
    perform assert_true(
        (select met is not true from circle_weeks where circle_id = cid and week = cur - 7),
        'a week one member short of their share was met'
    );
    perform assert_true(
        value_as(ava, 'select weeks_met from my_circle()') = '2'
            and value_as(ben, 'select weeks_met from my_circle()') = '2',
        'weeks met is not the number of weeks settled as met, the same for every member'
    );
    -- The same answer for everyone, settled once.
    settled := (select settled_at from circle_weeks where circle_id = cid and week = cur - 14);
    perform value_as(ben, 'select id from my_circle()');
    perform value_as(cy, 'select id from my_circle()');
    perform assert_true(
        (select settled_at from circle_weeks where circle_id = cid and week = cur - 14) = settled,
        'another member''s read settled the week again'
    );

    -- The bonus: from the settled record, for the weeks that closed most recently, with
    -- the lifter's own counted days. Three weeks back is out of reach; two back is owed.
    foreach v in array array[ava::text, ben::text, cy::text] loop
        perform assert_true(
            value_as(v::uuid, 'select count(*) from circle_bonuses()') = '1'
                and value_as(v::uuid, 'select week::text from circle_bonuses()') = (cur - 14)::text
                and value_as(v::uuid, 'select days from circle_bonuses()') = '3'
                and value_as(v::uuid, 'select circle_name from circle_bonuses()') = 'Week Ring',
            'the settled week did not owe each rostered member their bonus exactly once'
        );
    end loop;

    -- Joining a circle that has already met its goal pays nothing: Dee was not on any roster.
    perform assert_true(value_as(dee, format('select public.join_circle(%L)', code)) = 'joined', 'dee could not join');
    perform assert_true(
        value_as(dee, 'select count(*) from circle_bonuses()') = '0',
        'a lifter who joined a circle that had met its goal was paid for it'
    );

    -- This week: Ava and Cy trained, and so did Dee, who joined this week and so counts from
    -- next Monday: the roster the week opened with is Ava, Ben and Cy.
    perform circle_test_trial(ava, ws0, true, 'profile');
    perform circle_test_trial(cy, ws0, true, 'profile');
    perform circle_test_trial(dee, now(), true, 'profile');
    perform assert_true(
        value_as(ava, 'select circle_total from my_circle()') = '2'
            and value_as(dee, 'select circle_total from my_circle()') = '2'
            and value_as(ava, 'select roster from my_circle()') = '3'
            and value_as(ava, 'select goal from my_circle()') = '9'
            and value_as(dee, format('select m->>''counts'' from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L', dee::text)) = 'false'
            and value_as(dee, format('select m->>''days_this_week'' from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L', dee::text)) = '1',
        'a lifter who joined this week counted toward its goal, or the roster is not the one the week opened with'
    );

    -- A member who leaves mid-week still counts for the week (up to the moment they left).
    perform must_run(cy, 'select public.leave_circle()', 'cy could not leave');
    perform assert_true(
        value_as(ava, 'select circle_total from my_circle()') = '2'
            and value_as(ava, 'select roster from my_circle()') = '3'
            and value_as(ava, 'select goal from my_circle()') = '9'
            and value_as(ava, 'select jsonb_array_length(members) from my_circle()') = '3'
            and (select left_at from circle_week_members where circle_id = cid and week = cur and user_id = cy) is not null,
        'a member who left mid-week took their days, or the week''s goal, with them'
    );
    -- Trials after leaving do not count, and leaving does not lose last week's bonus.
    perform circle_test_trial(cy, now(), true, 'profile');
    perform assert_true(
        value_as(ava, 'select circle_total from my_circle()') = '2',
        'a trial sealed after leaving counted for the circle'
    );
    perform assert_true(
        value_as(cy, 'select count(*) from circle_bonuses()') = '1',
        'a lifter who left a circle straight after a met week could not collect it'
    );
    -- Rejoining does not put them back on the roster, nor back in the week.
    perform assert_true(value_as(cy, format('select public.join_circle(%L)', code)) = 'joined', 'cy could not rejoin');
    perform assert_true(
        value_as(ava, 'select circle_total from my_circle()') = '2'
            and value_as(ava, 'select roster from my_circle()') = '3'
            and value_as(cy, format('select m->>''counts'' from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L', cy::text)) = 'false',
        'leaving and rejoining put a lifter back into a week they had already left'
    );

    -- A circle of one never has a goal and never pays, however much its member trains.
    perform must_run(eli, 'select public.create_circle(''Solo Ring'')', 'eli could not form a circle');
    solo := (select circle_id from circle_members where user_id = eli);
    update circles set created_at = ws0 - interval '5 weeks' where id = solo;
    update circle_members set joined_at = ws0 - interval '5 weeks' where circle_id = solo;
    for k in 0..6 loop
        perform circle_test_trial(eli, ws2 + make_interval(days => k, hours => 10), true, 'profile');
    end loop;
    perform value_as(eli, 'select id from my_circle()');
    perform assert_true(
        (select members from circle_weeks where circle_id = solo and week = cur - 14) = 1
            and (select total from circle_weeks where circle_id = solo and week = cur - 14) = 3
            and (select met from circle_weeks where circle_id = solo and week = cur - 14) is false
            and value_as(eli, 'select goal from my_circle()') = '0'
            and value_as(eli, 'select count(*) from circle_bonuses()') = '0',
        'a circle of one was given a goal, met it, or paid its member'
    );
    -- Leaving it and joining another circle the same week is not a second chance at a bonus.
    perform must_run(eli, 'select public.leave_circle()', 'eli could not leave');
    perform assert_true(value_as(eli, format('select public.join_circle(%L)', code)) = 'joined', 'eli could not join');
    perform assert_true(
        value_as(eli, 'select count(*) from circle_bonuses()') = '0'
            and value_as(eli, format('select m->>''counts'' from my_circle(), jsonb_array_elements(members) m where m->>''user_id'' = %L', eli::text)) = 'false',
        'a lifter who switched circles was paid, or put on the new circle''s roster, in the week they arrived'
    );

    -- The Keeper cannot move this week's goal. A change parks for next week and
    -- is applied when that week opens; setting the current value clears it.
    perform must_run(ava, 'select public.set_circle_goal(1)', 'the Keeper could not set the target');
    perform assert_true(
        value_as(ava, 'select per_member from my_circle()') = '3'
            and value_as(ava, 'select goal from my_circle()') = '9'
            and value_as(ava, 'select pending_per_member from my_circle()') = '1',
        'lowering the target changed this week''s goal'
    );
    perform must_run(ava, 'select public.set_circle_goal(5)', 'the Keeper could not change the target');
    -- Next week opens: simulate it by taking this week's record away and reading again.
    delete from circle_weeks where circle_id = cid and week = cur;
    perform assert_true(
        value_as(ava, 'select per_member from my_circle()') = '5'
            and value_as(ava, 'select pending_per_member is null from my_circle()') = 'true'
            and value_as(ava, 'select roster from my_circle()') = '2'
            and value_as(ava, 'select goal from my_circle()') = '10',
        'a parked target did not apply when the week opened, or the new goal is not target x roster'
    );

    -- A lifter whose account is deleted while the week is being opened must not break it:
    -- the roster is made from the members who are still there.
    perform must_run(fay, 'select public.create_circle(''Gone Ring'')', 'fay could not form a circle');
    gone := (select circle_id from circle_members where user_id = fay);
    perform assert_true(
        value_as(gus, format('select public.join_circle(%L)', (select invite_code from circles where id = gone))) = 'joined',
        'gus could not join'
    );
    update circle_members set joined_at = ws0 - interval '2 weeks' where circle_id = gone;
    delete from circle_weeks where circle_id = gone;
    delete from auth.users where id = fay;
    perform assert_true(
        (select owner_id from circles where id = gone) = gus
            and (select members from circle_weeks where circle_id = gone and week = cur) = 1,
        'deleting an account while its week was being opened broke the handover or put a ghost on the roster'
    );

    delete from sessions where user_id in (ava, ben, cy, dee, eli, fay, gus);
    delete from auth.users where id in (ava, ben, cy, dee, eli, fay, gus);
    -- Retained bonus evidence has no personal data after every roster account is erased.
    delete from circle_weeks w where not exists (
        select 1 from circle_week_members wm where wm.circle_id = w.circle_id and wm.week = w.week)
        and not exists (select 1 from circles c where c.id = w.circle_id);
    perform assert_true(
        (select count(*) from circles) = 0
            and (select count(*) from circle_weeks) = 0
            and (select count(*) from circle_week_members) = 0,
        'circle fixtures survived the teardown'
    );
end $wk$;

-- ------------------------------------------------------ owner-only web data
do $web$
declare
    owner_id uuid := 'a5500000-0000-4000-8000-0000000000c1';
    ally uuid := 'a5500000-0000-4000-8000-0000000000c2';
    stranger uuid := 'a5500000-0000-4000-8000-0000000000c3';
    owner_session uuid := 'a5577777-0000-4000-8000-000000000001';
    ally_session uuid := 'a5577777-0000-4000-8000-000000000002';
    imported uuid := 'a5577777-0000-4000-8000-000000000003';
    foreign_import uuid := 'a5577777-0000-4000-8000-000000000004';
    t text;
    reader uuid;
    feed_before text;
    inbox_before text;
    days_before text;
    events_before bigint;
begin
    delete from auth.users where id in (owner_id, ally, stranger);
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated',
           'web-' || right(u::text, 2) || '@m.test', '', now(), now()
    from unnest(array[owner_id, ally, stranger]) u;
    update profiles set visibility = 'public' where id in (owner_id, ally, stranger);
    insert into friendships (requester_id, addressee_id, accepted) values (owner_id, ally, true);
    insert into sessions (id, user_id, local_id, label, started_at, completed_at, audience)
    values (owner_session, owner_id, 1, 'Pull', now() - interval '2 hours', now() - interval '1 hour', 'profile'),
           (ally_session, ally, 1, 'Push', now() - interval '2 hours', now() - interval '1 hour', 'profile'),
           ('a5577777-0000-4000-8000-000000000005', owner_id, 2, 'Legs', now() - interval '4 hours', now() - interval '3 hours', 'profile');
    insert into session_sets (session_id, exercise_name, set_index, reps, done)
    values (owner_session, 'Pull-up', 0, 8, true), (ally_session, 'Dip', 0, 8, true);

    perform must_run(owner_id, format('insert into session_set_details (user_id, session_id, exercise_name, set_index, kind, rpe) values (%L,%L,''Pull-up'',0,''working'',8)', owner_id, owner_session), 'owner cannot insert set details');
    perform must_run(owner_id, format('insert into imported_sessions (id,user_id,local_id,label,started_at) values (%L,%L,1,''Import'',now())', imported, owner_id), 'owner cannot insert imported session');
    perform must_run(owner_id, format('insert into imported_session_sets (id,user_id,session_id,exercise_name,set_index) values (gen_random_uuid(),%L,%L,''Pull-up'',0)', owner_id, imported), 'owner cannot insert imported set');
    perform must_run(owner_id, format('insert into web_snapshots (user_id,version,snapshot,content_hash,size_bytes) values (%L,1,''{}'',''hash'',2)', owner_id), 'owner cannot insert snapshot');
    perform must_run(ally, format('insert into imported_sessions (id,user_id,local_id,label,started_at) values (%L,%L,1,''Foreign'',now())', foreign_import, ally), 'ally cannot insert imported session');
    -- Only the owner can remove a snapshot: the grant exists, anon has none, and an ally's or stranger's delete
    -- of the owner's row removes nothing.
    perform assert_true(has_table_privilege('authenticated', 'public.web_snapshots', 'delete')
        and not has_table_privilege('anon', 'public.web_snapshots', 'delete'), 'snapshot delete grant missing or open to anon');
    perform must_run(ally, format('delete from web_snapshots where user_id = %L', owner_id), 'ally snapshot delete should be a no-op');
    perform must_run(stranger, format('delete from web_snapshots where user_id = %L', owner_id), 'stranger snapshot delete should be a no-op');
    perform assert_true(exists (select 1 from web_snapshots where user_id = owner_id), 'ally or stranger deleted the owner snapshot');
    perform must_run(owner_id, format('delete from web_snapshots where user_id = %L', owner_id), 'owner cannot delete own snapshot');
    perform assert_true(not exists (select 1 from web_snapshots where user_id = owner_id), 'owner snapshot delete removed nothing');
    perform must_run(owner_id, format('insert into web_snapshots (user_id,version,snapshot,content_hash,size_bytes) values (%L,1,''{}'',''hash'',2)', owner_id), 'owner cannot restore snapshot fixture');

    foreach t in array array['session_set_details','imported_sessions','imported_session_sets','web_snapshots'] loop
        perform assert_true(value_as(owner_id, format('select count(*) from %I where user_id = %L', t, owner_id))::int = 1,
            format('owner cannot read own %s', t));
        foreach reader in array array[ally, stranger] loop
            perform assert_true(value_as(reader, format('select count(*) from %I where user_id = %L', t, owner_id))::int = 0,
                format('ally or stranger reads owner %s', t));
        end loop;
        perform assert_true(not has_table_privilege('anon', 'public.' || t, 'select')
            and not has_table_privilege('anon', 'public.' || t, 'insert')
            and not has_table_privilege('anon', 'public.' || t, 'update')
            and not has_table_privilege('anon', 'public.' || t, 'delete')
            and refused_as_anon(format('select * from %I', t), array['42501']),
            format('anon can access %s', t));
    end loop;
    perform assert_true(refused_as_anon(format('insert into web_snapshots (user_id,version,snapshot,content_hash,size_bytes) values (%L,1,''{}'',''hash'',2)', stranger), array['42501']), 'anon can write a snapshot');
    perform assert_true(refused_as(owner_id, format('insert into imported_sessions (user_id,local_id,label,started_at) values (%L,2,''Forged'',now())', ally), array['42501']), 'can write another user''s import');
    perform assert_true(refused_as(owner_id, format('insert into session_set_details (user_id,session_id,exercise_name,set_index) values (%L,%L,''Dip'',0)', owner_id, ally_session), array['42501']), 'can attach own details to another user''s session');
    perform assert_true(refused_as(owner_id, format('insert into imported_session_sets (id,user_id,session_id,exercise_name,set_index) values (gen_random_uuid(),%L,%L,''Dip'',0)', owner_id, foreign_import), array['42501']), 'can attach own set to another user''s import');
    perform assert_true(refused_as(owner_id, format('update imported_session_sets set session_id = %L where user_id = %L', foreign_import, owner_id), array['42501']), 'can move a set to another user''s import');
    perform assert_true(refused_as_anon(format('insert into session_set_details (user_id,session_id,exercise_name,set_index) values (%L,%L,''Pull-up'',0)', owner_id, owner_session), array['42501'])
        and refused_as_anon(format('insert into imported_sessions (user_id,local_id,label,started_at) values (%L,3,''Anon'',now())', owner_id), array['42501'])
        and refused_as_anon(format('insert into imported_session_sets (id,user_id,session_id,exercise_name,set_index) values (gen_random_uuid(),%L,%L,''Anon'',0)', owner_id, imported), array['42501']),
        'anon can insert web data');
    perform assert_true(refused_as(owner_id, format('insert into session_set_details (user_id,session_id,exercise_name,set_index) values (%L,%L,''Dip'',0)', ally, ally_session), array['42501'])
        and refused_as(owner_id, format('insert into imported_session_sets (id,user_id,session_id,exercise_name,set_index) values (gen_random_uuid(),%L,%L,''Dip'',0)', ally, foreign_import), array['42501'])
        and refused_as(owner_id, format('insert into web_snapshots (user_id,version,snapshot,content_hash,size_bytes) values (%L,1,''{}'',''hash'',2)', ally), array['42501']),
        'can write web data under another user');
    perform assert_true(refused_as(owner_id, format('update session_set_details set session_id = %L, exercise_name = ''Dip'' where user_id = %L', ally_session, owner_id), array['42501']), 'can move details to another user''s session');
    perform assert_true(refused_as(owner_id, format('update session_set_details set kind = ''x'' where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update session_set_details set rpe = 4 where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update session_set_details set rpe = 11 where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update web_snapshots set size_bytes = 4194305 where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update web_snapshots set snapshot = to_jsonb(repeat(''x'', 8388607)), size_bytes = 2 where user_id = %L', owner_id), array['23514']),
        'invalid detail or oversized snapshot accepted');
    perform must_run(owner_id, format('update web_snapshots set snapshot = to_jsonb(repeat(''x'', 4194302)), size_bytes = 4194304 where user_id = %L', owner_id), 'a snapshot exactly at the 4 MiB limit was rejected');
    -- The phone measures the jsonb text form and sends at most 4 MiB of it, so the server's own bound on that
    -- text sits above the declared size, up to 8 MiB.
    perform must_run(owner_id, format('update web_snapshots set snapshot = to_jsonb(repeat(''x'', 8388606)), size_bytes = 4194304 where user_id = %L', owner_id), 'a snapshot exactly at the 8 MiB text limit was rejected');
    perform must_run(owner_id, format('update web_snapshots set snapshot = ''{}'', size_bytes = 2 where user_id = %L', owner_id), 'cannot restore snapshot fixture');
    perform assert_true(refused_as(owner_id, format('update imported_session_sets set kind = ''x'' where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update imported_session_sets set rpe = 4 where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update imported_session_sets set rpe = 11 where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update imported_session_sets set reps = -1 where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update imported_session_sets set exercise_name = repeat(''x'',65) where user_id = %L', owner_id), array['23514'])
        and refused_as(owner_id, format('update imported_sessions set label = repeat(''x'',81) where user_id = %L', owner_id), array['23514']),
        'invalid imported session or set accepted');
    perform assert_true(not exists (select 1 from pg_proc p join pg_namespace n on n.oid = p.pronamespace
        where n.nspname = 'public' and p.prosrc ~* '(imported_session|session_set_details|web_snapshots)')
        and not exists (select 1 from pg_views where schemaname = 'public' and definition ~* '(imported_session|session_set_details|web_snapshots)'),
        'a public function or view reads the owner-only web tables');
    -- (select auth.uid()) is planned once per statement; a bare auth.uid() is called for every row.
    perform assert_true(exists (select 1 from pg_policies where schemaname = 'public' and tablename = 'web_snapshots')
        and not exists (select 1 from pg_policies
            where schemaname = 'public'
              and tablename in ('session_set_details', 'imported_sessions', 'imported_session_sets', 'web_snapshots')
              and regexp_count(coalesce(qual, '') || ' ' || coalesce(with_check, ''), 'auth\.uid\(\)')
                  <> regexp_count(coalesce(qual, '') || ' ' || coalesce(with_check, ''), 'SELECT auth\.uid\(\)')),
        'a web table policy calls auth.uid() per row');

    -- A circle and a reply make the observations non-vacuous.
    perform must_run(owner_id, 'select create_circle(''Web fixture'')', 'cannot create fixture circle');
    perform must_run(ally, format('select join_circle(%L)', (select invite_code from circles where circles.owner_id = 'a5500000-0000-4000-8000-0000000000c1')), 'cannot join fixture circle');
    perform assert_true((select count(*) from circle_members where user_id in (owner_id, ally)) = 2, 'fixture circle does not contain both lifters');
    insert into session_comments (session_id, user_id, body) values (ally_session, owner_id, 'fixture');
    feed_before := value_as(ally, format('select coalesce(string_agg(session_id::text, '','' order by completed_at desc, session_id), '''') from public_feed where user_id = %L', owner_id));
    inbox_before := value_as(ally, 'select count(*) from my_inbox()');
    select coalesce(string_agg(day::text || ':' || at::text, ',' order by day), '') into days_before
    from circle_member_days(owner_id, now() - interval '7 days', now() + interval '1 day');
    select count(*) into events_before from circle_events;
    perform assert_true(array_length(string_to_array(feed_before, ','), 1) = 2 and inbox_before::int > 0 and days_before <> '', 'repush fixtures are empty');
    perform must_run(owner_id, format('insert into sessions (id,user_id,local_id,label,started_at,completed_at,audience) select id,user_id,local_id,label,started_at,completed_at,audience from sessions where id = %L on conflict (user_id,local_id) do update set label = excluded.label', owner_session), 'session repush failed');
    perform must_run(owner_id, format('insert into session_sets (session_id,exercise_name,set_index,reps,done) values (%L,''Pull-up'',0,8,true) on conflict (session_id,exercise_name,set_index) do update set reps = excluded.reps, done = excluded.done', owner_session), 'set repush failed');
    perform assert_true(feed_before = value_as(ally, format('select coalesce(string_agg(session_id::text, '','' order by completed_at desc, session_id), '''') from public_feed where user_id = %L', owner_id))
        and inbox_before = value_as(ally, 'select count(*) from my_inbox()')
        and days_before = (select coalesce(string_agg(day::text || ':' || at::text, ',' order by day), '') from circle_member_days(owner_id, now() - interval '7 days', now() + interval '1 day'))
        and events_before = (select count(*) from circle_events),
        'repush changed feed order, inbox, circle days or circle events');

    perform must_run(owner_id, 'select delete_my_account()', 'owner cannot erase account');
    perform assert_true(not exists (select 1 from session_set_details where user_id = owner_id)
        and not exists (select 1 from imported_sessions where user_id = owner_id)
        and not exists (select 1 from imported_session_sets where user_id = owner_id)
        and not exists (select 1 from web_snapshots where user_id = owner_id),
        'account deletion left web data behind');
    delete from auth.users where id in (ally, stranger);
    perform set_config('probe.uid', '', true);
end $web$;

-- ------------------------------------------------------ friend-safe feed card
do $feed$
declare
    owner_id uuid := 'a5500000-0000-4000-8000-0000000000d1';
    ally uuid := 'a5500000-0000-4000-8000-0000000000d2';
    stranger uuid := 'a5500000-0000-4000-8000-0000000000d3';
    blocked uuid := 'a5500000-0000-4000-8000-0000000000d4';
    s_profile uuid := 'a5588888-0000-4000-8000-000000000001';
    s_friends uuid := 'a5588888-0000-4000-8000-000000000002';
    s_private uuid := 'a5588888-0000-4000-8000-000000000003';
    cols text;
    feed_before text;
    inbox_before text;
    days_before text;
    events_before bigint;
begin
    delete from auth.users where id in (owner_id, ally, stranger, blocked);
    insert into auth.users (instance_id, id, aud, role, email, encrypted_password, created_at, updated_at)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated',
           'card-' || right(u::text, 2) || '@m.test', '', now(), now()
    from unnest(array[owner_id, ally, stranger, blocked]) u;
    update profiles set visibility = 'public' where id in (owner_id, ally, stranger, blocked);
    insert into friendships (requester_id, addressee_id, accepted) values (owner_id, ally, true);
    insert into blocks (blocker_id, blocked_id) values (owner_id, blocked);
    insert into sessions (id, user_id, local_id, label, started_at, completed_at, audience, feed_card)
    values (s_profile, owner_id, 1, 'Pull', now() - interval '2 hours', now() - interval '1 hour', 'profile', '{"v":1,"hardSets":9}'),
           (s_friends, owner_id, 2, 'Push', now() - interval '4 hours', now() - interval '3 hours', 'friends', '{"v":1,"hardSets":7}'),
           (s_private, owner_id, 3, 'Legs', now() - interval '6 hours', now() - interval '5 hours', 'private', '{"v":1,"hardSets":5}');
    insert into session_sets (session_id, exercise_name, set_index, reps, done)
    values (s_profile, 'Pull-up', 0, 8, true), (s_friends, 'Dip', 0, 8, true);

    -- feedCardFollowsTheSessionsAudience
    perform assert_true(
        value_as(ally, format('select count(*) from sessions where user_id = %L and feed_card is not null', owner_id))::int = 2
        and value_as(ally, format('select count(*) from public_feed where user_id = %L and feed_card is not null', owner_id))::int = 2,
        'an ally cannot read the cards of the profile and friends workouts');
    perform assert_true(
        value_as(stranger, format('select count(*) from sessions where user_id = %L and feed_card is not null', owner_id))::int = 1
        and value_as(stranger, format('select feed_card ->> ''hardSets'' from public_feed where user_id = %L and feed_card is not null', owner_id)) = '9',
        'a stranger reads more or less than the profile workout card');
    perform assert_true(
        value_as(owner_id, format('select count(*) from sessions where id = %L and feed_card is not null', s_private))::int = 1
        and value_as(ally, format('select count(*) from sessions where id = %L', s_private))::int = 0
        and value_as(stranger, format('select count(*) from public_feed where session_id = %L', s_private))::int = 0,
        'a private workout card is readable by someone but its owner');
    perform assert_true(
        value_as(blocked, format('select count(*) from sessions where user_id = %L', owner_id))::int = 0
        and value_as(blocked, format('select count(*) from public_feed where user_id = %L', owner_id))::int = 0,
        'a blocked lifter reads the owner''s cards');

    -- ownerWritesOwnFeedCardOnly
    perform must_run(owner_id, format('update sessions set feed_card = ''{"v":1,"hardSets":10}'' where id = %L', s_profile), 'owner cannot write own feed card');
    perform assert_true(value_as(owner_id, format('select feed_card ->> ''hardSets'' from sessions where id = %L', s_profile)) = '10', 'owner card write did not land');
    perform refusal(ally, format('update sessions set feed_card = ''{"v":1,"hardSets":99}'' where id = %L', s_profile));
    perform assert_true(value_as(owner_id, format('select feed_card ->> ''hardSets'' from sessions where id = %L', s_profile)) = '10', 'an ally rewrote the owner''s feed card');
    perform assert_true(refused_as(stranger, format('insert into sessions (user_id, local_id, label, started_at, feed_card) values (%L, 77, ''x'', now(), ''{"v":1}'')', owner_id), array['42501']),
        'a stranger can insert a session under someone else''s user_id');

    -- feedCardIsBoundedAndShapeChecked
    perform assert_true(
        refused_as(owner_id, format('update sessions set feed_card = ''[1]''::jsonb where id = %L', s_profile), array['23514'])
        and refused_as(owner_id, format('update sessions set feed_card = to_jsonb(''text''::text) where id = %L', s_profile), array['23514'])
        and refused_as(owner_id, format('update sessions set feed_card = jsonb_build_object(''k'', repeat(''x'', 2049)) where id = %L', s_profile), array['23514']),
        'a feed card that is an array, a string or over 2 KiB was accepted');
    perform must_run(owner_id, format('update sessions set feed_card = null where id = %L', s_profile), 'a null feed card was refused');
    perform must_run(owner_id, format('update sessions set feed_card = jsonb_build_object(''k'', repeat(''x'', 2000)) where id = %L', s_profile), 'a 2 KiB-bounded feed card was refused');
    perform must_run(owner_id, format('update sessions set feed_card = ''{"v":1,"hardSets":9}'' where id = %L', s_profile), 'cannot restore the feed card fixture');

    -- publicFeedKeepsEveryOldColumnInOrder
    select string_agg(column_name, ',' order by ordinal_position) into cols
    from information_schema.columns where table_schema = 'public' and table_name = 'public_feed';
    perform assert_true(
        cols = 'session_id,user_id,display_name,current_title_id,level,label,title,note,completed_at,started_at,xp_awarded,strength_score,'
            'sets_done,reps_done,held_seconds,like_count,liked_by_me,top_movements,best_set,distance_m,hardest_grade,movement_count,'
            'duration_sec,comment_count,reactions,my_reaction,edited_at,current_crest_id,feed_card,attempts_done',
        format('public_feed columns moved or changed: %s', cols));

    -- repushLeavesFeedInboxAndCircleUntouched
    perform must_run(owner_id, 'select create_circle(''Card fixture'')', 'cannot create fixture circle');
    perform must_run(ally, format('select join_circle(%L)', (select invite_code from circles where circles.owner_id = 'a5500000-0000-4000-8000-0000000000d1')), 'cannot join fixture circle');
    insert into session_comments (session_id, user_id, body) values (s_profile, ally, 'fixture');
    feed_before := value_as(ally, format('select coalesce(string_agg(session_id::text, '','' order by completed_at desc, session_id), '''') from public_feed where user_id = %L', owner_id));
    inbox_before := value_as(owner_id, 'select count(*) from my_inbox()');
    select coalesce(string_agg(day::text || ':' || at::text, ',' order by day), '') into days_before
    from circle_member_days(owner_id, now() - interval '7 days', now() + interval '1 day');
    select count(*) into events_before from circle_events;
    perform assert_true(array_length(string_to_array(feed_before, ','), 1) = 2 and inbox_before::int > 0 and days_before <> '', 'card repush fixtures are empty');
    perform must_run(owner_id, format('insert into sessions (id,user_id,local_id,label,started_at,completed_at,audience,feed_card) select id,user_id,local_id,label,started_at,completed_at,audience,feed_card from sessions where id = %L on conflict (user_id,local_id) do update set label = excluded.label, feed_card = excluded.feed_card', s_profile), 'session repush with a card failed');
    perform must_run(owner_id, format('update sessions set feed_card = ''{"v":1,"hardSets":12}'' where id = %L', s_profile), 'card change failed');
    perform assert_true(feed_before = value_as(ally, format('select coalesce(string_agg(session_id::text, '','' order by completed_at desc, session_id), '''') from public_feed where user_id = %L', owner_id))
        and inbox_before = value_as(owner_id, 'select count(*) from my_inbox()')
        and days_before = (select coalesce(string_agg(day::text || ':' || at::text, ',' order by day), '') from circle_member_days(owner_id, now() - interval '7 days', now() + interval '1 day'))
        and events_before = (select count(*) from circle_events),
        'a card repush changed feed order, inbox, circle days or circle events');

    perform must_run(owner_id, 'select delete_my_account()', 'owner cannot erase account');
    delete from auth.users where id in (ally, stranger, blocked);
    perform set_config('probe.uid', '', true);
end $feed$;

-- --------------------------------------------------------- rolling workout XP
-- These identities are independent of the older probes: both positive access
-- and refusals must survive reapplying the baseline or hosted patch.
do $workout_xp$
declare
    owner_id uuid := 'b7330000-0000-4000-8000-000000000001';
    ally uuid := 'b7330000-0000-4000-8000-000000000002';
    stranger uuid := 'b7330000-0000-4000-8000-000000000003';
    ordinary uuid := 'b7332222-0000-4000-8000-000000000001';
    inside_edge uuid := 'b7332222-0000-4000-8000-000000000003';
    n bigint;
    total bigint;
    leader uuid;
begin
    delete from auth.users where id in (owner_id, ally, stranger)
       or id::text like 'b7331111-%';
    insert into auth.users (instance_id,id,aud,role,email,encrypted_password,created_at,updated_at)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated',
           u::text || '@workout-xp.test', '', now(), now()
    from unnest(array[owner_id,ally,stranger]) u;
    insert into profiles (id,display_name,visibility,total_xp) values
        (owner_id,'WindowLeader','friends',1000000),
        (ally,'WindowNewcomer','friends',1000),
        (stranger,'WindowStranger','friends',500)
    on conflict (id) do update set display_name=excluded.display_name,
        visibility=excluded.visibility,total_xp=excluded.total_xp;
    insert into friendships (requester_id,addressee_id,accepted)
    values (owner_id,ally,true);

    -- A hundred inactive public profiles dominate the lifetime population.
    -- They must not prevent an active newcomer entering the recent top 100.
    insert into auth.users (instance_id,id,aud,role,email,encrypted_password,created_at,updated_at)
    select '00000000-0000-0000-0000-000000000000',
        ('b7331111-0000-4000-8000-' || lpad(i::text,12,'0'))::uuid,
        'authenticated','authenticated','window-idle-' || i || '@workout-xp.test','',now(),now()
    from generate_series(1,100) i;
    insert into profiles (id,display_name,visibility,total_xp)
    select ('b7331111-0000-4000-8000-' || lpad(i::text,12,'0'))::uuid,
        'WindowIdle' || i,'public',2000000
    from generate_series(1,100) i
    on conflict (id) do update set display_name=excluded.display_name,
        visibility=excluded.visibility,total_xp=excluded.total_xp;

    insert into sessions (id,user_id,local_id,label,started_at,completed_at,xp_awarded,audience) values
        (ordinary,owner_id,1,'Ordinary',now()-interval '2 hours',now()-interval '1 hour',10,'profile'),
        ('b7332222-0000-4000-8000-000000000002',owner_id,2,'At edge',now()-interval '169 hours',now()-interval '168 hours',5000,'profile'),
        (inside_edge,owner_id,3,'Just inside',now()-interval '169 hours',now()-interval '168 hours'+interval '1 microsecond',20,'profile'),
        ('b7332222-0000-4000-8000-000000000004',owner_id,4,'Just outside',now()-interval '169 hours',now()-interval '168 hours'-interval '1 microsecond',10000,'profile'),
        ('b7332222-0000-4000-8000-000000000005',owner_id,5,'Future',now(),now()+interval '1 hour',20000,'profile'),
        ('b7332222-0000-4000-8000-000000000006',owner_id,6,'Unfinished',now(),null,30000,'profile'),
        ('b7332222-0000-4000-8000-000000000007',owner_id,7,'Private',now()-interval '3 hours',now()-interval '2 hours',90,'private'),
        ('b7332222-0000-4000-8000-000000000008',ally,1,'Newcomer',now()-interval '4 hours',now()-interval '3 hours',200,'profile'),
        ('b7332222-0000-4000-8000-000000000009',stranger,1,'Stranger',now()-interval '4 hours',now()-interval '3 hours',300,'profile');

    perform assert_true(refused_as_anon('select * from workout_xp_leaderboard',array['42501']),
        'rolling XP allows anonymous reads');
    perform set_config('probe.uid',stranger::text,true);
    set local role authenticated;
    select count(*) into n from workout_xp_leaderboard where id=owner_id;
    perform assert_true(n=0,'rolling XP leaks a friends-only profile to a stranger');
    select workout_xp_last_7d into total from workout_xp_leaderboard where id=stranger;
    perform assert_true(total=300,'rolling XP hides the reader from themselves');
    reset role;

    perform set_config('probe.uid',ally::text,true);
    set local role authenticated;
    select workout_xp_last_7d into total from workout_xp_leaderboard where id=owner_id;
    perform assert_true(total=30,'rolling XP hides an accepted friend, leaks private XP, or includes an out-of-window award');
    select sessions_last_7d into n from workout_xp_leaderboard where id=owner_id;
    perform assert_true(n=2,'rolling XP includes unfinished, future or boundary-excluded workouts');
    reset role;

    perform set_config('probe.uid',owner_id::text,true);
    set local role authenticated;
    select workout_xp_last_7d into total from workout_xp_leaderboard where id=owner_id;
    perform assert_true(total=120,'rolling XP loses visible private workouts or miscalculates the elapsed-time boundary');
    select id into leader from workout_xp_leaderboard where id in(owner_id,ally)
      order by workout_xp_last_7d desc,display_name,id limit 1;
    perform assert_true(leader=ally,'rolling XP still prefers account age over recent workout awards');
    select count(*) into n from (select id from leaderboard order by total_xp desc limit 100) old_top where id=ally;
    perform assert_true(n=0,'rolling XP top-100 fixture does not challenge the lifetime population');
    select count(*) into n from (
        select id from workout_xp_leaderboard order by workout_xp_last_7d desc,display_name,id limit 100
    ) recent_top where id=ally;
    perform assert_true(n=1,'rolling XP chooses candidates from the lifetime top 100');
    select count(*) into n from workout_xp_leaderboard where id::text like 'b7331111-%';
    perform assert_true(n=0,'rolling XP fabricates ranked zero rows for inactive profiles');
    reset role;

    update sessions set xp_awarded=15 where id=ordinary;
    perform assert_true(value_as(ally,format('select workout_xp_last_7d from workout_xp_leaderboard where id=%L',owner_id))='35',
        'rolling XP ignores an amended award');
    delete from sessions where id=inside_edge;
    perform assert_true(value_as(ally,format('select workout_xp_last_7d from workout_xp_leaderboard where id=%L',owner_id))='15',
        'rolling XP retains a deleted award');
    insert into sessions (id,user_id,local_id,label,started_at,completed_at,xp_awarded)
        select id,user_id,local_id,label,started_at,completed_at,xp_awarded from sessions where id=ordinary
        on conflict(user_id,local_id) do update set xp_awarded=excluded.xp_awarded;
    perform assert_true(value_as(ally,format('select workout_xp_last_7d from workout_xp_leaderboard where id=%L',owner_id))='15',
        'rolling XP duplicates an idempotent session repush');
    update sessions set completed_at=null where id=ordinary;
    perform assert_true(value_as(ally,format('select count(*) from workout_xp_leaderboard where id=%L',owner_id))='0',
        'rolling XP keeps a reopened workout ranked');
    update sessions set completed_at=now()-interval '1 hour' where id=ordinary;
    perform assert_true(value_as(ally,format('select workout_xp_last_7d from workout_xp_leaderboard where id=%L',owner_id))='15',
        'rolling XP fails to count a resealed workout once');

    delete from auth.users where id in(owner_id,ally,stranger) or id::text like 'b7331111-%';
    perform set_config('probe.uid','',true);
end $workout_xp$;

-- --------------------------------------------------------- schema 34 hardening
do $hardening$
declare
    a uuid := 'b7340000-0000-4000-8000-000000000001';
    b uuid := 'b7340000-0000-4000-8000-000000000002';
    cid uuid;
    cur date := (circle_week_start(now()) at time zone 'utc')::date;
    ws timestamptz := circle_week_start(now()) - interval '14 days';
    sid uuid;
begin
    perform sign_up(a, '{"display_name":"HardeningA"}');
    perform sign_up(b, '{"display_name":"HardeningB"}');
    insert into sessions(user_id,local_id,label,started_at,completed_at)
    values(a,1,'Boundaries',now()-interval '1 hour',now()) returning id into sid;
    perform assert_true(refused_as(a, format(
        'update sessions set started_at = ''1900-01-01'' where id = %L', sid), array['P0001']),
        'an ancient start can poison feed duration casts');
    perform assert_true(refused_as(a, format(
        'update sessions set completed_at = ''1900-01-01'' where id = %L', sid), array['P0001']),
        'an ancient completion is accepted');
    perform must_run(a, format(
        'update sessions set started_at = ''2000-01-01 00:00:00+00'' where id = %L', sid),
        'the supported timestamp boundary is refused');
    perform assert_true(value_as(a, format('select duration_sec from public_feed where session_id = %L', sid))::int > 0,
        'a supported old session cannot be read from the feed');
    perform assert_true(refused_as(a, format(
        'update sessions set xp_awarded = 2147483647 where id = %L', sid), array['23514'])
        and refused_as(a, format('update sessions set xp_awarded = -1 where id = %L', sid), array['23514']),
        'session XP is unbounded or negative');
    perform must_run(a, format('update sessions set xp_awarded = 1000000 where id = %L', sid),
        'the maximum session XP is refused');
    insert into sessions(user_id,local_id,label,started_at,completed_at,xp_awarded)
    select a,100+i,'Weekly cap',now()-interval '1 hour',now(),1000000 from generate_series(1,100) i;
    perform assert_true(value_as(a, format(
        'select workout_xp_last_7d from workout_xp_leaderboard where id = %L', a))::bigint = 100000000,
        'weekly session XP sum exceeds its ceiling');
    perform assert_true(refused_as(a, format(
        'insert into cloud_archives(user_id,archive,size_bytes) values (%L,repeat(''x'',8388609),1)', a), array['23514']),
        'a false client size bypasses the archive payload cap');
    perform must_run(a, format(
        'insert into cloud_archives(user_id,archive,size_bytes) values (%L,repeat(''x'',8388608),8388608)', a),
        'an archive at the byte cap is refused');
    perform assert_true(refused_as(a, format(
        'update cloud_archives set archive = repeat(''é'',4194305), size_bytes = 1 where user_id = %L', a), array['23514']),
        'the archive cap measures characters instead of bytes');

    perform must_run(a, 'select create_circle(''Retained bonuses'')', 'cannot create bonus fixture');
    select circle_id into cid from circle_members where user_id = a;
    perform assert_true(value_as(b, format('select join_circle(%L)', (select invite_code from circles where id = cid))) = 'joined',
        'cannot join bonus fixture');
    insert into circle_weeks(circle_id,week,per_member,members,goal) values(cid,cur-14,1,2,2);
    insert into circle_week_members(circle_id,week,user_id,joined_at,left_at)
    values(cid,cur-14,a,ws-interval '1 day',ws+interval '5 days'),
          (cid,cur-14,b,ws-interval '1 day',ws+interval '7 days');
    perform circle_test_trial(a,ws+interval '1 day 10 hours',true,'profile');
    perform circle_test_trial(b,ws+interval '2 days 10 hours',true,'private');
    perform must_run(a, 'select leave_circle()', 'first member cannot leave');
    perform must_run(b, 'select leave_circle()', 'last member cannot leave');
    perform assert_true(not exists(select 1 from circles where id=cid)
        and (select met from circle_weeks where circle_id=cid and week=cur-14),
        'emptying a circle erased its settled bonus evidence');
    perform assert_true(value_as(a, format(
        'select count(*) from circle_bonuses() where week = %L and days = 1 and circle_name is null', cur-14))='1',
        'a former member cannot collect a deleted circle''s settled bonus');
    -- Replay a week still awaiting settlement when its circle disappeared.
    update circle_weeks set total=null,met=null,settled_at=null where circle_id=cid and week=cur-14;
    update circle_week_members set days=null where circle_id=cid and week=cur-14;
    perform assert_true(value_as(a, format(
        'select count(*) from circle_bonuses() where week = %L and days = 1', cur-14))='1',
        'an orphaned week cannot settle from its frozen goal and roster');
    insert into circle_weeks(circle_id,week,per_member,members,goal) values(cid,cur-21,1,0,0);
    perform must_run(a,'select circle_bonuses()','bonus pruning fails');
    perform assert_true(not exists(select 1 from circle_weeks where circle_id=cid and week=cur-21)
        and exists(select 1 from circle_weeks where circle_id=cid and week=cur-14),
        'deleted-circle bonus evidence is pruned outside, or inside, the collection window');
    delete from auth.users where id in(a,b);
    perform assert_true(not exists(select 1 from circle_week_members where circle_id=cid),
        'erased accounts left personal bonus roster data');
    delete from circle_weeks where circle_id=cid;
    perform set_config('probe.uid','',true);
    raise notice 'SCHEMA 34 HARDENING ASSERTIONS PASSED';
end $hardening$;

drop function if exists assert_true(boolean, text);
drop function if exists refused_as(uuid, text, text[]);
drop function if exists must_run(uuid, text, text);
drop function if exists refusal(uuid, text);
drop function if exists refused_as_anon(text, text[]);
drop function if exists sign_up(uuid, jsonb);
drop function if exists circle_test_trial(uuid, timestamptz, boolean, text);
drop function if exists value_as(uuid, text);
