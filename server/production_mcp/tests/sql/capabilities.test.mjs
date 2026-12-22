import { PGlite } from '@electric-sql/pglite'
import { pgcrypto } from '@electric-sql/pglite/contrib/pgcrypto'
import assert from 'node:assert/strict'
import { before, after, test } from 'node:test'
import { createHash, randomUUID } from 'node:crypto'
import { readFile } from 'node:fs/promises'
import { disposableNative } from './disposable-native.mjs'

const native = process.argv.includes('--native')
let db
const file = (path) => readFile(new URL('../../../../' + path, import.meta.url), 'utf8')
const upgrade = 'supabase/hosted/2026-11-22-production-mcp.sql'
const readUpgrade = 'supabase/hosted/2026-12-02-query-performance.sql'
const baseline = await file('supabase/migrations/0001_baseline.sql')
const activityUpgrade = 'supabase/hosted/2026-12-04-activity-feed.sql'
// Later patches in order, with the schema version each one reaches.
const laterUpgrades = [
  ['supabase/hosted/2026-12-18-comment-reactions.sql', 39],
  ['supabase/hosted/2026-12-22-scoring-version.sql', 40],
]
const user = randomUUID(),
  other = randomUUID()
const resourceUrl = 'https://ironvellum.example/mcp',
  redirectUri = 'https://client.example/callback'
const scopes = ['training:read', 'progress:read', 'savedworkouts:read', 'workoutdrafts:create']
const movements = [{ key: 'bench press', name: 'Bench Press', metric: 'REPS' }]
const hash = (value = randomUUID()) => createHash('sha256').update(value).digest('hex')
const challenge = createHash('sha256').update('v'.repeat(64)).digest('base64url')
const draft = {
  schemaVersion: 1,
  name: 'Upper A',
  warmup: 'AUTO',
  cooldown: 'NONE',
  entries: [{ exerciseKey: 'bench press', sets: 3, reps: 8, loadKg: 40 }],
}
const sql = async (q, args = []) => (await db.query(q, args)).rows[0]?.v
async function as(role, uid, client = null) {
  await db.exec('reset role')
  await db.query("select set_config('probe.uid',$1,false), set_config('request.jwt.claims',$2,false)", [
    uid ?? '',
    JSON.stringify(client ? { sub: uid, client_id: client } : { sub: uid }),
  ])
  await db.exec('set role ' + role)
}
async function gateway(operation, args = {}) {
  await as('service_role')
  return sql('select public.ironvellum_mcp_gateway($1,$2::jsonb) v', [operation, JSON.stringify(args)])
}
function ok(value) {
  assert.equal(value.ok, true, JSON.stringify(value))
  assert.equal(value.schemaVersion, 1)
  return value
}
function err(value, error) {
  assert.deepEqual(value, { schemaVersion: 1, ok: false, error })
  return value
}
async function register() {
  const clientId = randomUUID()
  ok(
    await gateway('client.register', {
      clientId,
      keyVerification,
      clientName: 'Example',
      metadataCiphertext: 'encrypted-test-fixture',
      redirectUris: [redirectUri],
    }),
  )
  return clientId
}
async function request(clientId, requested = scopes) {
  return ok(
    await gateway('authorization.create', {
      clientId,
      redirectUri,
      redirectUriExplicit: true,
      resourceUrl,
      scopes: requested,
      codeChallenge: challenge,
      state: 'client state',
    }),
  ).requestId
}
async function consent(requestId, approved, selected, codeHash, uid = user) {
  await as('authenticated', uid)
  return sql('select public.ironvellum_mcp_consent($1,$2,$3,$4) v', [requestId, approved, selected, codeHash])
}
async function issue(selected = scopes, clientId = null, uid = user) {
  clientId ??= await register()
  const requestId = await request(clientId)
  const codeHash = hash(),
    accessHash = hash(),
    refreshHash = hash()
  ok(await consent(requestId, true, selected, codeHash, uid))
  const exchange = {
    clientId,
    resourceUrl,
    redirectUri,
    codeChallenge: challenge,
    codeHash,
    accessHash,
    refreshHash,
  }
  const val = ok(await gateway('code.exchange', exchange))
  return { clientId, accessHash, refreshHash, exchange, grantId: val.grantId }
}
const call = (a, tool, args = {}) => gateway('tool.call', { accessHash: a.accessHash, tool, args })
async function review(id, digest, action, uid = user) {
  await as('authenticated', uid)
  return sql('select public.ironvellum_mcp_review_draft($1,$2,$3) v', [id, digest, action])
}
async function admin(statement, args = []) {
  await db.exec('reset role')
  return db.query(statement, args)
}
before(async () => {
  db = native ? await disposableNative() : new PGlite({ extensions: { pgcrypto } })
  await db.exec(await file('supabase/test/supabase_stub.sql'))
  await db.exec(baseline)
  await db.query("insert into auth.users(id,raw_user_meta_data) values ($1,'{}'),($2,'{}')", [user, other])
})
after(() => db?.close())

const keyVerification = '1'.repeat(64)
const configure = {resourceUrl, keyVerification, previousCatalogueHash: null, catalogue: {schemaVersion: 1, movements}}

if (native)
  test('competing initial configurations retain the winning catalogue, resource and key', async () => {
    const otherSetup = {...configure, resourceUrl: 'https://other.example/mcp', keyVerification: '2'.repeat(64),
      catalogue: {schemaVersion: 1, movements: [{key:'row',name:'Row',metric:'REPS'}]}}
    const loser = await race('service_role', 'select public.ironvellum_mcp_gateway($1,$2) v',
      ['configuration.configure',configure], ['configuration.configure',otherSetup])
    err(loser,'conflict')
    const installed = ok(await gateway('configuration.get'))
    assert.equal(installed.keyVerification, keyVerification)
    assert.equal(installed.resourceUrl,resourceUrl)
    assert.equal(installed.catalogueHash,'1f739c69e5483c3a109478cbba3aebcfc942d1d1ec82b049f488f471fe466b61')
    err(await gateway('configuration.configure',{...configure,catalogue:otherSetup.catalogue}),'conflict')
    assert.deepEqual(await gateway('configuration.get'),installed)
  })

test('atomic setup never adopts an unbound legacy client', async () => {
  await admin('begin')
  try {
    // Simulate a DB upgraded from a schema-36 service which already registered a client.
    await admin("insert into ironvellum_mcp.config(resource_url) values($1) on conflict(singleton) do update set key_verification=null", [resourceUrl])
    await admin("insert into ironvellum_mcp.clients(id,name,ciphertext,redirects) values('legacy','Existing','opaque','{}')")
    const before = ok(await gateway('configuration.get'))
    err(await gateway('configuration.configure',configure),'conflict')
    assert.deepEqual(await gateway('configuration.get'),before)
    assert.equal(ok(await gateway('client.get',{clientId:'legacy'})).metadataCiphertext,'opaque')
  } finally {
    await admin('rollback')
  }
})

