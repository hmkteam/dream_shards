const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync(require.resolve('../game/js/interstitial.js'), 'utf8');
const settle = () => new Promise(resolve => setImmediate(resolve));

function game(plugin) {
  const audio = [];
  const env = {
    window: { Capacitor: { Plugins: { Interstitial: plugin } } },
    document: { hidden: false, addEventListener(_, fn) { this.visibility = fn; } },
    State: { PLAYING: 1 }, state: 1, player: { onGround: true }, level: {}, chaser: null,
    Input: { reset() {} }, SoundFX: { setAdPaused(value) { audio.push(value); } }
  };
  const ads = vm.runInNewContext(source + '\nInterstitial', env);
  return { env, ads, audio };
}

test('counts gameplay only, waits for landing and restarts after dismissal', async () => {
  let close, shown = 0;
  const { env, ads, audio } = game({
    ready: async () => ({ available: true }),
    show: () => new Promise(resolve => { shown++; close = resolve; })
  });
  env.state = 0;
  ads.tick(0);
  env.state = 1;
  ads.tick(60000);
  ads.tick(80000);
  env.document.visibility();
  ads.tick(180000);
  ads.tick(189999);
  await settle();
  assert.equal(shown, 0);
  env.player.onGround = false;
  ads.tick(190000);
  await settle();
  assert.equal(shown, 0);
  env.player.onGround = true;
  ads.tick(191000);
  await settle();
  assert.equal(ads.paused, true);
  ads.tick(240000);
  close();
  await settle();
  assert.deepEqual(audio, [true, false]);
  ads.tick(250000);
  ads.tick(279999);
  await settle();
  assert.equal(shown, 1);
  ads.tick(280000);
  await settle();
  assert.equal(shown, 2);
  close();
});

test('no fill leaves gameplay untouched and failed display restores audio', async () => {
  let available = false;
  const { ads, audio } = game({
    ready: async () => ({ available }),
    show: async () => { throw Error('display failed'); }
  });
  ads.tick(0);
  ads.tick(30000);
  await settle();
  assert.deepEqual(audio, []);
  available = true;
  ads.tick(60000);
  await settle();
  assert.equal(ads.paused, false);
  assert.deepEqual(audio, [true, false]);
});
