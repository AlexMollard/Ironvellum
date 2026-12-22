-- One line per object in the app's schemas, normalised so an upgraded project and a fresh
-- install can be diffed (tools/test_baseline_upgrade.py). Read-only. Constraint and index
-- names are left out on purpose: an inline constraint and one added by an upgrade differ
-- only in their generated name.
\pset format unaligned
\pset tuples_only on
with app as (select oid, nspname from pg_namespace where nspname in ('public', 'ironvellum_mcp'))
select 'col ' || n.nspname || '.' || c.relname || '.' || a.attname || ' ' || format_type(a.atttypid, a.atttypmod)
       || case when a.attnotnull then ' notnull' else '' end
       || coalesce(' default ' || pg_get_expr(d.adbin, d.adrelid), '')
from pg_attribute a
join pg_class c on c.oid = a.attrelid
join app n on n.oid = c.relnamespace
left join pg_attrdef d on d.adrelid = a.attrelid and d.adnum = a.attnum
where c.relkind in ('r', 'v', 'm', 'p') and a.attnum > 0 and not a.attisdropped
union all
select 'con ' || n.nspname || '.' || c.relname || ' ' || pg_get_constraintdef(k.oid)
from pg_constraint k join pg_class c on c.oid = k.conrelid join app n on n.oid = c.relnamespace
union all
select 'idx ' || schemaname || ' ' || regexp_replace(indexdef, 'INDEX \S+ ON', 'INDEX ON')
from pg_indexes where schemaname in (select nspname from app)
union all
select 'fn ' || p.oid::regprocedure::text || ' ' || md5(p.prosrc) || ' secdef=' || p.prosecdef
       || ' cfg=' || coalesce(array_to_string(p.proconfig, ','), '') || ' acl=' || coalesce(p.proacl::text, '')
from pg_proc p join app n on n.oid = p.pronamespace
union all
select 'view ' || n.nspname || '.' || c.relname || ' ' || md5(pg_get_viewdef(c.oid))
       || ' opts=' || coalesce(array_to_string(c.reloptions, ','), '')
from pg_class c join app n on n.oid = c.relnamespace
where c.relkind = 'v'
union all
select 'pol ' || schemaname || '.' || tablename || '.' || policyname || ' ' || cmd || ' ' || array_to_string(roles, ',')
       || ' ' || coalesce(qual, '') || ' | ' || coalesce(with_check, '')
from pg_policies where schemaname in (select nspname from app)
union all
select 'trg ' || c.relname || ' ' || regexp_replace(pg_get_triggerdef(t.oid), '^CREATE TRIGGER \S+', 'TRIGGER')
from pg_trigger t join pg_class c on c.oid = t.tgrelid join pg_namespace n on n.oid = c.relnamespace
where not t.tgisinternal and (n.nspname in (select nspname from app) or (n.nspname = 'auth' and c.relname = 'users'))
union all
select 'rel ' || n.nspname || '.' || c.relname || ' kind=' || c.relkind || ' rls=' || c.relrowsecurity
       || ' force=' || c.relforcerowsecurity || ' acl=' || coalesce(c.relacl::text, '')
from pg_class c join app n on n.oid = c.relnamespace
where c.relkind in ('r', 'v', 'm', 'p', 'S')
union all
select 'type ' || n.nspname || '.' || t.typname || ' '
       || coalesce((select string_agg(e.enumlabel, ',' order by e.enumsortorder) from pg_enum e where e.enumtypid = t.oid), '')
from pg_type t join app n on n.oid = t.typnamespace
where t.typtype in ('e', 'd')
order by 1;
