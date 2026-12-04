-- Apply after schema 37. Adds truthful activity metrics to the existing feed contract.
begin;

alter table sessions add column if not exists duration_override_sec int
    check (duration_override_sec is null or duration_override_sec >= 0);
alter table imported_sessions add column if not exists duration_override_sec int
    check (duration_override_sec is null or duration_override_sec >= 0);
do $$
begin
    if not exists (
        select 1 from pg_constraint where conrelid = 'public.session_sets'::regclass
          and conname = 'session_sets_metric_check'
    ) then
        alter table session_sets add column if not exists metric text;
        alter table session_sets add constraint session_sets_metric_check
            check (metric is null or metric in ('REPS','HOLD','DURATION','DISTANCE_TIME','ATTEMPTS_GRADE'));
    end if;
end $$;

create or replace view public_feed with (security_invoker = true) as
select
    s.id as session_id, s.user_id, p.display_name, p.current_title_id, p.level,
    s.label, s.title, s.note, s.completed_at, s.started_at, s.xp_awarded, s.strength_score,
    (select count(*) from session_sets ss where ss.session_id=s.id and ss.done) as sets_done,
    (select coalesce(sum(ss.reps),0) from session_sets ss where ss.session_id=s.id and ss.done
      and coalesce(ss.metric,case when ss.distance_m is not null then 'DISTANCE_TIME'
        when ss.grade is not null then 'ATTEMPTS_GRADE'
        when ss.duration_sec is not null and ss.reps=0 then 'HOLD' else 'REPS' end)='REPS') as reps_done,
    (select coalesce(sum(ss.duration_sec),0) from session_sets ss where ss.session_id=s.id and ss.done
      and coalesce(ss.metric,case when ss.distance_m is not null then 'DISTANCE_TIME'
        when ss.grade is not null then 'ATTEMPTS_GRADE'
        when ss.duration_sec is not null and ss.reps=0 then 'HOLD' else 'REPS' end)='HOLD'
      and ss.duration_sec>0) as held_seconds,
    (select count(*) from session_likes sl where sl.session_id=s.id) as like_count,
    exists(select 1 from session_likes sl where sl.session_id=s.id and sl.user_id=auth.uid()) as liked_by_me,
    (select string_agg(m.exercise_name,' · ' order by m.first_position nulls last,m.exercise_name) from (
      select ss.exercise_name,min(ss.exercise_position) as first_position
      from session_sets ss where ss.session_id=s.id and ss.done group by ss.exercise_name
      order by first_position nulls last,ss.exercise_name limit 3) m) as top_movements,
    (select case when ss.weight_kg is not null and ss.weight_kg>0
        then ss.reps||' x '||trim(to_char(ss.weight_kg,'FM999990.0'))||' kg' else ss.reps||' x BW' end
      from session_sets ss where ss.session_id=s.id and ss.done
        and coalesce(ss.metric,case when ss.distance_m is not null then 'DISTANCE_TIME'
          when ss.grade is not null then 'ATTEMPTS_GRADE'
          when ss.duration_sec is not null and ss.reps=0 then 'HOLD' else 'REPS' end)='REPS'
        and ss.reps>0 and (ss.weight_kg>0 or (ss.weight_kg is null or ss.weight_kg=0) and ss.reps>1)
      order by coalesce(ss.weight_kg,0) desc,ss.reps desc limit 1) as best_set,
    (select nullif(sum(ss.distance_m),0) from session_sets ss where ss.session_id=s.id and ss.done) as distance_m,
    (select ss.grade from session_sets ss where ss.session_id=s.id and ss.done
      and ss.grade is not null and ss.grade<>''
      order by ss.exercise_position desc nulls last,ss.set_index desc,ss.id desc limit 1) as hardest_grade,
    (select count(distinct ss.exercise_name) from session_sets ss where ss.session_id=s.id and ss.done) as movement_count,
    coalesce(s.duration_override_sec,case when s.completed_at is not null and s.started_at is not null
      then extract(epoch from(s.completed_at-s.started_at))::int else null end) as duration_sec,
    (select count(*) from session_comments sc where sc.session_id=s.id) as comment_count,
    coalesce((select jsonb_object_agg(r.kind,r.n) from (
      select sl.kind,count(*) as n from session_likes sl where sl.session_id=s.id group by sl.kind) r),'{}'::jsonb) as reactions,
    (select sl.kind from session_likes sl where sl.session_id=s.id and sl.user_id=auth.uid()) as my_reaction,
    s.edited_at, p.current_crest_id, s.feed_card,
    (select coalesce(sum(ss.reps),0) from session_sets ss where ss.session_id=s.id and ss.done
      and coalesce(ss.metric,case when ss.grade is not null then 'ATTEMPTS_GRADE' else 'REPS' end)='ATTEMPTS_GRADE') as attempts_done