test('gateway privilege and direct app claims', async () => {
  for (const role of ['anon', 'authenticated']) {
    await as(role, other)
    await assert.rejects(sql("select public.ironvellum_mcp_gateway('configuration.get','{}') v"), {
      code: '42501',
    })
  }
  await as('authenticated', user, 'delegated-client')
  await assert.rejects(sql('select public.ironvellum_mcp_connections() v'), { code: '42501' })
  ok(await gateway('configuration.configure', configure))
  const installed = ok(await gateway('configuration.get'))
  assert.equal(installed.catalogueCount, 1)
  assert.equal(installed.catalogueHash, createHash('sha256')
    .update(['ironvellum-movements-v1', 'bench press', 'Bench Press', 'REPS', ''].join('\0')).digest('hex'))
  await as('authenticated', user)
  assert.equal(ok(await sql('select public.ironvellum_mcp_connections() v')).resourceUrl, resourceUrl)
})
test('setup and registration honor key binding and catalogue compare-and-swap', async () => {
  const original = ok(await gateway('configuration.get'))
  const updated = {...configure, catalogue:{schemaVersion:1, movements:[...movements,{key:'row',name:'Row',metric:'REPS'}]}}
  const wrongKey = '2'.repeat(64)
  err(await gateway('configuration.configure',{...updated,keyVerification:wrongKey,previousCatalogueHash:original.catalogueHash}),'conflict')
  err(await gateway('configuration.configure',{...updated,previousCatalogueHash:'0'.repeat(64)}),'conflict')
  assert.deepEqual(await gateway('configuration.get'),original)
  const reg = {clientId:randomUUID(),clientName:'Wrong key',redirectUris:[redirectUri],metadataCiphertext:'fixture',keyVerification:wrongKey}
  err(await gateway('client.register',reg),'conflict')
  err(await gateway('client.get',{clientId:reg.clientId}),'not_found')
  const next = ok(await gateway('configuration.configure',{...updated,previousCatalogueHash:original.catalogueHash}))
  assert.equal(next.catalogueCount,2)
  assert.notEqual(next.catalogueHash,original.catalogueHash)
  assert.deepEqual(ok(await gateway('configuration.configure',{...updated,previousCatalogueHash:original.catalogueHash})),next)
  err(await gateway('configuration.configure',{...configure,previousCatalogueHash:original.catalogueHash}),'conflict')
  assert.deepEqual(ok(await gateway('configuration.configure',{...configure,previousCatalogueHash:next.catalogueHash})),original)
})

