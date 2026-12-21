// The social data layer (phase 2): the same tables, views and RPCs the app calls, so the server's own rules (RLS, triggers,
// limits) are the only rules. Every method names the one table, view or RPC it reads in its comment; none touches an
// owner-only table (web_snapshots, imported_*, session_set_details, cloud_archives).
//
// A method throws the raw supabase-js error; screens turn it into a sentence with explain(). Nothing here is optimistic
// beyond what the app does.

/** @typedef {{
 *  feed(o:{beforeMs?:number, limit?:number}): Promise<any[]>,                          // public_feed
 *  workoutFeedRow(sessionId:string): Promise<any|null>,                                // public_feed filtered to one session (the owner's allies line)
 *  react(sessionId:string, kind:'salute'|'iron'|'flame'|null): Promise<void>,          // session_likes
 *  reactors(sessionId:string): Promise<any[]>, comments(sessionId:string): Promise<any[]>,
 *  addComment(sessionId:string, body:string): Promise<any>, deleteComment(id:string): Promise<void>,
 *  inbox(): Promise<{items:any[], seenAtMs:number|null}>, markInboxSeen(): Promise<void>,   // my_inbox, mark_inbox_seen, inbox_seen
 *  friends(): Promise<any[]>, findHunter(name:string): Promise<{id:string,displayName:string}|null>,
 *  requestFriend(userId:string): Promise<void>, acceptFriend(userId:string): Promise<void>, declineFriendRequest(userId:string): Promise<boolean>, removeFriend(userId:string): Promise<void>,
 *  lifter(userId:string): Promise<any>, lifterWorkout(sessionId:string): Promise<any>,
 *  leaderboard(): Promise<any[]>, workoutXpLeaderboard(): Promise<any[]>, liftBoard(): Promise<any[]>, shadowBoard(): Promise<any[]>,
 *  blocked(): Promise<{userId:string,name:string|null}[]>,                            // blocks (blocked_name is filled by the server)
 *  mute(userId:string): Promise<void>, unmute(userId:string): Promise<void>, block(userId:string): Promise<void>, unblock(userId:string): Promise<void>,
 *  report(r:{targetUserId:string, sessionId?:string, commentId?:string, reason:'spam'|'abuse'|'cheating'|'other', note:string}): Promise<void>,
 *  circle(): Promise<any|null>, createCircle(name:string): Promise<void>, joinCircle(code:string): Promise<'joined'|'no_such_code'|'closed'|'full'|'throttled'>,
 *  leaveCircle(): Promise<void>, setCircleGoal(n:number): Promise<void>, setCircleName(name:string): Promise<void>,
 *  rotateCircleCode(): Promise<void>, kickCircleMember(userId:string): Promise<void>, circleBonuses(): Promise<any[]> }} SocialSource */

export const METHODS = ['feed', 'workoutFeedRow', 'react', 'reactors', 'comments', 'addComment', 'deleteComment', 'inbox', 'markInboxSeen', 'friends', 'findHunter',
  'requestFriend', 'acceptFriend', 'declineFriendRequest', 'removeFriend', 'lifter', 'lifterWorkout', 'leaderboard', 'workoutXpLeaderboard', 'liftBoard', 'shadowBoard', 'mute', 'unmute', 'block',
  'unblock', 'blocked', 'report', 'circle', 'createCircle', 'joinCircle', 'leaveCircle', 'setCircleGoal', 'setCircleName', 'rotateCircleCode',
  'kickCircleMember', 'circleBonuses'];

/** A method whose screen has not landed yet: the error maps to a plain sentence, never a stack. */
export class NotYet extends Error {
  constructor(method) { super(`${method} is not available yet`); this.name = 'NotYet'; this.method = method; }
}
const notYet = method => async () => { throw new NotYet(method); };

export const FEED_PAGE = 50;
export const COMMENT_LIMIT = 200;

/** Awaits a PostgREST query and throws its error; returns `{ data, count }`. */
export async function checked(query) {
  const { data, error, count } = await query;
  if (error) throw error;
  return { data, count };
}
export const rowsOf = async query => (await checked(query)).data ?? [];

