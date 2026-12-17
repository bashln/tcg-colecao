import test, { after, before, describe } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { startCluster } from './helpers/platform.mjs';

const USER_A = '00000000-0000-0000-0000-00000000001a';
const USER_B = '00000000-0000-0000-0000-00000000001b';
const DEVICE_A = 'device-a-0000000000000000000000';
const DEVICE_B = 'device-b-0000000000000000000000';

let cluster;

function item(id = `item-${randomUUID()}`) {
  return {
    id,
    cardId: `card-${id}`,
    quantity: 1,
    variant: 'NORMAL',
    condition: 'NEAR_MINT',
    pricePaid: { amount: 1250, currency: 'BRL' },
    addedAt: 1_700_000_000_000,
  };
}

function createOp(payload) {
  return { opId: randomUUID(), kind: 'create', signature: randomUUID(), item: payload };
}

async function seedCollection(actor, deviceId, owner) {
  const payload = item();
  await actor.query('select public.push_collection_operations($1::text, $2::jsonb)', [
    deviceId,
    JSON.stringify([createOp(payload)]),
  ]);
  const rows = await cluster.admin.query(
    'select id, remote_sequence from public.collections where owner = $1::uuid',
    [owner],
  );
  assert.equal(rows.rowCount, 1, 'seed must create exactly one collection');
  return { collectionId: rows.rows[0].id, itemId: payload.id };
}

async function countsFor(collectionId) {
  const tables = [
    'collections',
    'collection_items',
    'collection_operations',
    'sync_devices',
    'sync_conflicts',
  ];
  const counts = {};
  for (const table of tables) {
    const column = table === 'collections' ? 'id' : 'collection_id';
    const result = await cluster.admin.query(
      `select count(*)::int as n from public.${table} where ${column} = $1::uuid`,
      [collectionId],
    );
    counts[table] = result.rows[0].n;
  }
  return counts;
}

async function authUserCount(userId) {
  const result = await cluster.admin.query('select count(*)::int as n from auth.users where id = $1::uuid', [userId]);
  return result.rows[0].n;
}

before(async () => {
  cluster = await startCluster();
  await cluster.admin.query('insert into auth.users (id, email) values ($1::uuid, $2::text)', [USER_A, 'a@example.test']);
  await cluster.admin.query('insert into auth.users (id, email) values ($1::uuid, $2::text)', [USER_B, 'b@example.test']);
});

after(async () => {
  await cluster?.stop();
});

describe('delete_my_account', () => {
  test('erases the caller collection tree and the credentials, leaving other accounts untouched', async () => {
    const actorA = await cluster.connectActor({ role: 'authenticated', sub: USER_A });
    const actorB = await cluster.connectActor({ role: 'authenticated', sub: USER_B });

    const seededA = await seedCollection(actorA, DEVICE_A, USER_A);
    const seededB = await seedCollection(actorB, DEVICE_B, USER_B);

    // Rows that are not produced by a normal push also hang off the collection by cascade.
    await cluster.admin.query(
      `insert into public.sync_conflicts (collection_id, op_id, device_id, item_id, reason, owner)
       values ($1::uuid, $2::uuid, $3::text, $4::text, 'stale', $5::uuid)`,
      [seededA.collectionId, randomUUID(), DEVICE_A, seededA.itemId, USER_A],
    );
    await cluster.admin.query(
      'insert into public.link_plans (collection_id, local_digest, remote_high_water, owner, expires_at) values ($1::uuid, $2::text, 0, $3::uuid, now() + interval \'15 minutes\')',
      [seededA.collectionId, 'digest-a-000000', USER_A],
    );

    const before = await countsFor(seededA.collectionId);
    assert.deepEqual(before, {
      collections: 1,
      collection_items: 1,
      collection_operations: 1,
      sync_devices: 1,
      sync_conflicts: 1,
    });

    const response = await actorA.query('select public.delete_my_account() as result');

    assert.equal(response.rows[0].result.status, 'deleted');
    assert.deepEqual(await countsFor(seededA.collectionId), {
      collections: 0,
      collection_items: 0,
      collection_operations: 0,
      sync_devices: 0,
      sync_conflicts: 0,
    });
    assert.equal(await authUserCount(USER_A), 0, 'credentials must be erased');
    assert.equal(await authUserCount(USER_B), 1, 'another account must survive');

    const otherCollection = await countsFor(seededB.collectionId);
    assert.equal(otherCollection.collections, 1);
    assert.equal(otherCollection.collection_items, 1);

    await actorA.end();
    await actorB.end();
  });

  test('anonymous callers cannot execute the function', async () => {
    const anon = await cluster.connectActor({ role: 'anon' });
    await assert.rejects(
      () => anon.query('select public.delete_my_account()'),
      /permission denied|not authenticated/i,
    );
    await anon.end();
  });

  test('an authenticated session without auth.uid() is refused', async () => {
    const unauthenticated = await cluster.connectActor({ role: 'authenticated' });
    await assert.rejects(
      () => unauthenticated.query('select public.delete_my_account()'),
      /not authenticated/i,
    );
    await unauthenticated.end();
  });
});