test('consent, binding and committed code replay revocation', async () => {
  const clientId = await register(),
    requestId = await request(clientId, ['training:read'])
  err(await consent(requestId, true, scopes, hash()), 'invalid_scope')
  const codeHash = hash()
  ok(await consent(requestId, true, ['training:read'], codeHash))
  err(await consent(requestId, true, ['training:read'], hash()), 'invalid_request')
  const ex = {
    clientId,
    resourceUrl,
    redirectUri,
    codeHash,
    codeChallenge: challenge,
    accessHash: hash(),
    refreshHash: hash(),
  }
  for (const wrong of [
    { clientId: randomUUID() },
    { resourceUrl: 'https://other.example/mcp' },
    { redirectUri: 'https://other.example/' },
    { codeChallenge: 'X'.repeat(43) },
  ])
    err(await gateway('code.exchange', { ...ex, ...wrong }), 'invalid_grant')
  ok(await gateway('code.exchange', ex))
  err(await call(ex, 'get_progress'), 'insufficient_scope')
  ok(await call(ex, 'list_workouts'))
  err(await gateway('code.exchange', { ...ex, accessHash: hash(), refreshHash: hash() }), 'invalid_grant')
  err(await gateway('access.load', { accessHash: ex.accessHash }), 'invalid_token')
})
test('rotating refresh narrows scopes, replay invalidates fresh access and refresh', async () => {
  const a = await issue(),
    next = {
      clientId: a.clientId,
      resourceUrl,
      refreshHash: a.refreshHash,
      newRefreshHash: hash(),
      accessHash: hash(),
      scopes: ['training:read'],
    }
  ok(await gateway('refresh.exchange', next))
  err(await call(next, 'get_progress'), 'insufficient_scope')
  err(
    await gateway('refresh.exchange', {
      ...next,
      refreshHash: next.newRefreshHash,
      newRefreshHash: hash(),
      accessHash: hash(),
      scopes,
    }),
    'invalid_scope',
  )
  err(
    await gateway('refresh.exchange', { ...next, newRefreshHash: hash(), accessHash: hash() }),
    'invalid_grant',
  )
  err(await gateway('access.load', { accessHash: next.accessHash }), 'invalid_token')
  err(
    await gateway('refresh.load', { clientId: a.clientId, refreshHash: next.newRefreshHash }),
    'invalid_grant',
  )
})
test('draft creation, conflict, owner/client restrictions and durable review state', async () => {
  const a = await issue(),
    b = await issue(),
    args = { idempotencyKey: 'one', draft }
  const d = ok(await call(a, 'create_workout_draft', args)).draft
  err(await call(a, 'get_workout_draft', { id: 'z'.repeat(36) }), 'not_found')
  if (d.id !== d.id.toUpperCase()) err(await call(a, 'get_workout_draft', { id: d.id.toUpperCase() }), 'not_found')
  assert.deepEqual(ok(await call(a, 'create_workout_draft', args)).draft, d)
  const reconnected = await issue(scopes, a.clientId)
  assert.deepEqual(ok(await call(reconnected, 'create_workout_draft', args)).draft, d)
  const foreign = await issue(scopes, a.clientId, other)
  err(await call(foreign, 'get_workout_draft', { id: d.id }), 'not_found')
  err(await call(a, 'create_workout_draft', { ...args, draft: { ...draft, name: 'Another' } }), 'conflict')
  err(
    await call(a, 'create_workout_draft', { ...args, draft: { ...draft, note: 'private' } }),
    'invalid_draft',
  )
  err(await call(b, 'get_workout_draft', { id: d.id }), 'not_found')
  err(await review(d.id, d.contentHash, 'approve', other), 'not_found')
  err(await review(d.id, hash(), 'approve'), 'conflict')
  err(await review(d.id, d.contentHash, 'accept'), 'conflict')
  assert.equal(ok(await review(d.id, d.contentHash, 'approve')).draft.status, 'approved')
  await admin("update ironvellum_mcp.drafts set expires_at=now()-interval '1 day' where id=$1", [d.id])
  err(await review(d.id, d.contentHash, 'reject'), 'conflict')
  assert.equal(ok(await review(d.id, d.contentHash, 'accept')).draft.status, 'accepted')
  assert.equal(ok(await review(d.id, d.contentHash, 'approve')).draft.status, 'accepted')
  for (const state of ['expired', 'rejected']) {
    const e = ok(await call(a, 'create_workout_draft', { draft, idempotencyKey: state })).draft
    if (state === 'expired')
      await admin('update ironvellum_mcp.drafts set expires_at=now() where id=$1', [e.id])
    else {
      ok(await review(e.id, e.contentHash, 'reject'))
      err(await review(e.id, e.contentHash, 'reject'), 'conflict')
    }
    err(await review(e.id, e.contentHash, 'approve'), 'conflict')
    assert.equal(ok(await call(a, 'get_workout_draft', { id: e.id })).draft.status, state)
  }
  await as('authenticated', other)
  err(await sql('select public.ironvellum_mcp_revoke_connection($1) v', [a.grantId]), 'not_found')
  await as('authenticated', user)
  ok(await sql('select public.ironvellum_mcp_revoke_connection($1) v', [a.grantId]))
  err(await call(a, 'list_workouts'), 'invalid_token')
})
test('quotas count calls and distinct drafts independently', async () => {
  const a = await issue()
  for (let i = 0; i < 20; i++) ok(await call(a, 'create_workout_draft', { draft, idempotencyKey: String(i) }))
  ok(await call(a, 'create_workout_draft', { draft, idempotencyKey: '1' }))
  err(await call(a, 'create_workout_draft', { draft, idempotencyKey: 'new' }), 'rate_limited')
  for (let i = 22; i < 120; i++) ok(await call(a, 'search_movements', { query: 'bench' }))
  err(await call(a, 'search_movements', { query: 'bench' }), 'rate_limited')
})
test('snapshot privacy, age, version and missing state', async () => {
  const a = await issue(),
    privateValue = 'CANARY-DO-NOT-RETURN'
  assert.equal(ok(await call(a, 'get_progress')).freshness, 'absent')
  const payload = {
    v: 1,
    zone: 'Australia/Sydney',
    builtAtMs: Date.now(),
    profile: { figure: privateValue },
    week: { workouts: 2, hardSets: 4, volumeKg: 100, xp: privateValue },
    lifts: [
      {
        name: 'Bench Press',
        metric: 'reps',
        bodyweight: privateValue,
        variations: [
          {
            label: 'Standard',
            sessions: 4,
            sets: 12,
            lastMs: 100,
            points: [privateValue],
            peak: {
              atMs: 100,
              reps: 8,
              weightKg: 40,
              e1rmKg: privateValue,
              durationSec: { private: privateValue },
            },
          },
        ],
      },
    ],
    trends: {
      weeks: [
        { start: '2026-11-16', hardSets: 4, workouts: 2, volumeKg: 100, groups: { private: privateValue } },
      ],
      daysPerWeek: 2,
      records30d: 1,
      recent: [privateValue],
    },
    routines: {
      presets: [
        {
          id: 1,
          name: 'Upper A',
          note: privateValue,
          entries: [
            {
              name: 'Bench Press',
              sets: 3,
              reps: 8,
              loadKg: 40,
              scheme: '8 / 6 / 4',
              modifiers: 'paused',
              supersetGroup: 1,
              warmup: false,
              figure: privateValue,
              label: privateValue,
            },
          ],
        },
      ],
      custom: [privateValue],
    },
  }
  await admin(
    "insert into web_snapshots(user_id,version,snapshot,content_hash,size_bytes) values($1,1,$2,'fixture',500)",
    [user, JSON.stringify(payload)],
  )
  const progress = ok(await call(a, 'get_progress')),
    saved = ok(await call(a, 'list_saved_workouts'))
  assert.equal(progress.week.workouts, 2)
  assert.equal(saved.presets[0].entries[0].name, 'Bench Press')
  assert.equal(progress.lifts[0].variations[0].peak.weightKg, 40)
  assert.equal(progress.lifts[0].variations[0].peak.durationSec, null)
  assert.equal(progress.trends.weeks[0].hardSets, 4)
  assert.equal(saved.presets[0].entries[0].scheme, '8 / 6 / 4')
  assert.equal(saved.presets[0].entries[0].modifiers, 'paused')
  assert.equal(saved.presets[0].entries[0].supersetGroup, 1)
  assert.equal(saved.presets[0].entries[0].warmup, false)
  assert.ok(!JSON.stringify([progress, saved]).includes(privateValue))
  const absentSections = { ...payload, week: undefined, lifts: undefined, trends: { daysPerWeek: 2 } }
  await admin('update web_snapshots set snapshot=$2 where user_id=$1', [user, JSON.stringify(absentSections)])
  const partial = ok(await call(a, 'get_progress'))
  assert.equal(partial.week, null)
  assert.equal(partial.lifts, null)
  assert.equal(partial.trends.weeks, null)
  const many = {
    ...payload,
    lifts: Array(42).fill({
      ...payload.lifts[0],
      variations: Array(10).fill(payload.lifts[0].variations[0]),
    }),
    trends: { ...payload.trends, weeks: Array.from({ length: 15 }, (_, i) => ({ workouts: i })) },
    routines: {
      presets: Array(52).fill({
        ...payload.routines.presets[0],
        entries: Array(52).fill(payload.routines.presets[0].entries[0]),
      }),
    },
  }
  await admin('update web_snapshots set snapshot=$2 where user_id=$1', [user, JSON.stringify(many)])
  const bounded = ok(await call(a, 'get_progress')),
    routines = ok(await call(a, 'list_saved_workouts'))
  assert.equal(bounded.lifts.length, 40)
  assert.equal(bounded.liftsTruncated, true)
  assert.equal(bounded.lifts[0].variations.length, 8)
  assert.equal(bounded.lifts[0].variationsTruncated, true)
  assert.equal(bounded.trends.weeks[0].workouts, 3)
  assert.equal(bounded.trends.weeks.length, 12)
  assert.equal(bounded.trends.weeksTruncated, true)
  assert.equal(routines.presets.length, 50)
  assert.equal(routines.truncated, true)
  assert.equal(routines.presets[0].entries.length, 50)
  assert.equal(routines.presets[0].entriesTruncated, true)
  await admin("update web_snapshots set snapshot=jsonb_set(snapshot,'{builtAtMs}','1000') where user_id=$1", [
    user,
  ])
  assert.equal(ok(await call(a, 'get_progress')).freshness, 'stale')
  await admin('update web_snapshots set version=2 where user_id=$1', [user])
  assert.equal(ok(await call(a, 'list_saved_workouts')).freshness, 'unsupported_version')
})
test('history orders ties, excludes incomplete/foreign rows, strips free text', async () => {
  const a = await issue(),
    foreign = randomUUID(),
    synced = randomUUID(),
    imported = randomUUID()
  await admin(
    "insert into sessions(id,user_id,local_id,label,note,started_at,completed_at) values($1,$2,1,'Training','CANARY',now(),'2025-01-02'),($3,$4,2,'Private','',now(),'2025-01-02'),(gen_random_uuid(),$2,3,'Incomplete','',now(),null)",
    [synced, user, foreign, other],
  )
  await admin(
    "insert into imported_sessions(id,user_id,local_id,label,started_at,completed_at) values($1,$2,4,'Imported',now(),'2025-01-02')",
    [imported, user],
  )
  await admin(
    "insert into session_sets(session_id,exercise_name,set_index,metric,reps,weight_kg,modifiers,duration_sec,distance_m,grade,done) values($1,'Bench Press',0,'REPS',8,40,'CANARY',null,null,null,true)",
    [synced],
  )
  const p = ok(await call(a, 'list_workouts', { limit: 1 })),
    p2 = ok(await call(a, 'list_workouts', { limit: 1, cursor: p.nextCursor }))
  assert.equal(p.workouts.length, 1)
  assert.equal(p2.nextCursor, null)
  assert.deepEqual(
    new Set([p.workouts[0].id, p2.workouts[0].id]),
    new Set(['synced:' + synced, 'imported:' + imported]),
  )
  err(await call(a, 'list_workouts', { cursor: 'synced:' + foreign }), 'invalid_cursor')
  err(await call(a, 'get_workout', { id: 'synced:' + foreign }), 'not_found')
  const w = ok(await call(a, 'get_workout', { id: 'synced:' + synced }))
  assert.equal(w.sets[0].metric, 'REPS')
  assert.equal(w.sets[0].reps, 8)
  assert.equal(w.sets[0].grade, null)
  assert.ok(!JSON.stringify(w).includes('CANARY'))
  err(await call(a, 'list_workouts', { userId: other }), 'invalid_arguments')
  const foreignGrant = await issue(scopes, a.clientId, other)
  err(await call(foreignGrant, 'list_workouts', { cursor: p.nextCursor }), 'invalid_cursor')
  const [source, anchor] = p.workouts[0].id.split(':')
  const table = source === 'synced' ? 'sessions' : 'imported_sessions'
  // A one-microsecond correction is invisible in the displayed millisecond timestamp.
  await admin('update ' + table + " set completed_at=completed_at+interval '1 microsecond' where id=$1", [
    anchor,
  ])
  err(await call(a, 'list_workouts', { cursor: p.nextCursor }), 'invalid_cursor')
  await admin('update ' + table + ' set completed_at=null where id=$1', [anchor])
  err(await call(a, 'list_workouts', { cursor: p.nextCursor }), 'invalid_cursor')
  assert.equal(ok(await call(foreignGrant, 'list_workouts')).workouts[0].id, 'synced:' + foreign)
  err(await call(foreignGrant, 'get_workout', { id: 'synced:' + synced }), 'not_found')
  assert.equal(ok(await call(foreignGrant, 'get_progress')).freshness, 'absent')
  for (const tool of ['delete_account', 'backup', 'public_feed', 'accept_workout_draft'])
    err(await call(a, tool), 'unknown_tool')
})
test('credential expiry, denied requests, private tables and safe error classes', async () => {
  const a = await issue()
  const c = ok(await gateway('client.get', { clientId: a.clientId }))
  assert.equal(c.metadataCiphertext, 'encrypted-test-fixture')
  err(await gateway('configuration.configure', { ...configure, resourceUrl: 'https://another.example/mcp' }), 'conflict')
  const r = await request(a.clientId)
  for (const id of ['not-a-uuid', r.toUpperCase(), r.replaceAll('-', '')].filter(id => id !== r)) {
    err(await gateway('authorization.get', { requestId: id }), 'invalid_request')
  }
  assert.deepEqual(ok(await gateway('authorization.get', { requestId: r })).scopes, scopes)
  ok(await consent(r, false, [], null))
  err(await gateway('authorization.get', { requestId: r }), 'invalid_request')
  const old = await request(a.clientId)
  await admin('update ironvellum_mcp.requests set expires_at=now() where id=$1', [old])
  err(await consent(old, true, scopes, hash()), 'invalid_request')
  const id = await request(a.clientId),
    codeHash = hash()
  ok(await consent(id, true, scopes, codeHash))
  assert.equal(ok(await gateway('code.load', { clientId: a.clientId, codeHash })).codeChallenge, challenge)
  await admin('update ironvellum_mcp.tokens set expires_at=now() where hash=$1', [codeHash])
  err(await gateway('code.load', { clientId: a.clientId, codeHash }), 'invalid_grant')
  const access = ok(await gateway('access.load', { accessHash: a.accessHash }))
  assert.ok(access.expiresAtMs <= Date.now() + 601000)
  await admin('update ironvellum_mcp.tokens set expires_at=now() where hash=$1', [a.accessHash])
  err(await call(a, 'list_workouts'), 'invalid_token')
  ok(await gateway('refresh.load', { clientId: a.clientId, refreshHash: a.refreshHash }))
  await admin('update ironvellum_mcp.grants set expires_at=now() where id=$1', [a.grantId])
  err(await gateway('refresh.load', { clientId: a.clientId, refreshHash: a.refreshHash }), 'invalid_grant')
  for (const role of ['anon', 'authenticated', 'service_role']) {
    await as(role, user)
    await assert.rejects(sql('select count(*) v from ironvellum_mcp.tokens'), { code: '42501' })
  }
  for (const role of ['anon', 'authenticated']) {
    await as(role, other)
    await assert.rejects(sql("select public.ironvellum_mcp_gateway('prune','{}') v"), { code: '42501' })
  }
  await as('authenticated', user, 'delegated')
  for (const q of [
    'connections()',
    'drafts(10)',
    'drafts_page(10,null)',
    'draft(null)',
    "review_draft(null,null,'approve')",
    'revoke_connection(null)',
    "consent(null,false,'{}',null)",
  ])
    await assert.rejects(sql('select public.ironvellum_mcp_' + q + ' v'), { code: '42501' })
  for (const op of ['delete_my_account', 'my_social_feed', 'archive.get'])
    err(await gateway(op), 'invalid_operation')
})
test('fixed fixtures, actionable app list, pruning and draft validation', async () => {
  const fixtures = JSON.parse(await file('server/production_mcp/contracts/fixtures.json')),
    a = await issue()
  const make = (key) => call(a, 'create_workout_draft', { idempotencyKey: key, draft })
  const d = ok(await make('contracts')).draft
  assert.deepEqual(Object.keys(d).sort(), Object.keys(fixtures.app.pending.draft).sort())
  assert.equal(d.contentHash, fixtures.app.pending.draft.contentHash)
  assert.deepEqual(d.draft, fixtures.app.pending.draft.draft)
  await as('authenticated', user)
  assert.ok(ok(await sql('select public.ironvellum_mcp_drafts(50) v')).drafts.some((v) => v.id === d.id))
  assert.deepEqual(ok(await sql('select public.ironvellum_mcp_draft($1) v', [d.id])).draft, d)
  const connections = ok(await sql('select public.ironvellum_mcp_connections() v'))
  assert.equal(connections.recentAccess.length, 50)
  assert.deepEqual(
    Object.keys(connections.connections[0]).sort(),
    Object.keys(fixtures.app.connections.connections[0]).sort(),
  )
  assert.deepEqual(
    Object.keys(connections.recentAccess[0]).sort(),
    Object.keys(fixtures.app.connections.recentAccess[0]).sort(),
  )
  for (const entry of [
    { sets: 0 },
    { sets: 1.5 },
    { reps: 1001 },
    { loadKg: -1 },
    { loadKg: '40' },
    { note: 'CANARY' },
  ])
    err(
      await call(a, 'create_workout_draft', {
        idempotencyKey: 'bad',
        draft: { ...draft, entries: [{ ...draft.entries[0], ...entry }] },
      }),
      'invalid_draft',
    )
  err(
    await call(a, 'create_workout_draft', {
      idempotencyKey: 'bad',
      draft: { ...draft, entries: [{ ...draft.entries[0], exerciseKey: 'unknown' }] },
    }),
    'unsupported_movement',
  )
  err(
    await gateway('configuration.configure', { ...configure, catalogue:{schemaVersion: 1, movements: [...movements, ...movements]}}),
    'conflict',
  )
  assert.deepEqual(ok(await call(a, 'search_movements', { query: 'Bench' })).movements, movements)
  ok(await review(d.id, d.contentHash, 'reject'))
  await as('authenticated', user)
  assert.ok(!ok(await sql('select public.ironvellum_mcp_drafts(50) v')).drafts.some((v) => v.id === d.id))
  await admin("update ironvellum_mcp.drafts set changed_at=now()-interval '89 days' where id=$1", [d.id])
  ok(await gateway('prune'))
  assert.equal(ok(await make('contracts')).draft.status, 'rejected')
  await admin("update ironvellum_mcp.drafts set changed_at=now()-interval '91 days' where id=$1", [d.id])
  ok(await gateway('prune'))
  err(await call(a, 'get_workout_draft', { id: d.id }), 'not_found')
  ok(await gateway('token.revoke', { clientId: a.clientId, tokenHash: a.refreshHash }))
  err(await call(a, 'get_progress'), 'invalid_token')
})
test('service-wide rolling registration limits and authorization binding', async () => {
  const clientId = await register()
  const fields = {
    clientId,
    resourceUrl,
    redirectUri,
    redirectUriExplicit: true,
    scopes,
    codeChallenge: challenge,
    state: null,
  }
  for (const replacement of [
    { resourceUrl: 'https://other.example/mcp' },
    { redirectUri: redirectUri + '?' },
    { codeChallenge: 'plain' },
  ])
    err(await gateway('authorization.create', { ...fields, ...replacement }), 'invalid_request')
  err(await gateway('authorization.create', { ...fields, scopes: ['admin'] }), 'invalid_scope')
  const reg = () =>
    gateway('client.register', {
      clientId: randomUUID(),
      keyVerification,
      clientName: 'Bounded',
      metadataCiphertext: 'encrypted-fixture',
      redirectUris: [redirectUri],
    })
  await admin("update ironvellum_mcp.clients set created_at=now()-interval '2 days'")
  for (let i = 0; i < 20; i++) ok(await reg())
  err(await reg(), 'rate_limited')
  await admin(
    "insert into ironvellum_mcp.clients(id,name,ciphertext,redirects,created_at) select gen_random_uuid()::text,'fixture','encrypted','{}',now()-interval '2 hours' from generate_series(1,980)",
  )
  await admin(
    "update ironvellum_mcp.clients set created_at=now()-interval '2 minutes' where created_at>now()-interval '1 minute'",
  )
  err(await reg(), 'rate_limited')
  await admin("update ironvellum_mcp.clients set created_at=now()-interval '2 days'")
})
test('grant cleanup preserves approved and terminal drafts, account erasure removes private owner state', async () => {
  const uid = randomUUID()
  await admin("insert into auth.users(id,raw_user_meta_data) values ($1,'{}')", [uid])
  const a = await issue(scopes, null, uid)
  const d = ok(await call(a, 'create_workout_draft', { idempotencyKey: 'approved', draft })).draft
  const tombstone = ok(await call(a, 'create_workout_draft', { idempotencyKey: 'accepted', draft })).draft
  ok(await review(d.id, d.contentHash, 'approve', uid))
  ok(await review(tombstone.id, tombstone.contentHash, 'approve', uid))
  ok(await review(tombstone.id, tombstone.contentHash, 'accept', uid))
  await admin(
    "update ironvellum_mcp.drafts set created_at=now()-interval '93 days',expires_at=now()-interval '63 days',changed_at=case when status='accepted' then now()-interval '20 days' else now()-interval '92 days' end where owner_id=$1",
    [uid],
  )
  await admin(
    "update ironvellum_mcp.grants set created_at=now()-interval '182 days',expires_at=now()-interval '92 days' where id=$1",
    [a.grantId],
  )
  ok(await gateway('prune'))
  await db.exec('reset role')
  assert.equal(await sql('select count(*)::int v from ironvellum_mcp.grants where id=$1', [a.grantId]), 0)
  await as('authenticated', uid)
  assert.equal(ok(await sql('select public.ironvellum_mcp_draft($1) v', [d.id])).draft.status, 'approved')
  assert.equal(
    ok(await sql('select public.ironvellum_mcp_draft($1) v', [tombstone.id])).draft.status,
    'accepted',
  )
  ok(await review(d.id, d.contentHash, 'accept', uid))
  const active = await issue(scopes, a.clientId, uid)
  ok(await call(active, 'list_workouts'))
  await as('authenticated', uid)
  await db.query('select public.delete_my_account()')
  await db.exec('reset role')
  for (const table of ['grants', 'drafts', 'audit'])
    assert.equal(
      await sql('select count(*)::int v from ironvellum_mcp.' + table + ' where owner_id=$1', [uid]),
      0,
    )
  assert.equal(
    await sql('select count(*)::int v from ironvellum_mcp.tokens where grant_id=$1', [active.grantId]),
    0,
  )
  err(await gateway('access.load', { accessHash: active.accessHash }), 'invalid_token')
})
async function race(role, statement, firstArgs, secondArgs, beforeCommit = async () => {}) {
  const first = db.cluster.getPgClient('postgres', '127.0.0.1'),
    second = db.cluster.getPgClient('postgres', '127.0.0.1')
  try {
    await Promise.all([first.connect(), second.connect()])
    for (const connection of [first, second]) {
      await connection.query(
        "set lock_timeout='4s'; set statement_timeout='6s'; set idle_in_transaction_session_timeout='8s'",
      )
      await connection.query('set role ' + role)
      if (role === 'authenticated')
        await connection.query(
          "select set_config('probe.uid',$1,false), set_config('request.jwt.claims',$2,false)",
          [user, JSON.stringify({ sub: user })],
        )
    }
    await first.query('begin')
    ok((await first.query(statement, firstArgs)).rows[0].v)
    const contender = second.query(statement, secondArgs).then(
      (value) => ({ value }),
      (error) => ({ error }),
    )
    let blocked = false
    await db.exec('reset role')
    for (let i = 0; i < 100 && !blocked; i++) {
      blocked = await sql("select wait_event_type='Lock' v from pg_stat_activity where pid=$1", [
        second.processID,
      ])
      if (!blocked) await new Promise((r) => setTimeout(r, 10))
    }
    assert.equal(blocked, true, 'second independent backend must actually wait on the first transaction')
    await beforeCommit()
    await first.query('commit')
    const result = await contender
    if (result.error) throw result.error
    return result.value.rows[0].v
  } finally {
    try {
      if (first.processID) await first.query('rollback')
    } finally {
      await Promise.all([first.end(), second.end()])
    }
  }
}
if (native)
  test('the winning review transaction determines pending draft approval or rejection', async () => {
    const a = await issue()
    for (const first of ['approve', 'reject']) {
      const d = ok(await call(a, 'create_workout_draft', { draft, idempotencyKey: first })).draft
      const second = first === 'approve' ? 'reject' : 'approve'
      const result = await race(
        'authenticated',
        'select public.ironvellum_mcp_review_draft($1,$2,$3) v',
        [d.id, d.contentHash, first],
        [d.id, d.contentHash, second],
      )
      err(result, 'conflict')
      assert.equal(
        ok(await call(a, 'get_workout_draft', { id: d.id })).draft.status,
        first === 'approve' ? 'approved' : 'rejected',
      )
    }
  })
