const INTERSTITIAL_INTERVAL_SECONDS = 30;

const Interstitial = (() => {
  const plugin = window.Capacitor?.Plugins?.Interstitial;
  let previous = null;
  let elapsed = 0;
  let checking = false;
  let paused = false;

  document.addEventListener('visibilitychange', () => { previous = null; });

  function safeToShow() {
    return !document.hidden && state === State.PLAYING && player.onGround &&
      !player.dead && !(player.umbrellaTimer > 0) && !level.parrot?.active &&
      (!chaser || chaserAwaitMove);
  }

  async function attempt() {
    checking = true;
    try {
      const { available } = await plugin.ready();
      // The player may have jumped while the bridge was checking availability.
      if (!safeToShow()) return;
      elapsed = 0;
      if (!available) return;
      paused = true;
      Input.reset();
      SoundFX.setAdPaused(true);
      await plugin.show();
    } catch (error) {
      elapsed = 0;
      console.warn('Interstitial unavailable', error);
    } finally {
      checking = false;
      if (paused) {
        paused = false;
        previous = null;
        Input.reset();
        SoundFX.setAdPaused(false);
      }
    }
  }

  return {
    get paused() { return paused; },
    tick(now) {
      if (!plugin || paused || document.hidden || state !== State.PLAYING) {
        previous = null;
        return;
      }
      if (previous !== null) elapsed += now - previous;
      previous = now;
      if (!checking && elapsed >= INTERSTITIAL_INTERVAL_SECONDS * 1000 && safeToShow()) {
        attempt();
      }
    }
  };
})();