const iso = ms => new Date(ms).toISOString();
// Selecting the fields feedRow uses lets Postgres skip the other set aggregates.
const FEED_COLUMNS = [
  'session_id', 'user_id', 'display_name', 'current_title_id', 'current_crest_id', 'level', 'label', 'title', 'note',
  'completed_at', 'duration_sec', 'xp_awarded', 'strength_score', 'sets_done', 'reps_done', 'held_seconds', 'attempts_done', 'distance_m', 'hardest_grade', 'like_count', 'liked_by_me', 'top_movements',
  'best_set', 'comment_count', 'reactions', 'my_reaction', 'edited_at', 'feed_card',
].join(',');
const COMMENT_COLUMNS = 'id,session_id,user_id,author_name,body,created_at';
export const REACTIONS = ['salute', 'iron', 'flame'];

const feedRow = r => ({
  sessionId: r.session_id, userId: r.user_id, name: r.display_name, titleId: r.current_title_id, crestId: r.current_crest_id, level: r.level,
  label: r.label, title: r.title, note: r.note, completedAtMs: Date.parse(r.completed_at), durationSec: r.duration_sec, xp: r.xp_awarded,
  strength: r.strength_score, setsDone: r.sets_done, repsDone: r.reps_done ?? 0, heldSeconds: r.held_seconds ?? 0,
  attemptsDone: r.attempts_done ?? 0, distanceM: r.distance_m ?? null, latestGrade: r.hardest_grade ?? null,
  likeCount: r.like_count ?? 0, likedByMe: !!r.liked_by_me, topMovements: r.top_movements,
  bestSet: r.best_set, commentCount: r.comment_count ?? 0, reactions: r.reactions ?? {},
  myReaction: REACTIONS.includes(r.my_reaction) ? r.my_reaction : null, editedAt: r.edited_at ?? null, card: r.feed_card ?? null,
});
const commentRow = r => ({ id: r.id, sessionId: r.session_id, userId: r.user_id, authorName: r.author_name, body: r.body, createdAtMs: Date.parse(r.created_at) });

function feedApi(client, userId) {
  return {
    // public_feed
    async feed({ beforeMs, limit = FEED_PAGE } = {}) {
      let query = client.from('public_feed').select(FEED_COLUMNS).order('completed_at', { ascending: false }).limit(limit);
      if (beforeMs != null) query = query.lt('completed_at', iso(beforeMs));
      return (await rowsOf(query)).map(feedRow);
    },
    // public_feed filtered to one of the owner's own sessions: the reaction and comment counts of the allies line
    async workoutFeedRow(sessionId) {
      const { data } = await checked(client.from('public_feed').select('session_id,reactions,comment_count').eq('session_id', sessionId).maybeSingle());
      return data ? { sessionId: data.session_id, reactions: data.reactions ?? {}, commentCount: data.comment_count ?? 0 } : null;
    },
    // session_likes: a merge on (session_id, user_id), so switching kind is the conflict path; null deletes my row
    async react(sessionId, kind) {
      if (kind == null) { await checked(client.from('session_likes').delete().eq('session_id', sessionId).eq('user_id', userId)); return; }
      await checked(client.from('session_likes').upsert({ session_id: sessionId, user_id: userId, kind }, { onConflict: 'session_id,user_id' }));
    },
    // session_likes embedding profiles(display_name): names without a second request; capped at 50
    async reactors(sessionId) {
      const rows = await rowsOf(client.from('session_likes').select('user_id,kind,created_at,profiles(display_name)').eq('session_id', sessionId).order('created_at', { ascending: false }).limit(50));
      return rows.map(r => ({ userId: r.user_id, name: r.profiles?.display_name ?? null, kind: REACTIONS.includes(r.kind) ? r.kind : null, atMs: Date.parse(r.created_at) }));
    },
    // session_comments, oldest first, at the server's per-workout ceiling so the thread is whole
    async comments(sessionId) {
      return (await rowsOf(client.from('session_comments').select(COMMENT_COLUMNS).eq('session_id', sessionId).order('created_at', { ascending: true }).limit(COMMENT_LIMIT))).map(commentRow);
    },
    // session_comments insert of (session_id, user_id, body) only, read back for the server's author_name and created_at
    async addComment(sessionId, body) {
      const { data } = await checked(client.from('session_comments').insert({ session_id: sessionId, user_id: userId, body }).select(COMMENT_COLUMNS).single());
      return commentRow(data);
    },
    // session_comments delete asking the rows back: RLS answers a refused delete with zero rows, not an error
    async deleteComment(id) {
      const { data } = await checked(client.from('session_comments').delete().eq('id', id).select('id'));
      if (!data?.length) { const gone = new Error('comment gone'); gone.name = 'CommentGone'; throw gone; }
    },
  };
}