if (native)
  test('two live PostgreSQL connections serialize code and refresh replays and commit family revocation', async () => {
    const clientId = await register()
    for (const kind of ['code', 'refresh']) {
      let operation, initial
      if (kind === 'code') {
        const id = await request(clientId),
          codeHash = hash()
        ok(await consent(id, true, scopes, codeHash))
        operation = 'code.exchange'
        initial = {
          clientId,
          codeHash,
          resourceUrl,
          redirectUri,
          codeChallenge: challenge,
          accessHash: hash(),
          refreshHash: hash(),
        }
      } else {
        const a = await issue(scopes, clientId)
        operation = 'refresh.exchange'
        initial = {
          clientId,
          resourceUrl,
          refreshHash: a.refreshHash,
          newRefreshHash: hash(),
          accessHash: hash(),
          scopes,
        }
      }
      const repeated = {
        ...initial,
        accessHash: hash(),
        [kind === 'code' ? 'refreshHash' : 'newRefreshHash']: hash(),
      }
      const result = await race(
        'service_role',
        'select public.ironvellum_mcp_gateway($1,$2) v',
        [operation, initial],
        [operation, repeated],
      )
      err(result, 'invalid_grant')
      err(await gateway('access.load', { accessHash: initial.accessHash }), 'invalid_token')
    }
  })
