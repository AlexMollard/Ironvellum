-- supabase/test/reset.sql
-- Test-only destructive fixture. Never paste this into a live or self-hosted
-- project holding data. The backend gate runs it only against throwaway Postgres.
-- It wipes an Ironvellum test project before supabase/migrations/0001_baseline.sql
-- is applied again.
--
-- Test order:  1. supabase/test/reset.sql
--              2. supabase/migrations/0001_baseline.sql

-- WHAT IT DESTROYS. Irreversibly, in one transaction (a failure rolls the whole
-- thing back, so a half-reset is impossible):
--   * EVERY row of auth.users, the owner's own account included. Deleting the
--     identities cascades to profiles and everything keyed on them (workouts,
--     sets, reactions, comments, lift marks, blocks, mutes, inbox, reports) and to
--     cloud_archives, and takes GoTrue's own dependent rows (identities,
--     sessions, refresh tokens) with it. Expect to sign up again.
--   * Every object the baseline creates in the public schema: the sign-up
--     trigger on auth.users, the views, the tables (with their policies,
--     indexes and triggers), the functions and the profile_visibility type.
--
-- WHAT IT LEAVES ALONE. The public schema itself, Supabase's own default
-- grants and roles, every extension, and the rest of auth. The baseline
-- creates no storage buckets or objects, so none are touched.
--
-- FOR WIPING THE DEBUG PROJECT ONLY. The device's Room database is the record
-- of training and is untouched; the cloud is disposable. Never run this against
-- a project holding data anyone cares about.
--
-- Nothing here uses CASCADE, so an object that unexpectedly depends on one of
-- these fails the script loudly instead of being swept away silently.

begin;

-- Identities first: the cascade removes profiles and every table beneath them
-- while their triggers and functions still exist.
delete from auth.users;

-- The capability service owns this private schema and these eight public RPCs.
drop function if exists public.ironvellum_mcp_gateway(text,jsonb);
drop function if exists public.ironvellum_mcp_connections();
drop function if exists public.ironvellum_mcp_revoke_connection(uuid);
drop function if exists public.ironvellum_mcp_drafts_page(integer,text);
drop function if exists public.ironvellum_mcp_drafts(integer);
drop function if exists public.ironvellum_mcp_draft(uuid);
drop function if exists public.ironvellum_mcp_review_draft(uuid,text,text);
drop function if exists public.ironvellum_mcp_consent(uuid,boolean,text[],text);
-- Explicit signatures keep operator functions of the same name intact. Any
-- external view or other unexpected dependency aborts this transaction.
drop function if exists
    ironvellum_mcp.oauth(text,jsonb),
    ironvellum_mcp.run_tool(ironvellum_mcp.grants,text[],text,jsonb),
    ironvellum_mcp.create_draft(ironvellum_mcp.grants,jsonb),
    ironvellum_mcp.workouts(uuid,text,jsonb),
    ironvellum_mcp.workout_page(uuid,timestamptz,text,integer),
    ironvellum_mcp.workout_by_ref(uuid,text),
    ironvellum_mcp.canonical_uuid(text),
    ironvellum_mcp.history(uuid),
    ironvellum_mcp.snapshot(uuid,text),
    ironvellum_mcp.progress(jsonb),
    ironvellum_mcp.project_fields(jsonb,jsonb),
    ironvellum_mcp.leaf(jsonb,text,text),
    ironvellum_mcp.envelope(ironvellum_mcp.drafts),
    ironvellum_mcp.app_owner(),
    ironvellum_mcp.valid_scopes(text[]),
    ironvellum_mcp.intval(jsonb,text,integer,integer),
    ironvellum_mcp.str(jsonb,text,integer,integer),
    ironvellum_mcp.shape(jsonb,text[],text[]),
    ironvellum_mcp.ms(timestamptz),
    ironvellum_mcp.fail(text),
    ironvellum_mcp.ok(jsonb),
    ironvellum_mcp.redirect_ok(text) restrict;