function safetyApi(client, userId) {
  const plain = async query => { try { await checked(query); } catch (error) { if (error?.code !== '23505') throw error; } };
  return {
    // mutes / blocks: already muted or blocked (23505) is success
    mute: id => plain(client.from('mutes').insert({ muter_id: userId, muted_id: id })),
    unmute: async id => { await checked(client.from('mutes').delete().eq('muter_id', userId).eq('muted_id', id)); },
    block: id => plain(client.from('blocks').insert({ blocker_id: userId, blocked_id: id })),
    unblock: async id => { await checked(client.from('blocks').delete().eq('blocker_id', userId).eq('blocked_id', id)); },
    // reports: write-only, nothing is selected back (no client can read reports)
    async report({ targetUserId, sessionId, commentId, reason, note }) {
      const row = { reporter_id: userId, target_user_id: targetUserId, reason, note: String(note ?? '').trim() };
      if (sessionId) row.session_id = sessionId;
      if (commentId) row.comment_id = commentId;
      await checked(client.from('reports').insert(row));
    },
  };
}

const KNOWN_INBOX_KINDS = new Set(['request', 'accepted', 'comment', 'reply', 'reaction', 'band_join', 'circle_join', 'band_goal', 'circle_goal', 'circle_left', 'circle_keeper', 'circle_removed']);
// The wire kinds keep their original spelling ("band_*"); the circle_* spellings are accepted too, as the app does.
const INBOX_KIND = { band_join: 'circle_join', band_goal: 'circle_goal' };

/** One my_inbox() row as an item, or null for a row this viewer cannot show (unknown kind or reaction, or a comment or reaction without its workout). */
export function inboxItem(r) {
  if (!KNOWN_INBOX_KINDS.has(r.kind)) return null;
  const kind = INBOX_KIND[r.kind] ?? r.kind, at = Date.parse(r.occurred_at);
  if (!Number.isFinite(at)) return null;
  if (['comment', 'reply', 'reaction'].includes(kind) && !r.session_id) return null;
  if (['comment', 'reply'].includes(kind) && !r.comment_id) return null;
  if (kind === 'reaction' && !REACTIONS.includes(r.reaction)) return null;
  return { kind, occurredAtMs: at, actorId: r.actor_id, actorName: r.actor_name || null, sessionId: r.session_id ?? null, headline: r.session_headline ?? '', commentId: r.comment_id ?? null, body: r.body ?? '', reaction: r.reaction ?? null };
}

function inboxApi(client, userId) {
  return {
    // my_inbox() (derived on the server, never stored) and inbox_seen.seen_at: unread is the phone's own rule over these two
    async inbox() {
      const rows = (await checked(client.rpc('my_inbox'))).data ?? [];
      const seen = (await rowsOf(client.from('inbox_seen').select('seen_at').eq('user_id', userId)))[0];
      return { items: rows.map(inboxItem).filter(Boolean), seenAtMs: seen ? Date.parse(seen.seen_at) : null };
    },
    // mark_inbox_seen: no argument, so the server's clock stamps it (a phone or browser clock running behind would leave items unread)
    async markInboxSeen() { await checked(client.rpc('mark_inbox_seen')); },
    // friendships: accepting asks the updated rows back (RLS turns a refused update into zero rows, not an error)
    async acceptFriend(otherId) {
      const { data } = await checked(client.from('friendships').update({ accepted: true }).eq('requester_id', otherId).eq('addressee_id', userId).select('requester_id'));
      if (!data?.length) { const none = new Error('no pending request'); none.name = 'NoPending'; throw none; }
    },
    // Only an incoming request that is still pending can be declined.
    async declineFriendRequest(otherId) {
      const { data } = await checked(client.from('friendships').delete().eq('requester_id', otherId).eq('addressee_id', userId).eq('accepted', false).select('requester_id'));
      return !!data?.length;
    },
    // friendships: ends an alliance or withdraws or declines a pending request, whichever side made the row
    async removeFriend(otherId) {
      await checked(client.from('friendships').delete().or(`and(requester_id.eq.${userId},addressee_id.eq.${otherId}),and(requester_id.eq.${otherId},addressee_id.eq.${userId})`));
    },
  };
}

const ALLY_COLUMNS = 'id,display_name,current_title_id,current_crest_id,level';
const PROFILE_COLUMNS = `${ALLY_COLUMNS},total_xp,streak_days,titles_count,lifetime_strength`;
const PROFILE_BATCH_SIZE = 50;
const person = (p, name) => ({ name: name ?? p?.display_name ?? null, level: p?.level ?? null, titleId: p?.current_title_id ?? null, crestId: p?.current_crest_id ?? null });
const named = (message, name) => { const error = new Error(message); error.name = name; return error; };