for (const [description, approved, selection, expected] of [
  ['multidimensional approval', true, [['training:read']], 'invalid_scope'],
  ['null denial', false, null, 'invalid_request'],
])
  test('malformed consent leaves its request open: ' + description, async () => {
    const client = await register(),
      requestId = await request(client)
    err(await consent(requestId, approved, selection, approved ? hash() : null), expected)
    assert.equal(ok(await gateway('authorization.get', { requestId })).requestId, requestId)
    ok(await consent(requestId, false, [], null))
  })
if (native)
  for (const kind of ['registration', 'draft'])
    test('queued ' + kind + ' uses its lock admission time', async () => {
      const registration = kind === 'registration'
      const a = registration ? null : await issue()
      const operation = registration ? 'client.register' : 'tool.call'
      const args = (id) =>
        registration
          ? {
              clientId: id,
              keyVerification,
              clientName: 'Timed',
              metadataCiphertext: 'encrypted',
              redirectUris: [redirectUri],
            }
          : { accessHash: a.accessHash, tool: 'create_workout_draft', args: { idempotencyKey: id, draft } }
      const secondId = randomUUID()
      let releaseTime
      const result = ok(
        await race(
          'service_role',
          'select public.ironvellum_mcp_gateway($1,$2) v',
          [operation, args(randomUUID())],
          [operation, args(secondId)],
          async () => {
            releaseTime = await sql('select clock_timestamp()::text v')
          },
        ),
      )
      await db.exec('reset role')
      const check = registration
        ? 'select created_at >= $2::timestamptz v from ironvellum_mcp.clients where id=$1'
        : "select created_at >= $2::timestamptz and expires_at=created_at+interval '30 days' v from ironvellum_mcp.drafts where id=$1"
      assert.equal(await sql(check, [registration ? secondId : result.draft.id, releaseTime]), true)
    })
