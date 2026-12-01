-- Apply after schema 36. The public views, permissions and response formats stay compatible.
begin;

create index if not exists profiles_total_xp_idx on public.profiles(total_xp desc);
create index if not exists profiles_shadow_essence_idx on public.profiles(shadow_essence desc);
create index if not exists imported_sessions_user_completed_idx on public.imported_sessions(user_id, completed_at desc)
    where completed_at is not null;

-- Match the exact lowercase, dashed IDs previously compared to PostgreSQL's uuid::text.
create or replace function ironvellum_mcp.canonical_uuid(value text)
returns uuid language sql immutable strict set search_path=pg_catalog as $$
    select case when value collate "C" ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
        then value::uuid end
$$;

create or replace function ironvellum_mcp.workout_by_ref(p_owner uuid, p_ref text)
returns table(id text, started timestamptz, ended timestamptz, label text)
language sql stable set search_path=pg_catalog as $$
    select 'synced:' || s.id, s.started_at, s.completed_at, s.label
    from public.sessions s
    where left(p_ref, 7) = 'synced:' and s.id = ironvellum_mcp.canonical_uuid(substr(p_ref, 8))
      and s.user_id = p_owner and s.completed_at is not null
    union all
    select 'imported:' || s.id, s.started_at, s.completed_at, s.label
    from public.imported_sessions s
    where left(p_ref, 9) = 'imported:' and s.id = ironvellum_mcp.canonical_uuid(substr(p_ref, 10))
      and s.user_id = p_owner and s.completed_at is not null
$$;

-- Each source seeks to the cursor before contributing at most one page. Compare the original
-- source-qualified text for ties, including when both sources contain the same UUID and timestamp.
create or replace function ironvellum_mcp.workout_page(p_owner uuid, p_cutoff timestamptz, p_ref text, p_limit integer)
returns table(id text, started timestamptz, ended timestamptz, label text)
language sql stable set search_path=pg_catalog as $$
    select page.id, page.started, page.ended, page.label from (
        (select 'synced:' || s.id as id, s.started_at as started, s.completed_at as ended, s.label
         from public.sessions s
         where s.user_id = p_owner and s.completed_at is not null
           and s.completed_at <= coalesce(p_cutoff, 'infinity'::timestamptz)
           and (p_cutoff is null or (s.completed_at, 'synced:' || s.id) < (p_cutoff, p_ref))
         order by s.completed_at desc, 1 desc limit p_limit)
        union all
        (select 'imported:' || s.id, s.started_at, s.completed_at, s.label
         from public.imported_sessions s
         where s.user_id = p_owner and s.completed_at is not null
           and s.completed_at <= coalesce(p_cutoff, 'infinity'::timestamptz)
           and (p_cutoff is null or (s.completed_at, 'imported:' || s.id) < (p_cutoff, p_ref))
         order by s.completed_at desc, 1 desc limit p_limit)
    ) page order by page.ended desc, page.id desc limit p_limit
$$;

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
   'reps',s.reps,'loadKg',s.weight_kg,'durationSec',s.duration_sec,'distanceM',s.distance_m,'done',s.done)
   order by s.exercise_position nulls last,s.exercise_name,s.set_index,s.id),'[]'::jsonb) into rows
 from (select * from (
   select id,exercise_position,exercise_name,set_index,reps,weight_kg,duration_sec,distance_m,done from public.session_sets
    where ref like 'synced:%' and session_id=workout_id
   union all select id,exercise_position,exercise_name,set_index,reps,weight_kg,duration_sec,distance_m,done from public.imported_session_sets
    where ref like 'imported:%' and session_id=workout_id and user_id=uid
 ) ss order by exercise_position nulls last,exercise_name,set_index,id limit 201) s;
 return ok(jsonb_build_object('workout',summary,'sets',rows-200,'truncated',jsonb_array_length(rows)>200));
end $$;