function alliesApi(client, userId) {
  return {
    // friendships (rows where I am a party) plus the counterpart profiles; a hidden profile yields no entry, and an incoming request borrows
    // its sender's name from my_inbox (names are public through find_hunter), as the phone does
    async friends() {
      const rows = await rowsOf(client.from('friendships').select('*').or(`requester_id.eq.${userId},addressee_id.eq.${userId}`));
      const others = rows.map(r => (r.requester_id === userId ? r.addressee_id : r.requester_id));
      const profiles = {};
      // Supabase encodes the IDs in the GET URL, so an alliance list can exceed a proxy's request limit.
      for (let start = 0; start < others.length; start += PROFILE_BATCH_SIZE) {
        const batch = await rowsOf(client.from('profiles').select(ALLY_COLUMNS).in('id', others.slice(start, start + PROFILE_BATCH_SIZE)));
        for (const p of batch) profiles[p.id] = p;
      }
      let inboxNames = {};
      if (rows.some(r => !r.accepted && r.addressee_id === userId && !profiles[r.requester_id])) {
        try { inboxNames = Object.fromEntries(((await checked(client.rpc('my_inbox'))).data ?? []).filter(r => r.kind === 'request').map(r => [r.actor_id, r.actor_name])); } catch { inboxNames = {}; }
      }
      return rows.map(r => {
        const id = r.requester_id === userId ? r.addressee_id : r.requester_id, p = profiles[id];
        return { userId: id, ...person(p, p?.display_name ?? (inboxNames[id] || null)), accepted: !!r.accepted, incoming: r.addressee_id === userId && !r.accepted, acceptedAtMs: r.accepted_at ? Date.parse(r.accepted_at) : null };
      });
    },
    // blocks I made: the server keeps blocked_name because a blocked profile turns unreadable
    async blocked() {
      return (await rowsOf(client.from('blocks').select('blocked_id,blocked_name').eq('blocker_id', userId).order('created_at', { ascending: false }))).map(r => ({ userId: r.blocked_id, name: r.blocked_name || null }));
    },
    // rpc find_hunter(name): an exact, trimmed, case-insensitive match returning only (id, display_name)
    async findHunter(name) {
      const rows = (await checked(client.rpc('find_hunter', { name }))).data ?? [];
      const exact = rows.find(r => String(r.display_name).toLowerCase() === String(name).toLowerCase());
      return exact ? { id: exact.id, displayName: exact.display_name } : null;
    },
    // friendships insert of (requester_id, addressee_id, accepted:false); a duplicate (23505) is the caller's sentence
    async requestFriend(otherId) { await checked(client.from('friendships').insert({ requester_id: userId, addressee_id: otherId, accepted: false })); },
    // The workout page returns the last 20 completed sessions and the exact total visible to the caller.
    async lifter(otherId) {
      const [{ data: profile }, { data: workoutRows, count }, liftRows, [link], mute] = await Promise.all([
        checked(client.from('profiles').select(PROFILE_COLUMNS).eq('id', otherId).maybeSingle()),
        checked(client.from('sessions').select('id,label,title,note,completed_at,xp_awarded,strength_score,edited_at,session_sets(count)', { count: 'exact' }).eq('user_id', otherId).gt('completed_at', '1970-01-02T00:00:00Z').order('completed_at', { ascending: false }).limit(20)),
        rowsOf(client.from('lift_board').select('lift,step,recent_step').eq('user_id', otherId)),
        rowsOf(client.from('friendships').select('accepted,accepted_at').or(`and(requester_id.eq.${userId},addressee_id.eq.${otherId}),and(requester_id.eq.${otherId},addressee_id.eq.${userId})`)),
        rowsOf(client.from('mutes').select('muted_id').eq('muter_id', userId).eq('muted_id', otherId)),
      ]);
      const sessions = (workoutRows ?? [])
        .map(r => ({ id: r.id, label: r.label, title: r.title, note: r.note, completedAtMs: r.completed_at ? Date.parse(r.completed_at) : null, xp: r.xp_awarded ?? 0, strength: r.strength_score ?? 0, sets: (r.session_sets ?? []).reduce((n, s) => n + (s.count ?? 0), 0), editedAtMs: r.edited_at ? Date.parse(r.edited_at) : null }));
      const lifts = liftRows.map(r => ({ lift: r.lift, step: r.step ?? 0, recentStep: r.recent_step ?? null }));
      return {
        userId: otherId, profile: profile ? { ...person(profile), totalXp: profile.total_xp, streakDays: profile.streak_days, titlesCount: profile.titles_count, lifetimeStrength: profile.lifetime_strength } : null,
        workoutsShared: count ?? sessions.length, sessions, lifts, accepted: !!link?.accepted, allySinceMs: link?.accepted_at ? Date.parse(link.accepted_at) : null, muted: mute.length > 0,
      };
    },
    // sessions (one row) and its session_sets, ordered as CloudSync.workout orders them: by the exercise's lowest position (unknown last), then name,
    // sets by index; an invisible workout reads as an empty result, so it is one clear failure
    async lifterWorkout(sessionId) {
      const session = (await checked(client.from('sessions').select('id,user_id,label,title,note,completed_at,started_at,xp_awarded,strength_score').eq('id', sessionId).maybeSingle())).data;
      if (!session) throw named('workout hidden', 'WorkoutHidden');
      const sets = await rowsOf(client.from('session_sets').select('*').eq('session_id', sessionId).limit(1000));
      const groups = new Map();
      for (const s of sets) { const key = `${s.exercise_name}\u0000${s.exercise_position ?? ''}`; if (!groups.has(key)) groups.set(key, { name: s.exercise_name, position: s.exercise_position ?? null, sets: [] }); groups.get(key).sets.push(s); }
      const exercises = [...groups.values()].map(g => ({ name: g.name, position: g.position, sets: g.sets.sort((a, b) => a.set_index - b.set_index).map(s => ({ setIndex: s.set_index, reps: s.reps ?? null, weightKg: s.weight_kg ?? null, durationSec: s.duration_sec ?? null, distanceM: s.distance_m ?? null, grade: s.grade ?? null, modifiers: s.modifiers ?? '', done: s.done !== false })) }))
        .sort((a, b) => (a.position ?? Infinity) - (b.position ?? Infinity) || (a.name < b.name ? -1 : a.name > b.name ? 1 : 0));
      return { sessionId: session.id, userId: session.user_id, headline: session.title || session.label, note: session.note, completedAtMs: session.completed_at ? Date.parse(session.completed_at) : null, xp: session.xp_awarded, strength: session.strength_score, exercises };
    },
  };
}