test('public authorization creation enforces rolling per-client and service-wide limits', async () => {
  await admin("update ironvellum_mcp.requests set expires_at=now()-interval '1 day'")
  const clients = []
  for (let i = 0; i < 7; i++) clients.push(await register())
  const template = {
    resourceUrl,
    redirectUri,
    redirectUriExplicit: true,
    scopes,
    codeChallenge: challenge,
    state: null,
  }
  const args = (clientId) => ({ ...template, clientId })
  for (let i = 0; i < 19; i++) {
    const admission = ok(await gateway('authorization.create', args(clients[0])))
    if (i === 0) ok(await consent(admission.requestId, false, [], null))
  }
  if (native) {
    const params = ['authorization.create', args(clients[0])]
    err(
      await race('service_role', 'select public.ironvellum_mcp_gateway($1,$2) v', params, params),
      'rate_limited',
    )
  } else {
    ok(await gateway('authorization.create', args(clients[0])))
    err(await gateway('authorization.create', args(clients[0])), 'rate_limited')
  }
  for (const clientId of clients.slice(1, 6)) {
    for (let i = 0; i < 20; i++) ok(await gateway('authorization.create', args(clientId)))
  }
  err(await gateway('authorization.create', args(clients[6])), 'rate_limited')
  // Move all admissions outside their rolling minute, keeping their requests pending.
  await admin("update ironvellum_mcp.requests set expires_at=now()+interval '8 minutes'")
  ok(await gateway('authorization.create', args(clients[6])))
})
test('paged draft recovery follows owner and precise creation order after a status change', async () => {
  await admin('begin')
  try {
    const uid = randomUUID()
    await admin("insert into auth.users(id,raw_user_meta_data) values ($1,'{}')", [uid])
    const a = await issue(scopes, null, uid)
    const oldest = ok(await call(a, 'create_workout_draft', {idempotencyKey:'older', draft})).draft
    ok(await review(oldest.id, oldest.contentHash, 'approve', uid))
    await admin(`insert into ironvellum_mcp.drafts(owner_id,client_id,grant_id,idempotency_key,content,content_hash,created_at)
      select owner_id,client_id,grant_id,i::text,content,content_hash,created_at + interval '1 microsecond' * (i/2+1)
      from ironvellum_mcp.drafts cross join generate_series(1,50) i where id=$1`, [oldest.id])
    const page = (n, cursor = null) => sql('select public.ironvellum_mcp_drafts_page($1,$2) v', [n,cursor])
    await as('authenticated',uid)
    const first = ok(await page(50))
    assert.deepEqual(Object.keys(first).sort(), ['drafts','nextCursor','ok','schemaVersion'])
    assert.equal(first.drafts.length,50)
    assert.ok(first.nextCursor)
    assert.ok(first.drafts.every(d => d.status === 'pending' && d.id !== oldest.id))
    err(await page(51),'invalid_arguments')
    err(await page(50,'malformed'),'invalid_arguments')
    await as('authenticated',other)
    err(await page(50,first.nextCursor),'invalid_arguments')
    await as('authenticated',uid)
    const last = ok(await page(50,first.nextCursor))
    assert.equal(last.nextCursor,null)
    assert.deepEqual(last.drafts.map(d=>[d.id,d.status]),[[oldest.id,'approved']])
    ok(await review(oldest.id,oldest.contentHash,'accept',uid))
    assert.deepEqual(ok(await page(50)).drafts,first.drafts)
    const anchor = first.drafts.at(-1)
    ok(await review(anchor.id,anchor.contentHash,'reject',uid))
    assert.deepEqual(ok(await page(50,first.nextCursor)).drafts,[])
    await as('anon')
    await assert.rejects(page(1),{code:'42501'})
  } finally { await db.exec('rollback') }
})

test('client pool cap, bounded unused retention, active requests and historical consent', async () => {
  await admin('begin')
  try {
    await admin("update ironvellum_mcp.clients set created_at=now()-interval '3 days'")
    const idle = await register(), active = await register(), young = await register()
    const connected = await issue()
    const old = [idle,active,connected.clientId]
    await admin("update ironvellum_mcp.clients set created_at=now()-interval '2 days' where id=any($1)",[old])
    await request(active)
    await admin("delete from ironvellum_mcp.grants where id=$1",[connected.grantId])
    await admin("delete from ironvellum_mcp.requests where client_id=$1",[connected.clientId])
    await admin("insert into ironvellum_mcp.clients(id,name,ciphertext,redirects,created_at) values('legacy-unknown','Legacy','fixture','{}',now()-interval '3 days')")
    ok(await gateway('prune'))
    err(await gateway('client.get',{clientId:idle}),'not_found')
    for (const id of [active,young,connected.clientId,'legacy-unknown']) ok(await gateway('client.get',{clientId:id}))
    await admin(`insert into ironvellum_mcp.clients(id,name,ciphertext,redirects,created_at,ever_consented)
      select gen_random_uuid()::text,'fixture','cipher','{}', now()-interval '3 days',false
      from generate_series(1,(select 10000-count(*) from ironvellum_mcp.clients))`)
    const reg = () => gateway('client.register',{clientId:randomUUID(),clientName:'test',metadataCiphertext:'cipher',redirectUris:[redirectUri],keyVerification})
    err(await reg(),'rate_limited')
    const before = await admin('select count(*)::int n from ironvellum_mcp.clients')
    ok(await gateway('prune'))
    const after = await admin('select count(*)::int n from ironvellum_mcp.clients')
    assert.equal(before.rows[0].n-after.rows[0].n,200)
    ok(await reg())
    await admin("update ironvellum_mcp.clients set created_at=now()-interval '2 days' where created_at>now()-interval '1 day'")
    for (let i=0; i<20; i++) ok(await reg())
    ok(await gateway('prune'))
    err(await reg(),'rate_limited')
    await admin("update ironvellum_mcp.clients set created_at=now()-interval '2 minutes' where created_at>now()-interval '1 minute'")
    await admin(`insert into ironvellum_mcp.clients(id,name,ciphertext,redirects,created_at,ever_consented)
      select gen_random_uuid()::text,'recent','cipher','{}',now()-interval '23 hours',false from generate_series(1,980)`)
    ok(await gateway('prune'))
    err(await reg(),'rate_limited')
  } finally { await db.exec('rollback') }
})