create or replace function ironvellum_mcp.run_tool(g ironvellum_mcp.grants, scopes text[], tool text, args jsonb) returns jsonb
language plpgsql set search_path=pg_catalog,ironvellum_mcp,pg_temp as $$
declare required text[]; result jsonb; d drafts; n int; needle text;
begin
 required:=case tool when 'list_workouts' then array['training:read'] when 'get_workout' then array['training:read']
   when 'get_progress' then array['progress:read'] when 'list_saved_workouts' then array['savedworkouts:read']
   when 'search_movements' then array['savedworkouts:read','workoutdrafts:create']
   when 'create_workout_draft' then array['workoutdrafts:create'] when 'get_workout_draft' then array['workoutdrafts:create'] end;
 -- Serialize across separate grants issued to the same owner/client.
 perform pg_advisory_xact_lock(hashtextextended(g.owner_id::text || ':' || g.client_id, 36));
 if (select count(*) from audit where owner_id=g.owner_id and client_id=g.client_id and at_time>clock_timestamp()-interval '1 minute')>=120 then return fail('rate_limited'); end if;
 if required is null then result:=fail('unknown_tool');
 elsif not (required && scopes and required && g.scopes) then result:=fail('insufficient_scope');
 elsif tool in ('get_workout','list_workouts') then result:=workouts(g.owner_id,tool,args);
 elsif tool in ('get_progress','list_saved_workouts') then
   result:=case when shape(args,'{}') then snapshot(g.owner_id,tool) else fail('invalid_arguments') end;
 elsif tool='create_workout_draft' then result:=create_draft(g,args);
 elsif tool='get_workout_draft' then
   if not shape(args,'{id}') or not str(args,'id',36,36) then result:=fail('invalid_arguments');
   else
     select * into d from drafts where id=canonical_uuid(args->>'id') and owner_id=g.owner_id and client_id=g.client_id;
     result:=case when found then ok(jsonb_build_object('draft',envelope(d))) else fail('not_found') end;
   end if;
 else
   if not shape(args,'{query}','{limit}') or not str(args,'query',1,80) or (args ? 'limit' and not intval(args,'limit',1,20)) then result:=fail('invalid_arguments');
   else
     n:=coalesce((args->>'limit')::numeric::int,20); needle:=lower(btrim(args->>'query'));
     select ok(jsonb_build_object('movements',coalesce(jsonb_agg(to_jsonb(m) order by m.key),'[]'::jsonb))) into result
     from (select m.key,m.name,m.metric from movements m where strpos(m.key,needle)>0 and needle<>'' order by m.key limit n) m;
   end if;
 end if;
 if octet_length(result::text)>1048576 then result:=fail('result_too_large'); end if;
 insert into audit(owner_id,client_id,tool,result,draft_id) values(g.owner_id,g.client_id,case when required is null then 'unknown' else tool end,
   coalesce(result->>'error','ok'),(result#>>'{draft,id}')::uuid);
 return result;
end $$;

create or replace function public.ironvellum_mcp_gateway(p_operation text,p_args jsonb) returns jsonb
language plpgsql security definer set search_path=pg_catalog,ironvellum_mcp,pg_temp as $$
declare a alias for p_args; k text[]; c clients; r requests; urls text[]; selected text[]; ru text;
        current_url text; current_key text; item jsonb; catalogue jsonb; installed jsonb; matches boolean;
        cleaned int:=0; affected int; admitted_at timestamptz;
begin
 if jsonb_typeof(a) is distinct from 'object' or octet_length(a::text)>(case when p_operation='configuration.configure' then 1048576 else 65536 end) then return fail('invalid_arguments'); end if;
 k:=case p_operation
 when 'configuration.get' then '{}'::text[] when 'configuration.configure' then '{resourceUrl,keyVerification,previousCatalogueHash,catalogue}'::text[]
 when 'client.get' then '{clientId}'::text[] when 'client.register' then '{clientId,clientName,metadataCiphertext,redirectUris,keyVerification}'::text[]
 when 'authorization.create' then '{clientId,redirectUri,redirectUriExplicit,resourceUrl,scopes,codeChallenge,state}'::text[]
 when 'authorization.get' then '{requestId}'::text[] when 'code.load' then '{clientId,codeHash}'::text[]
 when 'code.exchange' then '{clientId,resourceUrl,redirectUri,codeChallenge,codeHash,accessHash,refreshHash}'::text[]
 when 'access.load' then '{accessHash}'::text[] when 'refresh.load' then '{clientId,refreshHash}'::text[]
 when 'refresh.exchange' then '{clientId,resourceUrl,refreshHash,newRefreshHash,accessHash,scopes}'::text[]
 when 'token.revoke' then '{clientId,tokenHash}'::text[] when 'tool.call' then '{accessHash,tool,args}'::text[]
 when 'prune' then '{}'::text[] end;
 if k is null then return fail('invalid_operation'); end if;
 if not shape(a,k) then return fail('invalid_arguments'); end if;
 select resource_url,key_verification into current_url,current_key from config;
 ru:=a->>'resourceUrl';
 case p_operation
 when 'configuration.get' then
   -- Bytewise key order and NUL-separated UTF-8 text are independent of collation/JSON formatting.
   return (select ok(jsonb_build_object('resourceUrl',(select resource_url from config),
     'keyVerification',(select key_verification from config),'catalogueCount',count(*),
     'catalogueHash',encode(sha256(convert_to('ironvellum-movements-v1','UTF8') || decode('00','hex') ||
       coalesce(string_agg(convert_to(key,'UTF8') || decode('00','hex') || convert_to(name,'UTF8') ||
         decode('00','hex') || convert_to(metric,'UTF8') || decode('00','hex'),''::bytea
         order by convert_to(key,'UTF8')),''::bytea)),'hex'))) from movements);
 when 'configuration.configure' then
   catalogue:=a->'catalogue';
   if not redirect_ok(ru) or ru !~ '^https?://[^/?#]+/mcp$'
      or not str(a,'keyVerification',64,64) or a->>'keyVerification' !~ '^[a-f0-9]{64}$'
      or not (a->'previousCatalogueHash'='null' or (str(a,'previousCatalogueHash',64,64) and a->>'previousCatalogueHash' ~ '^[a-f0-9]{64}$'))
      or not shape(catalogue,'{schemaVersion,movements}') or catalogue->'schemaVersion' is distinct from '1'::jsonb
      or jsonb_typeof(catalogue->'movements') is distinct from 'array' then return fail('invalid_arguments'); end if;
   if jsonb_array_length(catalogue->'movements') not between 1 and 5000 then return fail('invalid_arguments'); end if;
   for item in select value from jsonb_array_elements(catalogue->'movements') loop
     if not shape(item,'{key,name,metric}') or not str(item,'key',1,128) or not str(item,'name',1,128)
        or item->>'key'<>lower(btrim(item->>'name')) or not str(item,'metric',1,32)
        or item->>'metric' not in ('REPS','HOLD','DURATION','DISTANCE_TIME','ATTEMPTS_GRADE') then return fail('invalid_arguments'); end if;
   end loop;
   if exists(select from jsonb_array_elements(catalogue->'movements') x group by x->>'key' having count(*)>1) then return fail('conflict'); end if;
   -- Lock even an empty singleton, then read the committed winner in a fresh statement.
   perform pg_advisory_xact_lock(36,3);
   installed:=public.ironvellum_mcp_gateway('configuration.get','{}');
   if (installed->>'resourceUrl' is not null and installed->>'resourceUrl'<>ru)
      or (installed->>'keyVerification' is not null and installed->>'keyVerification'<>a->>'keyVerification')
      or (installed->>'keyVerification' is null and exists(select from clients)) then return fail('conflict'); end if;
   matches:=(installed->>'catalogueCount')::int=jsonb_array_length(catalogue->'movements') and not exists(
     select from jsonb_array_elements(catalogue->'movements') x left join movements m on m.key=x->>'key'
       where m.name is distinct from x->>'name' or m.metric is distinct from x->>'metric');
   if not matches then
     if ((installed->>'catalogueCount')::int>0 or installed->>'keyVerification' is not null or a->>'previousCatalogueHash' is not null)
        and installed->>'catalogueHash' is distinct from a->>'previousCatalogueHash' then return fail('conflict'); end if;
     delete from movements;
     insert into movements select x->>'key',x->>'name',x->>'metric' from jsonb_array_elements(catalogue->'movements') x;
   end if;
   insert into config(resource_url,key_verification) values(ru,a->>'keyVerification')
     on conflict(singleton) do update set key_verification=excluded.key_verification where config.key_verification is null;
   return public.ironvellum_mcp_gateway('configuration.get','{}');
 when 'client.register' then
   if current_key is null or current_key is distinct from a->>'keyVerification' then return fail('conflict'); end if;
   if not str(a,'clientId',1,128) or a->>'clientId' !~ '^[A-Za-z0-9._~-]+$' or not str(a,'clientName',1,100)
      or a->>'clientName' ~ '[[:cntrl:]]' or not str(a,'metadataCiphertext',1,32768)
      or jsonb_typeof(a->'redirectUris') is distinct from 'array' then return fail('invalid_arguments'); end if;
   urls:=array(select jsonb_array_elements_text(a->'redirectUris'));
   if cardinality(urls) not between 1 and 16 or exists(select from unnest(urls) u where not redirect_ok(u)) then return fail('invalid_arguments'); end if;
   perform pg_advisory_xact_lock(36,1);
   admitted_at:=clock_timestamp();
   if (select count(*) from clients)>=10000
      or (select count(*) from clients where created_at>admitted_at-interval '1 minute')>=20
      or (select count(*) from clients where created_at>admitted_at-interval '24 hours')>=1000 then return fail('rate_limited'); end if;
   insert into clients(id,name,ciphertext,redirects,created_at,ever_consented)
     values(a->>'clientId',a->>'clientName',a->>'metadataCiphertext',urls,admitted_at,false);
   return ok(jsonb_build_object('clientId',a->>'clientId'));
 when 'client.get' then
   select * into c from clients where id=a->>'clientId';
   if not found then return fail('not_found'); end if;
   return ok(jsonb_build_object('clientId',c.id,'clientName',c.name,'metadataCiphertext',c.ciphertext,'redirectUris',c.redirects));
 when 'authorization.create' then
   perform pg_advisory_xact_lock(36,2);
   select * into c from clients where id=a->>'clientId';
   if not found or current_url is null or ru is distinct from current_url or not str(a,'redirectUri',1,2048)
      or not (a->>'redirectUri'=any(c.redirects)) or not str(a,'codeChallenge',43,43) or a->>'codeChallenge' !~ '^[A-Za-z0-9_-]{43}$'
      or jsonb_typeof(a->'redirectUriExplicit') is distinct from 'boolean' or not (a->'state'='null' or str(a,'state',0,2048)) then return fail('invalid_request'); end if;
   if jsonb_typeof(a->'scopes') is distinct from 'array' then return fail('invalid_scope'); end if;
   selected:=array(select jsonb_array_elements_text(a->'scopes'));
   if not valid_scopes(selected) then return fail('invalid_scope'); end if;
   -- Expiry is immutable and exactly ten minutes after admission. This index
   -- window includes already-decided requests until their admission is a minute old.
   admitted_at:=clock_timestamp();
   if (select count(*)>=120 or count(*) filter(where client_id=c.id)>=20
       from requests where expires_at>admitted_at+interval '9 minutes') then return fail('rate_limited'); end if;
   insert into requests(client_id,resource_url,redirect_uri,redirect_explicit,scopes,challenge,state,expires_at)
     values(c.id,ru,a->>'redirectUri',(a->>'redirectUriExplicit')::boolean,selected,a->>'codeChallenge',a->>'state',
       admitted_at+interval '10 minutes') returning * into r;
   return ok(jsonb_build_object('requestId',r.id,'expiresAtMs',ms(r.expires_at)));
 when 'authorization.get' then
   select * into r from requests where id=canonical_uuid(a->>'requestId') and expires_at>clock_timestamp() and not decided;
   if not found then return fail('invalid_request'); end if;
   return ok(jsonb_build_object('requestId',r.id,'clientId',r.client_id,'clientName',(select name from clients where id=r.client_id),
     'resourceUrl',r.resource_url,'redirectUri',r.redirect_uri,'redirectUriExplicit',r.redirect_explicit,'scopes',r.scopes,
     'state',r.state,'codeChallenge',r.challenge,'expiresAtMs',ms(r.expires_at)));

 when 'prune' then
   update drafts set status='expired',changed_at=clock_timestamp() where id in
    (select id from drafts where status='pending' and expires_at<=now() limit 200 for update skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   delete from drafts where id in (select id from drafts where status in ('accepted','expired','rejected')
    and changed_at<now()-interval '90 days' limit 200 for update skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   delete from audit where id in (select id from audit where at_time<now()-interval '30 days' limit 200 for update skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   delete from requests where id in (select id from requests where expires_at<now() limit 200 for update skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   delete from tokens where hash in (select hash from tokens where expires_at<=now() and (not used or kind='access') limit 200 for update skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   -- Used refresh/code digests remain detectable until the family can no longer authorize any call.
   delete from tokens where hash in (select t.hash from tokens t join grants g on g.id=t.grant_id where
     (g.expires_at<now() or g.revoked_at is not null) limit 200 for update of t skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   delete from grants where id in (select g.id from grants g where least(g.expires_at,g.revoked_at)<now()-interval '90 days'
     and not exists(select from tokens t where t.grant_id=g.id) limit 200 for update skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   -- Serialize with first authorization, then use a fresh snapshot of dependencies.
   perform pg_advisory_xact_lock(36,2);
   delete from clients where id in (
     select candidate.id from clients candidate where candidate.ever_consented=false and candidate.created_at<=now()-interval '24 hours'
       and not exists(select from requests req where req.client_id=candidate.id)
       and not exists(select from grants g where g.client_id=candidate.id)
       and not exists(select from drafts d where d.client_id=candidate.id)
       and not exists(select from audit entry where entry.client_id=candidate.id)
     order by candidate.created_at,candidate.id limit 200 for update of candidate skip locked);
   get diagnostics affected=row_count; cleaned:=cleaned+affected;
   return ok(jsonb_build_object('affected',cleaned));
 else return oauth(p_operation,a);
 end case;
exception when unique_violation then return fail('conflict');
end $$;

revoke all on function ironvellum_mcp.canonical_uuid(text), ironvellum_mcp.workout_by_ref(uuid,text),
    ironvellum_mcp.workout_page(uuid,timestamptz,text,integer) from public,anon,authenticated,service_role;
create or replace function public.schema_version() returns int language sql stable as $$ select 37 $$;
commit;