const BOARD_LIMIT = 100;

function boardsApi(client) {
  return {
    // leaderboard (view): the 100 best by XP of me and everyone the server lets me see; every other ordering is the client's, as on the phone
    async leaderboard() {
      return (await rowsOf(client.from('leaderboard').select('*').order('total_xp', { ascending: false }).limit(BOARD_LIMIT))).map(r => ({
        id: r.id, name: r.display_name, level: r.level ?? 1, titleId: r.current_title_id ?? null, crestId: r.current_crest_id ?? null, totalXp: r.total_xp ?? 0, streakDays: r.streak_days ?? 0,
        titlesCount: r.titles_count ?? 0, lifetimeStrength: r.lifetime_strength ?? 0, sessionsLast7d: r.sessions_last_7d ?? 0,
        // A pre-40 server has no column: every total on it is the v3 formula.
        scoringVersion: r.scoring_version ?? 3,
      }));
    },
    // workout_xp_leaderboard aggregates visible completed workouts before applying the top-100 limit.
    async workoutXpLeaderboard() {
      return (await rowsOf(client.from('workout_xp_leaderboard').select('*').order('workout_xp_last_7d', { ascending: false }).order('display_name', { ascending: true }).order('id', { ascending: true }).limit(BOARD_LIMIT))).map(r => {
        if (!Number.isSafeInteger(r.workout_xp_last_7d) || r.workout_xp_last_7d < 0) throw new Error('Invalid workout XP leaderboard');
        return {
          id: r.id, name: r.display_name, level: r.level ?? 1, titleId: r.current_title_id ?? null, crestId: r.current_crest_id ?? null, totalXp: r.total_xp ?? 0, streakDays: r.streak_days ?? 0,
          titlesCount: r.titles_count ?? 0, lifetimeStrength: r.lifetime_strength ?? 0, sessionsLast7d: r.sessions_last_7d ?? 0, workoutXpLast7d: r.workout_xp_last_7d,
        };
      });
    },
    // lift_board (view): one row per lifter per lift for me and my accepted friends; only a tier step ever leaves a phone
    async liftBoard() {
      return (await rowsOf(client.from('lift_board').select('*'))).map(r => ({
        id: r.user_id, name: r.display_name, level: r.level ?? 1, titleId: r.current_title_id ?? null, crestId: r.current_crest_id ?? null, lift: r.lift, step: r.step ?? 0, recentStep: r.recent_step ?? null,
      }));
    },
    // Same visible profile fields as shadow_board, ordered directly on profiles.
    async shadowBoard() {
      return (await rowsOf(client.from('profiles').select('id,display_name,current_title_id,level,shadow_essence,shadow_count,shadow_rate,current_crest_id').order('shadow_essence', { ascending: false }).limit(BOARD_LIMIT))).map(r => ({
        id: r.id, name: r.display_name, level: r.level ?? 1, titleId: r.current_title_id ?? null, crestId: r.current_crest_id ?? null, essence: r.shadow_essence ?? 0, shadows: r.shadow_count ?? 0, ratePerHour: r.shadow_rate ?? 0,
      }));
    },
  };
}