if (native) test('pruning waits for in-flight first authorization before deciding a client is unused', async () => {
  const id = await register()
  await admin("update ironvellum_mcp.clients set created_at=now()-interval '2 days' where id=$1",[id])
  const fields = {clientId:id,resourceUrl,redirectUri,redirectUriExplicit:true,scopes,codeChallenge:challenge,state:null}
  ok(await race('service_role','select public.ironvellum_mcp_gateway($1,$2) v',['authorization.create',fields],['prune',{}]))
  ok(await gateway('client.get',{clientId:id}))
})

test('canonical HTTPS IPv6 resource and callback reach configuration and registration', async () => {
  await admin('begin')
  try {
    await admin('truncate ironvellum_mcp.config,ironvellum_mcp.clients cascade')
    await admin('truncate ironvellum_mcp.movements')
    const addr = 'https://[2001:db8::17]:8443'
    ok(await gateway('configuration.configure',{...configure,resourceUrl:addr+'/mcp'}))
    const reg = url => gateway('client.register',{clientId:randomUUID(),clientName:'IPv6',metadataCiphertext:'cipher',redirectUris:[url],keyVerification})
    for (const url of [addr+'/cb?route=1','https://[::]/cb','https://[::1]/cb','https://[::ffff:c000:201]/cb'])
      ok(await reg(url))
    for (const bad of ['[2001:0db8::17]', '[2001:::17]', '[::1]:65536','[::1]:443','[::1]:080']) {
      err(await reg('https://'+bad+'/cb'),'invalid_arguments')
    }
  } finally { await db.exec('rollback') }
})

test('indexed boards return the same eight shadow fields under each reader’s permissions', async () => {
  await admin('begin')
  try {
    const ids = Array.from({ length: 7 }, () => randomUUID())
    for (const [i, id] of ids.entries()) {
      await db.query("insert into auth.users(id,raw_user_meta_data) values($1,jsonb_build_object('display_name',$2::text))",
        [id, 'Board plan ' + i])
      await db.query("update profiles set visibility='public', shadow_essence=$2 where id=$1", [id, i + 1])
    }
    await db.query("update profiles set visibility='private' where id=any($1::uuid[])", [[ids[0], ids[3]]])
    await db.query("update profiles set visibility='friends' where id=any($1::uuid[])", [[ids[2], ids[4]]])
    await db.query('insert into friendships(requester_id,addressee_id,accepted) values($1,$2,true)', [ids[0], ids[2]])
    await db.query('insert into blocks(blocker_id,blocked_id) values($1,$2),($3,$1)', [ids[0], ids[5], ids[6]])
    const fields = 'id,display_name,current_title_id,level,shadow_essence,shadow_count,shadow_rate,current_crest_id'
    const page = ' where id=any($1::uuid[]) order by shadow_essence desc limit 100'
    for (const id of ids) {
      await as('authenticated', id)
      const view = (await db.query('select * from public.shadow_board' + page, [ids])).rows
      const table = (await db.query('select ' + fields + ' from public.profiles' + page, [ids])).rows
      assert.deepEqual(table, view)
      if (id === ids[0]) assert.deepEqual(table.map(row => row.id), [ids[2], ids[1], ids[0]])
    }
  } finally { await admin('rollback') }
})

test('workout lookups preserve canonical IDs, timestamps and owner visibility', async () => {
  await admin('begin')
  try {
    const owner = randomUUID()
    const outsider = randomUUID()
    await db.query("insert into auth.users(id,raw_user_meta_data) values($1,'{}'),($2,'{}')", [owner, outsider])
    const ids = ['aaaaaaaa-0000-4000-8000-000000000001','bbbbbbbb-0000-4000-8000-000000000002']
    const label = 'fixture'
    for (const table of ['sessions', 'imported_sessions']) {
      for (const [i, id] of ids.entries()) {
        await db.query('insert into ' + table + '(id,user_id,local_id,label,started_at,completed_at) ' +
          "values($1,$2,$3,$4,'2024-01-01','2024-01-01 00:00:00.123456+00')", [id, owner, i + 1, label])
      }
    }
    const full = await sql("select ironvellum_mcp.workouts($1,'list_workouts','{}') v", [owner])
    const seen = []
    let cursor
    for (let page = 0; page < 5; page++) {
      const args = cursor ? { limit: 1, cursor } : { limit: 1 }
      const part = ok(await sql("select ironvellum_mcp.workouts($1,'list_workouts',$2) v", [owner, JSON.stringify(args)]))
      seen.push(...part.workouts)
      cursor = part.nextCursor
      if (!cursor) break
    }
    assert.equal(seen.length, 4)
    assert.deepEqual(seen, full.workouts)
    assert.deepEqual(seen.map(row => row.id), ['synced:', 'imported:'].flatMap(src => [...ids].reverse().map(id => src + id)))
    for (const id of [ids[0].toUpperCase(), 'not-a-uuid', ids[0] + ':tail']) {
      err(await sql("select ironvellum_mcp.workouts($1,'get_workout',jsonb_build_object('id',$2::text)) v",
        [owner, 'synced:' + id]), 'not_found')
    }
    err(await sql("select ironvellum_mcp.workouts($1,'get_workout',jsonb_build_object('id',$2::text)) v",
      [outsider, 'synced:' + ids[0]]), 'not_found')
  } finally { await admin('rollback') }
})

