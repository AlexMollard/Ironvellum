-- Apply after schema 38. Adds one reaction per lifter per comment (the same three kinds as a
-- workout) and my_comment_reactions(): the inbox rows for reactions to the caller's comments.
-- Builds without it keep working: the thread just shows no comment reactions. Safe to reapply.
begin;

create table if not exists comment_reactions (
    comment_id uuid not null references session_comments (id) on delete cascade,
    user_id    uuid not null references profiles (id) on delete cascade,
    created_at timestamptz not null default now(),
    kind       text not null,
    primary key (comment_id, user_id),
    constraint comment_reactions_kind_check check (kind in ('salute', 'iron', 'flame'))
);

create index if not exists comment_reactions_user_idx on comment_reactions (user_id, created_at);

alter table comment_reactions enable row level security;

-- Readable exactly when the comment is: the subquery runs under the reader's own
-- session_comments policy, which already restates workout visibility and blocks/mutes.
drop policy if exists comment_reactions_read on comment_reactions;
create policy comment_reactions_read on comment_reactions
    for select to authenticated
    using (
        exists (select 1 from session_comments c where c.id = comment_id)
        and can_see_author(user_id)
    );

drop policy if exists comment_reactions_insert on comment_reactions;
create policy comment_reactions_insert on comment_reactions
    for insert to authenticated
    with check (
        user_id = auth.uid()
        and exists (select 1 from session_comments c where c.id = comment_id)
    );

-- Changing the kind is an upsert, as for workouts; comment_reactions_guard keeps identity fixed.
drop policy if exists comment_reactions_update on comment_reactions;
create policy comment_reactions_update on comment_reactions
    for update to authenticated
    using (user_id = auth.uid())
    with check (user_id = auth.uid());

drop policy if exists comment_reactions_delete on comment_reactions;
create policy comment_reactions_delete on comment_reactions
    for delete to authenticated
    using (user_id = auth.uid());

grant select, insert, update, delete on comment_reactions to authenticated;

create or replace function public.comment_reactions_guard()
returns trigger
language plpgsql
set search_path = pg_catalog, public
as $$
begin
    if tg_op = 'INSERT' then
        new.created_at := now();
    else
        if new.comment_id is distinct from old.comment_id
           or new.user_id is distinct from old.user_id then
            raise exception 'reaction rows are immutable except for kind';
        end if;
        new.created_at := old.created_at;
    end if;
    return new;
end;
$$;
revoke execute on function public.comment_reactions_guard() from public, anon, authenticated;

drop trigger if exists comment_reactions_guard on comment_reactions;
create trigger comment_reactions_guard
    before insert or update on comment_reactions
    for each row execute function comment_reactions_guard();

-- Same columns as my_inbox() so the app maps both with one reader. Kept apart from it so
-- my_inbox() stays untouched; the app asks again only to merge, and ignores a refusal.
-- SECURITY DEFINER like my_inbox(): the reacting lifter's comment row is the caller's own,
-- and the same block and mute filter applies.
create or replace function public.my_comment_reactions()
returns table (
    kind             text,
    occurred_at      timestamptz,
    actor_id         uuid,
    actor_name       text,
    session_id       uuid,
    session_headline text,
    comment_id       uuid,
    body             text,
    reaction         text
)
language sql
stable
security definer
set search_path = pg_catalog, public
as $$
    select 'comment_reaction'::text, r.created_at, r.user_id, p.display_name,
           s.id, coalesce(nullif(s.title, ''), s.label), c.id, c.body, r.kind
    from comment_reactions r
    join session_comments c on c.id = r.comment_id
    join sessions s on s.id = c.session_id
    join profiles p on p.id = r.user_id
    where c.user_id = auth.uid()
      and r.user_id <> auth.uid()
      and can_view_session(s.user_id, s.audience)
      and r.created_at > now() - interval '30 days'
      and not blocked_between(auth.uid(), r.user_id)
      and not exists (select 1 from mutes m where m.muter_id = auth.uid() and m.muted_id = r.user_id)
    order by r.created_at desc
    limit 100;
$$;
revoke execute on function public.my_comment_reactions() from public, anon;
grant execute on function public.my_comment_reactions() to authenticated;

create or replace function public.schema_version() returns int language sql stable as $$ select 39 $$;
revoke execute on function public.schema_version() from public;
grant execute on function public.schema_version() to anon,authenticated;

commit;