function circleApi(client) {
  // Every circle call is an RPC: the server owns the rules (the Keeper checks, the 8-member cap, the join throttle); a status or a refusal is shown as given.
  const call = async (name, args) => (await checked(args === undefined ? client.rpc(name) : client.rpc(name, args))).data;
  const circleOf = r => ({
    id: r.id, name: r.name, code: r.code, ownerId: r.owner_id ?? r.members?.[0]?.user_id ?? '', week: r.week ?? '', perMember: r.per_member ?? 3, pendingPerMember: r.pending_per_member ?? null,
    goal: r.goal ?? 0, total: r.circle_total ?? 0, roster: r.roster ?? 0, weeksMet: r.weeks_met ?? 0,
    members: (r.members ?? []).map(m => ({ userId: m.user_id, name: m.display_name, level: m.level ?? null, titleId: m.current_title_id ?? null, crestId: m.current_crest_id ?? null, daysThisWeek: m.days_this_week ?? 0, counts: m.counts !== false, lastWorkoutAtMs: m.last_workout_at ? Date.parse(m.last_workout_at) : null })),
  });
  return {
    // my_circle(): one row (the caller's circle and roster, oldest member first), or none
    async circle() { const rows = await call('my_circle'); const row = Array.isArray(rows) ? rows[0] : rows; return row ? circleOf(row) : null; },
    async createCircle(name) { await call('create_circle', { p_name: name }); },
    // join_circle(p_code) answers a status string: joined, no_such_code, closed, full or throttled
    async joinCircle(code) { return String(await call('join_circle', { p_code: code })).trim().replace(/^"|"$/g, ''); },
    async leaveCircle() { await call('leave_circle'); },
    async setCircleGoal(n) { await call('set_circle_goal', { p_per_member: n }); },
    async setCircleName(name) { await call('set_circle_name', { p_name: name }); },
    async rotateCircleCode() { return String(await call('rotate_circle_code')).trim().replace(/^"|"$/g, ''); },
    async kickCircleMember(id) { await call('kick_circle_member', { p_user: id }); },
    // circle_bonuses(): the weeks this lifter was on the roster of a circle that met its goal (read-only here; the phone pays the XP)
    async circleBonuses() { return ((await call('circle_bonuses')) ?? []).map(r => ({ week: r.week, days: r.days ?? 0, circleName: r.circle_name ?? null })); },
  };
}

/** The methods implemented so far; each screen's task adds its area here. */
function implementations(client, userId) {
  return { ...feedApi(client, userId), ...safetyApi(client, userId), ...inboxApi(client, userId), ...alliesApi(client, userId), ...boardsApi(client), ...circleApi(client) };
}

/** @returns {SocialSource} */
export function createSupabaseSocial(client, userId) {
  if (!userId) throw new Error('A signed-in user is required.');
  const impl = implementations(client, userId);
  return Object.fromEntries(METHODS.map(name => [name, impl[name] ?? notYet(name)]));
}

/** A scripted stand-in: `script[method]` answers that call, every other method throws NotYet. Calls are recorded in order. */
export function createFakeSocial(script = {}) {
  const calls = [];
  const social = Object.fromEntries(METHODS.map(name => [name, async (...args) => {
    calls.push({ method: name, args });
    if (!(name in script)) throw new NotYet(name);
    const answer = script[name];
    return typeof answer === 'function' ? answer(...args) : answer;
  }]));
  social.calls = calls;
  return social;
}