test('ranked reads and MCP workout pages use bounded index scans on training-scale data', async t => {
  await admin('begin')
  try {
    const owner = randomUUID(), otherOwner = randomUUID()
    await db.query("insert into auth.users(id,raw_user_meta_data) values($1,'{}'),($2,'{}')", [owner, otherOwner])
    await db.query("insert into auth.users(id,raw_user_meta_data) select md5('plan-profile-'||i)::uuid, " +
      "jsonb_build_object('display_name','PlanProfile'||i) from generate_series(1,2000) i")
    await db.query("update profiles set total_xp=substring(display_name from 12)::int, " +
      "shadow_essence=substring(display_name from 12)::int, " +
      "visibility=(case when substring(display_name from 12)::int % 10 = 0 then 'private' else 'public' end)::profile_visibility " +
      "where display_name like 'PlanProfile%'")
    for (const table of ['sessions', 'imported_sessions']) {
      await db.query("insert into " + table + "(id,user_id,local_id,label,started_at,completed_at) " +
        "select md5($3::text||i)::uuid, case when i%10=0 then $2::uuid else $1::uuid end, i,'Workout', " +
        "timestamptz '2020-01-01'+(i/4)*interval '1 hour', timestamptz '2020-01-01'+(i/4+1)*interval '1 hour' " +
        "from generate_series(1,5000) i", [owner, otherOwner, 'plan-' + table])
    }
    await db.exec('analyze profiles; analyze sessions; analyze imported_sessions')
    const explain = async (label, statement, values = []) => {
      const result = (await db.query('explain (analyze,buffers,format json) ' + statement, values)).rows[0]['QUERY PLAN'][0]
      const flatten = node => [node, ...(node.Plans ?? []).flatMap(flatten)]
      const nodes = flatten(result.Plan)
      t.diagnostic(label + ': ' + result['Execution Time'] + ' ms, ' + result.Plan['Shared Hit Blocks'] +
        ' shared-buffer hits, ' + nodes.filter(node => node['Index Name']).map(node => node['Index Name']).join(', '))
      return nodes
    }
    await as('authenticated', owner)
    const shadow = 'id,display_name,current_title_id,level,shadow_essence,shadow_count,shadow_rate,current_crest_id'
    for (const [table, fields, column, index] of [
      ['leaderboard', '*', 'total_xp', 'profiles_total_xp_idx'],
      ['profiles', shadow, 'shadow_essence', 'profiles_shadow_essence_idx'],
    ]) {
      const nodes = await explain(column, 'select ' + fields + ' from ' + table + ' order by ' + column + ' desc limit 100')
      assert.equal(nodes[0]['Actual Rows'], 100)
      assert.ok(nodes.some(node => node['Index Name'] === index && node['Actual Rows'] <= 100))
    }
    await db.exec('reset role')
    const helper = async (signature, params) => {
      let body = await sql('select prosrc v from pg_proc where oid=$1::regprocedure', [signature])
      for (const [i, param] of params.entries()) body = body.replaceAll(new RegExp('\\b' + param + '\\b', 'g'), () => '$' + (i + 1))
      return body
    }
    const point = await helper('ironvellum_mcp.workout_by_ref(uuid,text)', ['p_owner','p_ref'])
    const page = await helper('ironvellum_mcp.workout_page(uuid,timestamptz,text,integer)', ['p_owner','p_cutoff','p_ref','p_limit'])
    const cursor = (await db.query('select id, ended::text from ironvellum_mcp.history($1) ' +
      'order by ended desc,id desc offset 6500 limit 1', [owner])).rows[0]
    const oldRead = 'select * from ironvellum_mcp.history($1) h where h.id=$2'
    const oldPoint = await explain('schema 36 workout lookup', oldRead, [owner, cursor.id])
    assert.equal(oldPoint[0]['Rows Removed by Filter'], 8999)
    const newPoint = await explain('workout lookup', point, [owner, cursor.id])
    assert.ok(newPoint.some(node => /^(imported_)?sessions_pkey$/.test(node['Index Name'] ?? '') && node['Actual Rows'] === 1))
    await db.exec('prepare measured_workout_page(uuid,timestamptz,text,integer) as ' + page)
    await db.exec('set local plan_cache_mode=force_generic_plan')
    for (const [cutoff, ref] of [[null,null], [cursor.ended,cursor.id]]) {
      const args = [owner, cutoff, ref, 21]
      const oldPage = 'select * from ironvellum_mcp.history($1) where $2::timestamptz is null or ' +
        '(ended,id)<($2,$3) order by ended desc,id desc limit $4'
      const before = await db.query(oldPage, args)
      assert.equal(before.rows.length, 21)
      assert.deepEqual((await db.query(page, args)).rows, before.rows)
      const execution = await sql("select format('execute measured_workout_page(%L::uuid,%L::timestamptz,%L::text,21)', " +
        "$1::uuid,$2::timestamptz,$3::text) v", args.slice(0,3))
      const nodes = await explain(ref ? 'later workout page' : 'first workout page', execution)
      const scans = nodes.filter(node => ['sessions','imported_sessions'].includes(node['Relation Name']))
      assert.equal(scans.length, 2)
      assert.ok(scans.every(node => node['Node Type'].includes('Index') && node['Actual Rows'] < 100))
    }
    await db.exec('deallocate measured_workout_page')
  } finally { await admin('rollback') }
})

test('replays baseline and hosted patches, runs schema and social assertions', async () => {
  await db.exec('reset role')
  await db.exec(baseline)
  const patch = await file(upgrade)
  const performance = await file(readUpgrade)
  const activity = await file(activityUpgrade)
  const definitions = async () => (await db.query(`
    select p.oid::regprocedure::text as signature, replace(pg_get_functiondef(p.oid),chr(13),'') as definition
    from pg_proc p join pg_namespace n on n.oid=p.pronamespace
    where n.nspname='ironvellum_mcp' or n.nspname='public' and p.proname='ironvellum_mcp_gateway'
    order by signature
  `)).rows
  const freshDefinitions = await definitions()
  const indexes = async () => (await db.query(`
    select indexdef from pg_indexes where schemaname='public' and indexname in
      ('profiles_total_xp_idx','profiles_shadow_essence_idx','imported_sessions_user_completed_idx')
    order by indexname
  `)).rows
  const freshIndexes = await indexes()
  assert.equal(freshIndexes.length, 3)
  await db.exec(patch)
  await db.exec(performance)
  await db.exec(performance)
  await db.exec(activity)
  await db.exec(activity)
  for (const [path] of laterUpgrades) {
    await db.exec(await file(path))
    await db.exec(await file(path))
  }
  assert.deepEqual(await definitions(), freshDefinitions)
  assert.deepEqual(await indexes(), freshIndexes)
  const assertions = await file('supabase/test/assert_all.sql')
  await db.exec(assertions.replace(/^\\set ON_ERROR_STOP 1\r?$/m, ''))
  assert.equal(await sql('select public.schema_version() v'), laterUpgrades.at(-1)[1])
  for (const path of [
    'supabase/test/reset_seed.sql',
    'supabase/test/reset.sql',
    'supabase/test/assert_reset.sql',
  ]) {
    await db.exec((await file(path)).replace(/^\\set ON_ERROR_STOP 1\r?$/m, ''))
  }
  assert.equal(await sql("select to_regnamespace('ironvellum_mcp') v"), null)
  const oldSchema = baseline.split('-- MCP schema 36.')[0]
  await db.exec(oldSchema)
  await db.exec(await file('supabase/hosted/2026-11-20-rolling-lift-marks.sql'))
  assert.equal(await sql('select public.schema_version() v'), 35)
  await db.exec(patch)
  assert.equal(await sql('select public.schema_version() v'), 36)
  assert.deepEqual(await indexes(), [])
  await db.exec(performance)
  assert.equal(await sql('select public.schema_version() v'), 37)
  await db.exec(activity)
  assert.equal(await sql('select public.schema_version() v'), 38)
  for (const [path, version] of laterUpgrades) {
    await db.exec(await file(path))
    assert.equal(await sql('select public.schema_version() v'), version)
  }
  assert.deepEqual(await definitions(), freshDefinitions)
  assert.deepEqual(await indexes(), freshIndexes)
  await db.exec(assertions.replace(/^\\set ON_ERROR_STOP 1\r?$/m, ''))
})
test('reset aborts and rolls back when an operator view depends on MCP storage', async () => {
  await db.exec(
    'create schema operator_views; create view operator_views.connected_apps as select name from ironvellum_mcp.clients',
  )
  const count = await sql('select count(*)::int v from auth.users')
  assert.ok(count > 0)
  try {
    await assert.rejects(db.exec(await file('supabase/test/reset.sql')), { code: '2BP01' })
  } finally {
    await db.exec('rollback')
  }
  assert.equal(await sql('select count(*)::int v from auth.users'), count)
  assert.equal(await sql("select to_regclass('operator_views.connected_apps') is not null v"), true)
  assert.equal(await sql("select to_regprocedure('public.ironvellum_mcp_connections()') is not null v"), true)
  await db.exec('drop view operator_views.connected_apps; drop schema operator_views')
  await db.exec(await file('supabase/test/reset.sql'))
  await db.exec((await file('supabase/test/assert_reset.sql')).replace(/^\\set ON_ERROR_STOP 1\r?$/m, ''))
  // The same operator reset also supports a database without the optional MCP schema.
  await db.exec(await file('supabase/test/reset.sql'))
})