drop table if exists
    ironvellum_mcp.audit, ironvellum_mcp.tokens, ironvellum_mcp.drafts,
    ironvellum_mcp.grants, ironvellum_mcp.requests, ironvellum_mcp.clients,
    ironvellum_mcp.movements, ironvellum_mcp.config restrict;
drop schema if exists ironvellum_mcp restrict;

drop trigger if exists on_auth_user_created on auth.users;

drop view if exists public.lift_board;
drop view if exists public.public_feed;
drop view if exists public.shadow_board;
drop view if exists public.leaderboard;
drop view if exists public.workout_xp_leaderboard;

-- The circle RPCs return the `circles` row type (create_circle), so they must
-- go before the tables or the drop is refused on the dependency.
drop function if exists public.kick_circle_member(uuid);
drop function if exists public.rotate_circle_code();
drop function if exists public.set_circle_name(text);
drop function if exists public.circle_bonuses();
drop function if exists public.my_circle();
drop function if exists public.leave_circle();
drop function if exists public.set_circle_goal(int);
drop function if exists public.join_circle(text);
drop function if exists public.create_circle(text);

drop table if exists
    public.circle_events,
    public.circle_week_members,
    public.circle_weeks,
    public.circle_members,
    public.circles,
    public.lift_marks,
    public.reports,
    public.inbox_seen,
    public.friend_request_log,
    public.circle_join_log,
    public.mutes,
    public.blocks,
    public.comment_reactions,
    public.session_comments,
    public.session_likes,
    public.level_ups,
    public.earned_titles,
    public.session_set_details,
    public.imported_session_sets,
    public.imported_sessions,
    public.web_snapshots,
    public.session_sets,
    public.sessions,
    public.friendships,
    public.cloud_archives,
    public.profiles;

drop function if exists public.handle_new_user();
drop function if exists public.display_name_available(text);
drop function if exists public.schema_version();
drop function if exists public.my_inbox();
drop function if exists public.mark_inbox_seen();
drop function if exists public.delete_my_account();
drop function if exists public.push_aggregates(bigint, bigint, int, bigint, int, double precision);
drop function if exists public.push_aggregates(bigint, bigint, int, bigint, int, double precision, int);
drop function if exists public.push_lift_marks(uuid, jsonb);
drop function if exists public.push_lift_marks(jsonb);
drop function if exists public.clear_rolling_lift_marks();
drop function if exists public.lift_mark_caller();
drop function if exists public.monarch_level(bigint);
drop function if exists public.find_hunter(text);
drop function if exists public.circle_keeper_lock(text);
drop function if exists public.circle_draw_code();
drop function if exists public.circle_notify(uuid[], text, uuid, text);
drop function if exists public.circle_roll(uuid);
drop function if exists public.circle_settle_week(uuid, date);
drop function if exists public.circle_open_week(uuid, date);
drop function if exists public.circle_week_days(uuid, date);
drop function if exists public.circle_member_days(uuid, timestamptz, timestamptz);
drop function if exists public.circle_week_settles_at(date);
drop function if exists public.circle_week_start(timestamptz);
drop function if exists public.circle_members_before_delete();
drop function if exists public.circle_members_handover();
drop function if exists public.in_my_circle(uuid);
drop function if exists public.circle_member(uuid, uuid);
drop function if exists public.can_see_author(uuid);
drop function if exists public.can_view_session(uuid, text);
drop function if exists public.can_view(uuid);
drop function if exists public.blocked_between(uuid, uuid);
drop function if exists public.is_ally(uuid);
drop function if exists public.is_friend(uuid, uuid);
drop function if exists public.reports_before_insert();
drop function if exists public.mutes_before_insert();
drop function if exists public.blocks_before_insert();
drop function if exists public.profiles_propagate_name();
drop function if exists public.session_comments_before_insert();
drop function if exists public.session_likes_guard();
drop function if exists public.comment_reactions_guard();
drop function if exists public.my_comment_reactions();
drop function if exists public.friendships_stamp_accepted();
drop function if exists public.friendships_before_insert();
drop function if exists public.friendships_no_identity_swap();
drop function if exists public.sessions_no_future_timestamps();
drop function if exists public.touch_updated_at();

drop type if exists public.profile_visibility;

commit;