from sessions s join profiles p on p.id=s.user_id
where s.completed_at is not null
  and not exists(select 1 from mutes m where m.muter_id=auth.uid() and m.muted_id=s.user_id)
order by s.completed_at desc;

create or replace function ironvellum_mcp.workouts(uid uuid, tool text, args jsonb) returns jsonb
language plpgsql stable set search_path=pg_catalog,ironvellum_mcp,pg_temp as $$
declare ref text; cutoff timestamptz; next_cursor text; n int:=20; rows jsonb; summary jsonb; workout_id uuid;
begin
 if tool='list_workouts' then
   if not shape(args,'{}','{limit,cursor}') or (args ? 'limit' and not intval(args,'limit',1,50)) then return fail('invalid_arguments'); end if;
   n:=coalesce((args->>'limit')::numeric::int,20);
   if args ? 'cursor' then
     ref:=split_part(args->>'cursor','@',1);
     select ended into cutoff from workout_by_ref(uid,ref) h
       where args->>'cursor'=h.id||'@'||encode(timestamptz_send(h.ended),'hex');
     if not found then return fail('invalid_cursor'); end if;
   end if;
   select coalesce(jsonb_agg(jsonb_build_object('id',h.id,'label',h.label,'startedAtMs',ms(h.started),
     'completedAtMs',ms(h.ended)) order by h.ended desc,h.id desc),'[]'::jsonb),
     (array_agg(h.id||'@'||encode(timestamptz_send(h.ended),'hex') order by h.ended desc,h.id desc))[n]
     into rows,next_cursor
   from workout_page(uid,cutoff,ref,n+1) h;
   if jsonb_array_length(rows)>n then return ok(jsonb_build_object('workouts',rows-n,'nextCursor',next_cursor)); end if;
   return ok(jsonb_build_object('workouts',rows,'nextCursor',null));
 end if;
 if not shape(args,'{id}') or not str(args,'id',1,48) then return fail('invalid_arguments'); end if;
 ref:=args->>'id';
 select jsonb_build_object('id',id,'label',label,'startedAtMs',ms(started),'completedAtMs',ms(ended)) into summary from workout_by_ref(uid,ref);
 if not found then return fail('not_found'); end if;
 workout_id:=split_part(ref,':',2)::uuid;
 select coalesce(jsonb_agg(jsonb_build_object('exerciseName',s.exercise_name,'setIndex',s.set_index,
   'metric',s.metric,'reps',s.reps,'loadKg',s.weight_kg,'durationSec',s.duration_sec,
   'distanceM',s.distance_m,'grade',s.grade,'done',s.done)
   order by s.exercise_position nulls last,s.exercise_name,s.set_index,s.id),'[]'::jsonb) into rows
 from (select * from (
   select id,exercise_position,exercise_name,set_index,metric,reps,weight_kg,duration_sec,distance_m,grade,done from public.session_sets
    where ref like 'synced:%' and session_id=workout_id
   union all select id,exercise_position,exercise_name,set_index,null::text as metric,reps,weight_kg,duration_sec,distance_m,grade,done from public.imported_session_sets
    where ref like 'imported:%' and session_id=workout_id and user_id=uid
 ) ss order by exercise_position nulls last,exercise_name,set_index,id limit 201) s;
return ok(jsonb_build_object('workout',summary,'sets',rows-200,'truncated',jsonb_array_length(rows)>200));
end $$;

create or replace function public.schema_version() returns int language sql stable as $$ select 38 $$;
revoke execute on function public.schema_version() from public;
grant execute on function public.schema_version() to anon,authenticated;
commit;
