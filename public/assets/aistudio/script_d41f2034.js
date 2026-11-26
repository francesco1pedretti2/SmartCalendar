// ==========================================
// 1. SFONDO MATRIX/RETRO CON TESTI FISSI CHE RIMBALZANO
// ==========================================
let bg = document.getElementById('bgContainer');
const words = [
  "01001","CYBER","LIQUID","PIXEL","GLITCH",
  "VO32","BEAT","SYNTH","MATRIX","MUSIC",
  "ENGINE","RETRO","GLOW","C:/","CMD",
  "PYTHON","ANIMATION","ROOT"
];
let floatingTexts = [];
let vinylDiscBtn = document.getElementById('vinylDiscBtn');
let vinylCoverVisual = document.getElementById('vinylCoverVisual');

const themeColorPalette = {
  cyan: ["#00ffcc", "#ff007f", "#00e5ff", "#ffffff"],
  matrix: ["#00ff41", "#008f11", "#50ff50", "#003b00"],
  amber: ["#ffaa00", "#ff3300", "#ffff00", "#ff6600"],
  bluey: ["#717aff", "#01cdfe", "#05ffa1", "#67deff"],
  gold: ["#ffd700", "#fff8dc", "#b8860b", "#ffffff"],
  blood: ["#ff0044", "#8b0000", "#ff5577", "#1a0000"],
  auto: ["#00ffcc", "#ff007f", "#ffffff"]
};

function updateVinylOrb(coverUrl) {
  if(!vinylDiscBtn || !vinylCoverVisual) return;
  if(coverUrl) {
    vinylCoverVisual.style.backgroundImage = `url('${coverUrl}')`;
    vinylDiscBtn.classList.add('visible');
  } else {
    vinylDiscBtn.classList.remove('visible');
  }
}

function attachVinylInteractions() {
  if(!vinylDiscBtn) return;
  // pointerenter/pointermove/pointerdown/pointerup unificano mouse, penna e
  // touch in un solo set di eventi: su mobile il vinile ora risponde al tocco
  // esattamente come al mouse (incluso l'effetto luce che segue il dito).
  vinylDiscBtn.addEventListener('pointerenter', (e) => {
    if(e.pointerType === 'mouse') playRetroSound(900, 'square', 0.04);
  });
  vinylDiscBtn.addEventListener('pointermove', (e) => {
    const rect = vinylDiscBtn.getBoundingClientRect();
    const insideX = ((e.clientX - rect.left) / rect.width) * 100;
    const insideY = ((e.clientY - rect.top) / rect.height) * 100;
    vinylDiscBtn.style.setProperty('--mouse-x', insideX + '%');
    vinylDiscBtn.style.setProperty('--mouse-y', insideY + '%');
  });
  vinylDiscBtn.addEventListener('pointerdown', () => vinylDiscBtn.classList.add('pressed'));
  vinylDiscBtn.addEventListener('pointerup', () => vinylDiscBtn.classList.remove('pressed'));
  vinylDiscBtn.addEventListener('pointerleave', () => vinylDiscBtn.classList.remove('pressed'));
  vinylDiscBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    handlePlayToggle(e);
  });
}
attachVinylInteractions();

function createFloatingText(word, index) {
  if(!bg) return;
  const span = document.createElement('span');
  span.classList.add('floating-text');
  span.textContent = word;
  const initialColors = themeColorPalette.cyan;
  span.style.color = initialColors[index % initialColors.length];
  span.style.fontSize = (14 + (index % 6) * 3) + "px";

  const state = {
    element: span,
    x: Math.random() * Math.max(window.innerWidth - 180, 200),
    y: Math.random() * Math.max(window.innerHeight - 80, 200),
    vx: (Math.random() > 0.5 ? 1 : -1) * (0.6 + Math.random() * 0.8),
    vy: (Math.random() > 0.5 ? 1 : -1) * (0.6 + Math.random() * 0.8)
  };

  floatingTexts.push(state);
  bg.appendChild(span);
}

function updateFloatingTextPositions() {
  floatingTexts.forEach(state => {
    const { element } = state;
    state.x += state.vx;
    state.y += state.vy;

    const width = element.offsetWidth || 80;
    const height = element.offsetHeight || 24;

    if (state.x <= 0 || state.x + width >= window.innerWidth) {
      state.vx *= -1;
      state.x = Math.max(0, Math.min(window.innerWidth - width, state.x));
    }
    if (state.y <= 0 || state.y + height >= window.innerHeight) {
      state.vy *= -1;
      state.y = Math.max(0, Math.min(window.innerHeight - height, state.y));
    }

    element.style.left = state.x + 'px';
    element.style.top = state.y + 'px';
  });
  requestAnimationFrame(updateFloatingTextPositions);
}

words.forEach((word, index) => createFloatingText(word, index));
updateFloatingTextPositions();

// ==========================================
// 2. SUONI & SPARK EFFECT
// ==========================================
let audioCtx;
function getAudioContext() {
  if(!audioCtx) {
    audioCtx = new(window.AudioContext || window.webkitAudioContext)();
  }
  return audioCtx;
}

function playRetroSound(freq, type, duration) {
  try {
    const ctx = getAudioContext();
    if(ctx.state === "suspended") ctx.resume();

    const osc = ctx.createOscillator();
    const gain = ctx.createGain();

    osc.type = type || "square";
    osc.frequency.setValueAtTime(freq, ctx.currentTime);
    gain.gain.setValueAtTime(0.05, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + duration);

    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + duration);
  } catch(e) {}
}

document.querySelectorAll('.apple-glass-btn, .action-btn, .play-btn-wrapper, .dropdown-arrow').forEach(btn => {
  // Il suono "hover" resta legato solo al mouse vero (pointerType === 'mouse'):
  // su touch non esiste un vero hover, quindi suonerebbe ad ogni tap prima
  // ancora del click, raddoppiando il feedback sonoro.
  btn.addEventListener('pointerenter', (e) => {
    if(e.pointerType === 'mouse') playRetroSound(800, 'square', 0.04);
  });
  btn.addEventListener('pointerdown', () => btn.classList.add('pressed'));
  btn.addEventListener('pointerup', () => btn.classList.remove('pressed'));
  btn.addEventListener('pointerleave', () => btn.classList.remove('pressed'));
  btn.addEventListener('pointercancel', () => btn.classList.remove('pressed'));
});

document.addEventListener('click', (e) => {
  playRetroSound(1200, 'sawtooth', 0.08);

  // clientX/clientY di un evento 'click' generato da touch sono comunque
  // popolati correttamente dal browser, quindi le scintille funzionano
  // identiche anche su mobile senza modifiche qui.
  for(let i=0; i<8; i++) {
    const spark = document.createElement('div');
    spark.classList.add('pixel-spark');
    const computedCyan = getComputedStyle(document.body).getPropertyValue('--neon-cyan').trim() || "#00ffcc";
    const computedPink = getComputedStyle(document.body).getPropertyValue('--neon-pink').trim() || "#ff007f";
    const sparkColors = [computedCyan, computedPink, "#ffffff"];
    
    spark.style.color = sparkColors[Math.floor(Math.random()*sparkColors.length)];
    spark.style.backgroundColor = spark.style.color;
    spark.style.left = e.clientX + "px";
    spark.style.top = e.clientY + "px";
    spark.style.setProperty('--dx', (Math.random()-0.5)*120 + "px");
    spark.style.setProperty('--dy', (Math.random()-0.5)*120 + "px");

    document.body.appendChild(spark);
    setTimeout(() => spark.remove(), 600);
  }
});

// ==========================================
// 3. MOTORE FISICO MAGNETICO (CON GESTIONE Z-INDEX E SFOCATURA FLUIDA IN DRAG)
// ==========================================
const wrappers = document.querySelectorAll('.magnet-wrapper');
const stiffness = 0.08;
const damping = 0.72;
const attractionRadius = 300;

let activeState = null;
let dragStartX = 0, dragStartY = 0;

const physicsStates = Array.from(wrappers).map(wrapper => {
  const btnEl = wrapper.querySelector('.apple-glass-btn');
  // Raggio a riposo di questo specifico pulsante (i pulsanti "pillola" sono
  // 100px, le card come il player sono 24px): lo leggiamo una volta dal CSS
  // calcolato così la deformazione a goccia/sfera parte dalla forma giusta
  // per ogni elemento invece di un valore fisso uguale per tutti.
  const baseRadius = btnEl ? parseFloat(getComputedStyle(btnEl).borderTopLeftRadius) || 100 : 100;
  return {
    wrapper: wrapper,
    btn: btnEl,
    liquidCore: wrapper.querySelector('.liquid-core'),
    baseRadius: baseRadius,
    mouseX: 0, mouseY: 0,
    currentX: 0, currentY: 0,
    vx: 0, vy: 0,
    isMouseDown: false,
    pressScale: 1,
    dragX: 0, dragY: 0
  };
});

physicsStates.forEach(state => {
  if(!state.btn) return;

  state.btn.addEventListener('pointerdown', (e) => {
    // Se si clicca un elemento interno cliccabile, non avviare il drag della card
    const interactiveTarget = e.target.closest(
      'button, input, a, summary, details, [role="button"], .result-item, .dropdown-tab, .recent-chip, .theme-chip, .source-chip, .action-btn, .mini-control-btn, .play-btn-wrapper'
    );
    
    if (interactiveTarget && interactiveTarget !== state.btn) {
      return;
    }

    state.isMouseDown = true;
    activeState = state;
    dragStartX = e.clientX - state.currentX;
    dragStartY = e.clientY - state.currentY;

    try { state.btn.setPointerCapture(e.pointerId); } catch(err) {}

    state.wrapper.style.zIndex = '90';
  });
});

function releaseActiveDrag() {
  if(activeState) {
    // RIPRISTINA IL LIVELLO Z-INDEX ORIGINALE AL RILASCIO
    if (activeState.wrapper.classList.contains('search-wrapper')) {
      activeState.wrapper.style.zIndex = '25';
    } else if (activeState.wrapper.classList.contains('player-wrapper')) {
      activeState.wrapper.style.zIndex = '10';
    } else {
      activeState.wrapper.style.zIndex = '1';
    }

    activeState.isMouseDown = false;
    activeState.dragX = 0;
    activeState.dragY = 0;
    activeState = null;
  }
}
document.addEventListener('pointerup', releaseActiveDrag);
document.addEventListener('pointercancel', releaseActiveDrag);

document.addEventListener('pointermove', (e) => {
  if(activeState && activeState.isMouseDown) {
    activeState.dragX = e.clientX - dragStartX;
    activeState.dragY = e.clientY - dragStartY;
    const dragOffset = clampWrapperOffset(activeState, activeState.dragX, activeState.dragY);
    activeState.dragX = dragOffset.x;
    activeState.dragY = dragOffset.y;
  }

  physicsStates.forEach(state => {
    if(!state.btn) return;
    const rect = state.wrapper.getBoundingClientRect();
    const btnX = rect.left + rect.width / 2 - state.currentX;
    const btnY = rect.top + rect.height / 2 - state.currentY;
    const distX = e.clientX - btnX;
    const distY = e.clientY - btnY;
    const distance = Math.hypot(distX, distY);

    if(state.isMouseDown) {
      state.mouseX = state.dragX;
      state.mouseY = state.dragY;
    } else if(e.pointerType === 'mouse' && distance < attractionRadius) {
      // L'attrazione magnetica "a distanza" (senza toccare il bottone) ha
      // senso solo col mouse: su touch un dito non tocca lo schermo finché
      // non c'è un vero contatto, quindi qui saltiamo la fisica di
      // avvicinamento e lasciamo che il bottone resti fermo finché non
      // viene effettivamente premuto.
      const proximity = (attractionRadius - distance) / attractionRadius;
      const magnetOffset = clampWrapperOffset(state, distX * proximity * 0.4, distY * proximity * 0.4);
      state.mouseX = magnetOffset.x;
      state.mouseY = magnetOffset.y;
    } else if(!state.isMouseDown) {
      resetState(state);
    }

    if(distance < attractionRadius || state.isMouseDown) {
      const insideX = ((e.clientX - rect.left) / rect.width) * 100;
      const insideY = ((e.clientY - rect.top) / rect.height) * 100;
      state.btn.style.setProperty('--mouse-x', insideX + "%");
      state.btn.style.setProperty('--mouse-y', insideY + "%");

      if(state.liquidCore) {
        state.liquidCore.style.opacity = state.isMouseDown ? "1" : "0.45";
      }
    } else {
      if(state.liquidCore) state.liquidCore.style.opacity = "0";
    }
  });
});

function resetState(state) {
  if(!state.btn) return;
  state.mouseX = 0; state.mouseY = 0;
  state.dragX = 0;  state.dragY = 0;
  if(state.liquidCore) state.liquidCore.style.opacity = "0";
}

function clampWrapperOffset(state, x, y) {
  return clampWrapperOffsetFrom(state, x, y, state.currentX, state.currentY);
}

function clampWrapperOffsetFrom(state, x, y, referenceX, referenceY) {
  const rect = state.wrapper.getBoundingClientRect();
  const baseLeft = rect.left - referenceX;
  const baseRight = rect.right - referenceX;
  const baseTop = rect.top - referenceY;
  const baseBottom = rect.bottom - referenceY;
  const pageBottom = document.documentElement.scrollHeight - window.scrollY;
  return {
    x: Math.max(-baseLeft, Math.min(window.innerWidth - baseRight, x)),
    y: Math.max(-window.scrollY - baseTop, Math.min(pageBottom - baseBottom, y))
  };
}

function updatePhysics() {
  physicsStates.forEach(state => {
    if(!state.wrapper) return;
    let ax = (state.mouseX - state.currentX) * stiffness;
    let ay = (state.mouseY - state.currentY) * stiffness;
    state.vx = (state.vx + ax) * damping;
    state.vy = (state.vy + ay) * damping;
    const previousX = state.currentX;
    const previousY = state.currentY;
    state.currentX += state.vx;
    state.currentY += state.vy;
    const boundedOffset = clampWrapperOffsetFrom(state, state.currentX, state.currentY, previousX, previousY);
    if(boundedOffset.x !== state.currentX) {
      state.currentX = boundedOffset.x;
      state.vx = 0;
    }
    if(boundedOffset.y !== state.currentY) {
      state.currentY = boundedOffset.y;
      state.vy = 0;
    }

    const speed = Math.hypot(state.vx, state.vy);
    let stretchX = 1 + (state.isMouseDown ? speed * 0.018 : speed * 0.008);
    let stretchY = 1 - (state.isMouseDown ? speed * 0.012 : speed * 0.005);

    state.pressScale += ((state.isMouseDown ? 0.96 : 1) - state.pressScale) * 0.2;

    // TRASFORMAZIONE 2D PERFETTA SENZA PERDERE IL BACKDROP-FILTER SULLO SFONDO
    state.wrapper.style.transform = `
      translate3d(${state.currentX}px, ${state.currentY}px, 0px)
      scale(${stretchX * state.pressScale}, ${stretchY * state.pressScale})
    `;

    // EFFETTO "SFERA LIQUIDA": quando il pulsante si muove verso un lato,
    // il bordo davanti al movimento si arrotonda di più (si "gonfia" come
    // una goccia) mentre quello dietro si stringe. Deformiamo i 4 angoli in
    // modo indipendente tramite le custom property --radius-* già lette dal
    // CSS (border-radius: var(--radius-top-l) ecc.), partendo dal raggio a
    // riposo di quello specifico pulsante.
    if(state.btn) {
      const base = state.baseRadius;
      const bulge = Math.min(speed * (state.isMouseDown ? 3.2 : 2.2), base * 0.9);

      let tl = base, tr = base, br = base, bl = base;

      if(state.vx > 0.15) {
        // si muove verso destra: il lato destro (fronte) si gonfia, il sinistro (retro) si stringe
        tr += bulge; br += bulge;
        tl -= bulge * 0.5; bl -= bulge * 0.5;
      } else if(state.vx < -0.15) {
        // si muove verso sinistra: speculare
        tl += bulge; bl += bulge;
        tr -= bulge * 0.5; br -= bulge * 0.5;
      }

      if(state.vy > 0.15) {
        br += bulge * 0.5; bl += bulge * 0.5;
        tl -= bulge * 0.25; tr -= bulge * 0.25;
      } else if(state.vy < -0.15) {
        tl += bulge * 0.5; tr += bulge * 0.5;
        bl -= bulge * 0.25; br -= bulge * 0.25;
      }

      const minR = base * 0.15;
      tl = Math.max(minR, tl); tr = Math.max(minR, tr);
      br = Math.max(minR, br); bl = Math.max(minR, bl);

      state.btn.style.setProperty('--radius-top-l', tl + 'px');
      state.btn.style.setProperty('--radius-top-r', tr + 'px');
      state.btn.style.setProperty('--radius-bottom-r', br + 'px');
      state.btn.style.setProperty('--radius-bottom-l', bl + 'px');
    }
  });
  requestAnimationFrame(updatePhysics);
}
updatePhysics();

// ==========================================
// 4. LOGICA AUDIO PLAYER, VOLUME & ITUNES
// ==========================================
const searchBtn = document.getElementById('searchBtn');
const searchInput = document.getElementById('searchInput');
const clearBtn = document.getElementById('clearBtn');
const songTitle = document.getElementById('songTitle');
const songArtist = document.getElementById('songArtist');
const songCover = document.getElementById('songCover');
const playBtn = document.getElementById('playBtn');
const prevBtn = document.getElementById('prevBtn');
const nextBtn = document.getElementById('nextBtn');
const shuffleBtn = document.getElementById('shuffleBtn');
const repeatBtn = document.getElementById('repeatBtn');
const glitchBtn = document.getElementById('glitchBtn');
const eightBitBtn = document.getElementById('eightBitBtn');
const likeBtn = document.getElementById('likeBtn');
const waveformCanvas = document.getElementById('waveformCanvas');
const recentSearchesEl = document.getElementById('recentSearches');
const tabFavorites = document.getElementById('tabFavorites');
const tabHistory = document.getElementById('tabHistory');
const tabPlaylists = document.getElementById('tabPlaylists');
const favCountEl = document.getElementById('favCount');
const currentTimeDisplay = document.getElementById('currentTime');
const totalDurationDisplay = document.getElementById('totalDuration');
const progressBar = document.getElementById('progressBar');
const audioPlayer = document.getElementById('audioPlayer');
const volumeSlider = document.getElementById('volumeSlider');
const volIcon = document.getElementById('volIcon');
const eqBars = document.querySelectorAll('#equalizer .bar');
const equalizerEl = document.getElementById('equalizer');
const oscilloscopeCanvas = document.getElementById('oscilloscope');
const visualizerStack = document.getElementById('visualizerStack');

const dropdownArrow = document.getElementById('dropdownArrow');
const dropdownContainer = document.getElementById('dropdownContainer');
const resultsList = document.getElementById('resultsList');
const tabResults = document.getElementById('tabResults');
const tabQueue = document.getElementById('tabQueue');
const queueCountEl = document.getElementById('queueCount');
const playlistActions = document.getElementById('playlistActions');
const createPlaylistBtn = document.getElementById('createPlaylistBtn');
const addCurrentToPlaylistBtn = document.getElementById('addCurrentToPlaylistBtn');
const bootScreen = document.getElementById('bootScreen');
const bootLinesEl = document.getElementById('bootLines');
const crtStaticEl = document.getElementById('crtStatic');
const miniPlayerBtn = document.getElementById('miniPlayerBtn');
const lyricsBtn = document.getElementById('lyricsBtn');
const lyricsPanel = document.getElementById('lyricsPanel');
const lyricsContent = document.getElementById('lyricsContent');
const lyricsSource = document.getElementById('lyricsSource');
const closeLyricsBtn = document.getElementById('closeLyricsBtn');

let analyser, audioSource, crossfadeGain;
let searchResults = [];
let queue = [];               // coda persistente, indipendente dai risultati di ricerca
let activeTab = 'results';
let currentTrackIndex = 0;
let playingFrom = 'results';  // 'results' | 'queue' -> quale lista sta guidando next/prev/shuffle
let isSeeking = false, lastVolume = 0.8;
let audioFilters = { distortion: null, lowpass: null, highpass: null };
let isShuffle = false;
let repeatMode = 'off';       // 'off' | 'all' | 'one'
let shuffleOrder = [];        // ordine mescolato degli indici della lista attiva
let shufflePos = 0;
let visualizerMode = 'bars';  // 'bars' | 'oscilloscope'
let searchDebounceTimer = null;
let searchSource = 'itunes';  // 'itunes' | 'jamendo'
let playHistory = [];
let playlists = [];
let activePlaylistId = null;
let currentTrack = null;
let lyricsRequestId = 0;
let isGlitchEnabled = false;
let isEightBitEnabled = false;

// GESTIONE VOLUME E PROGRESS BAR
if(volumeSlider && audioPlayer) {
  audioPlayer.volume = parseFloat(volumeSlider.value);

  volumeSlider.addEventListener('input', (e) => {
    const val = parseFloat(e.target.value);
    audioPlayer.volume = val;
    if(val === 0) volIcon.textContent = "🔇";
    else if(val < 0.5) volIcon.textContent = "🔉";
    else volIcon.textContent = "🔊";
    saveSettings();
  });

  volIcon.addEventListener('click', () => {
    if(audioPlayer.volume > 0) {
      lastVolume = audioPlayer.volume;
      audioPlayer.volume = 0;
      volumeSlider.value = 0;
      volIcon.textContent = "🔇";
    } else {
      audioPlayer.volume = lastVolume || 0.8;
      volumeSlider.value = audioPlayer.volume;
      volIcon.textContent = "🔊";
    }
  });
  volIcon.addEventListener('keydown', e => {
    if(e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      volIcon.click();
    }
  });
}

if(audioPlayer && progressBar) {
  audioPlayer.addEventListener('timeupdate', () => {
    if(!isSeeking && audioPlayer.duration) {
      progressBar.value = (audioPlayer.currentTime / audioPlayer.duration) * 100;
      currentTimeDisplay.textContent = formatTime(audioPlayer.currentTime);
      totalDurationDisplay.textContent = formatTime(audioPlayer.duration);
      drawWaveformProgress();
      updateMediaSessionPosition();
    }
  });

  progressBar.addEventListener('pointerdown', () => isSeeking = true);
  progressBar.addEventListener('input', () => {
    if(audioPlayer.duration) {
      currentTimeDisplay.textContent = formatTime((progressBar.value / 100) * audioPlayer.duration);
    }
    drawWaveformProgress();
  });
  progressBar.addEventListener('change', () => {
    if(audioPlayer.duration) {
      audioPlayer.currentTime = (progressBar.value / 100) * audioPlayer.duration;
    }
    isSeeking = false;
  });
}

function openDropdown() {
  dropdownContainer.style.maxHeight = `${Math.max(180, window.innerHeight * 0.75)}px`;
  dropdownContainer.style.top = '';
  dropdownContainer.style.display = 'block';
  void dropdownContainer.offsetHeight;
  requestAnimationFrame(() => {
    dropdownContainer.classList.add('open');
    dropdownArrow.classList.add('active');
  });
}

window.addEventListener('resize', () => {
  if(dropdownContainer.classList.contains('open')) openDropdown();
});

function closeDropdown() {
  if (!dropdownContainer.classList.contains('open')) {
    dropdownContainer.style.display = 'none';
    dropdownContainer.style.maxHeight = '0px';
    return;
  }
  dropdownContainer.classList.remove('open');
  dropdownContainer.style.maxHeight = '0px';
  dropdownArrow.classList.remove('active');
}

// Rimette display:none SOLO dopo che l'animazione di chiusura è finita.
// Prima questo non avveniva mai: dopo la prima apertura il contenitore
// restava "display:block" per sempre (anche se invisibile), occupando
// comunque spazio nel layout flex e facendo scattare il player card verso
// il basso ogni volta che si apriva la tendina la prima volta.
dropdownContainer.addEventListener('transitionend', (e) => {
  if (e.target !== dropdownContainer || e.propertyName !== 'opacity') return;
  if (!dropdownContainer.classList.contains('open')) {
    dropdownContainer.style.display = 'none';
  }
});

function initAudioAnalyser() {
  if(analyser) return;
  try {
    const ctx = getAudioContext();
    analyser = ctx.createAnalyser();
    analyser.fftSize = 64;

    audioSource = ctx.createMediaElementSource(audioPlayer);
    audioFilters.distortion = ctx.createWaveShaper();
    audioFilters.lowpass = ctx.createBiquadFilter();
    audioFilters.lowpass.type = "lowpass";
    audioFilters.lowpass.frequency.value = 18000;

    audioFilters.highpass = ctx.createBiquadFilter();
    audioFilters.highpass.type = "highpass";
    audioFilters.highpass.frequency.value = 20;

    // Nodo gain dedicato al crossfade tra un brano e l'altro. Nota: con un
    // solo elemento <audio> non possiamo far suonare davvero due tracce
    // sovrapposte (servirebbero due <audio> paralleli); qui il "crossfade
    // leggero" è realizzato dissolvendo il volume verso 0 tramite questo
    // gain node, cambiando traccia, e risalendo verso 1 sulla nuova: stesso
    // principio (automazione del gain nel tempo) ma senza sovrapposizione
    // reale dell'audio.
    crossfadeGain = ctx.createGain();
    crossfadeGain.gain.value = 1;

    audioSource
      .connect(audioFilters.distortion)
      .connect(audioFilters.lowpass)
      .connect(audioFilters.highpass)
      .connect(crossfadeGain)
      .connect(analyser)
      .connect(ctx.destination);

    updateAudioEffects();
    renderEqualizer();
  } catch(e) {}
}

function fadeGainTo(value, durationMs) {
  if(!crossfadeGain) return Promise.resolve();
  const ctx = getAudioContext();
  const now = ctx.currentTime;
  crossfadeGain.gain.cancelScheduledValues(now);
  crossfadeGain.gain.setValueAtTime(crossfadeGain.gain.value, now);
  crossfadeGain.gain.linearRampToValueAtTime(value, now + durationMs / 1000);
  return new Promise(resolve => setTimeout(resolve, durationMs));
}

// Passa a un'altra traccia con una breve dissolvenza in uscita/entrata
// invece del classico "taglio netto". Usato da next/prev/autoplay;
// il caricamento iniziale di un brano (primo click su un risultato) non
// passa da qui perché non c'è nulla da dissolvere.
async function transitionToTrack(index) {
  const wasPlaying = analyser && !audioPlayer.paused;
  if(wasPlaying) await fadeGainTo(0, 220);
  loadTrack(index);
  startPlayback();
  if(crossfadeGain) {
    if(wasPlaying) fadeGainTo(1, 260);
    else crossfadeGain.gain.value = 1;
  }
}

function renderEqualizer() {
  requestAnimationFrame(renderEqualizer);

  if(visualizerMode === 'bars') {
    if(!analyser || !audioPlayer || audioPlayer.paused) {
      eqBars.forEach(bar => bar.style.height = "20%");
      return;
    }
    const dataArray = new Uint8Array(analyser.frequencyBinCount);
    analyser.getByteFrequencyData(dataArray);

    eqBars.forEach((bar, index) => {
      const value = dataArray[index*2] || 0;
      const height = Math.max(15, Math.min(100, (value/255)*100));
      bar.style.height = height + "%";
    });
    return;
  }

  // MODALITÀ OSCILLOSCOPIO: disegna la forma d'onda in stile CRT
  drawOscilloscope();
}

function drawOscilloscope() {
  if(!oscilloscopeCanvas) return;
  const ctx2d = oscilloscopeCanvas.getContext('2d');
  const w = oscilloscopeCanvas.width;
  const h = oscilloscopeCanvas.height;
  ctx2d.clearRect(0, 0, w, h);

  const lineColor = getComputedStyle(document.body).getPropertyValue('--neon-cyan').trim() || '#00ffcc';
  ctx2d.lineWidth = 2;
  ctx2d.strokeStyle = lineColor;
  ctx2d.beginPath();

  if(!analyser || !audioPlayer || audioPlayer.paused) {
    // linea piatta "flatline" quando non sta suonando nulla
    ctx2d.moveTo(0, h / 2);
    ctx2d.lineTo(w, h / 2);
    ctx2d.stroke();
    return;
  }

  const dataArray = new Uint8Array(analyser.fftSize);
  analyser.getByteTimeDomainData(dataArray);
  const sliceWidth = w / dataArray.length;
  let x = 0;

  for(let i = 0; i < dataArray.length; i++) {
    const v = dataArray[i] / 128.0;
    const y = (v * h) / 2;
    if(i === 0) ctx2d.moveTo(x, y);
    else ctx2d.lineTo(x, y);
    x += sliceWidth;
  }
  ctx2d.stroke();
}

if(visualizerStack) {
  visualizerStack.addEventListener('click', (e) => {
    e.stopPropagation();
    visualizerMode = (visualizerMode === 'bars') ? 'oscilloscope' : 'bars';
    equalizerEl.classList.toggle('hidden', visualizerMode !== 'bars');
    oscilloscopeCanvas.classList.toggle('hidden', visualizerMode !== 'oscilloscope');
    playRetroSound(1100, 'square', 0.05);
  });
  visualizerStack.addEventListener('keypress', (e) => {
    if(e.key === 'Enter' || e.key === ' ') visualizerStack.click();
  });
}

function updateGlitchText(element, text) {
  if(!element) return;
  element.textContent = text;
  element.setAttribute('data-text', text);
}

function formatTime(seconds) {
  if(isNaN(seconds)) return "00:00";
  const min = Math.floor(seconds/60);
  const sec = Math.floor(seconds%60);
  return ((min<10?"0":"")+min + ":" + (sec<10?"0":"")+sec);
}

if (searchInput) {
  searchInput.addEventListener('input', () => {
    if(searchInput.value.trim()) clearBtn.classList.add('visible');
    else clearBtn.classList.remove('visible');

    // RICERCA LIVE CON DEBOUNCE: aspetta che l'utente smetta di scrivere
    // per ~450ms prima di interrogare l'API, invece di sparare una richiesta
    // ad ogni tasto premuto (ed evita ricerche su 1 solo carattere).
    clearTimeout(searchDebounceTimer);
    const query = searchInput.value.trim();
    if(query.length >= 2) {
      searchDebounceTimer = setTimeout(() => searchSong(), 450);
    }
  });
}

if (clearBtn) {
  clearBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    clearTimeout(searchDebounceTimer);
    searchInput.value = "";
    clearBtn.classList.remove('visible');
    resetPlayer();
  });
}

function resetPlayer() {
  if(!audioPlayer) return;
  searchRequestId++;
  audioPlayer.pause();
  audioPlayer.src = "";
  audioPlayer.currentTime = 0;
  currentTrack = null;
  searchResults = [];
  currentTrackIndex = 0;
  playingFrom = 'results';
  shuffleOrder = [];
  shufflePos = 0;

  playBtn.classList.remove('playing', 'ready');
  prevBtn.classList.add('disabled');
  nextBtn.classList.add('disabled');
  glitchBtn.classList.add('disabled');
  if(eightBitBtn) eightBitBtn.classList.add('disabled');
  if(likeBtn) likeBtn.classList.add('disabled');
  if(lyricsBtn) lyricsBtn.classList.add('disabled');
  if(lyricsPanel) lyricsPanel.classList.add('hidden');
  shuffleBtn.classList.add('disabled');
  repeatBtn.classList.add('disabled');

  dropdownArrow.classList.add('disabled');
  closeDropdown();
  renderActiveList();

  updateVinylOrb("");
  updateGlitchText(songTitle, "NODATA_");
  songArtist.textContent = "Awaiting command...";
  songCover.src = "";
  songCover.classList.add('hidden');
  currentTimeDisplay.textContent = "00:00";
  totalDurationDisplay.textContent = "00:00";
  progressBar.value = 0;
}

let searchRequestId = 0; // incrementato ad ogni ricerca: le risposte "vecchie"
                          // che arrivano in ritardo (es. hai cambiato sorgente
                          // mentre la richiesta precedente era ancora in volo)
                          // vengono scartate confrontando questo id.

function searchSong() {
  const query = searchInput.value.trim();
  if(!query) return;

  if(query) saveRecentSearch(query);
  hideRecentSearches();

  const myRequestId = ++searchRequestId;

  audioPlayer.pause();
  audioPlayer.src = "";
  currentTrack = null;
  playBtn.classList.remove('playing', 'ready');
  glitchBtn.classList.add('disabled');
  if(eightBitBtn) eightBitBtn.classList.add('disabled');
  if(likeBtn) likeBtn.classList.add('disabled');
  if(lyricsBtn) lyricsBtn.classList.add('disabled');
  if(lyricsPanel) lyricsPanel.classList.add('hidden');
  searchResults = [];
  currentTrackIndex = 0;
  playingFrom = 'results';

  updateGlitchText(songTitle, "SEARCHING...");
  songArtist.textContent = "Connecting to network...";

  // Mostra subito lo skeleton loading nella tendina risultati, così l'utente
  // vede un feedback immediato mentre la richiesta all'API è in corso.
  switchTab('results');
  renderSkeletons();
  dropdownArrow.classList.add('disabled');
  openDropdown();

  if(searchSource === 'jamendo') {
    searchJamendo(query, myRequestId);
  } else {
    searchITunes(query, myRequestId);
  }
}

function searchITunes(query, requestId) {
  const oldScript = document.getElementById('itunesScript');
  if(oldScript) oldScript.remove();

  // Callback JSONP dedicato a QUESTA richiesta (nome dinamico), così se la
  // sorgente viene cambiata mentre questa risposta è ancora in volo, la
  // callback saprà comunque a quale ricerca apparteneva e sarà scartata se
  // nel frattempo ne è partita una più recente (vedi searchRequestId).
  const cbName = 'handleITunesData_' + requestId;
  window[cbName] = function(data) {
    handleITunesData(data, requestId);
    delete window[cbName];
  };

  const script = document.createElement('script');
  script.id = 'itunesScript';
  script.src = `https://itunes.apple.com/search?term=${encodeURIComponent(query)}&entity=song&limit=15&callback=${cbName}`;
  script.onerror = () => {
    delete window[cbName];
    if(requestId !== searchRequestId) return;
    resultsList.innerHTML = '<div class="result-item-empty">Impossibile raggiungere iTunes. Controlla la connessione.</div>';
    updateGlitchText(songTitle, 'NETWORK_ERR');
    songArtist.textContent = 'Servizio iTunes non raggiungibile';
  };
  document.body.appendChild(script);
}

// ==========================================
// JAMENDO: BRANI INTERI, LEGALI E GRATUITI (LICENZE CREATIVE COMMONS)
// L'API di Jamendo espone lo streaming completo del brano (non un'anteprima)
// perché gli artisti pubblicano volontariamente in Creative Commons.
// Serve un client_id gratuito da https://developer.jamendo.com/v3.0 —
// quello sotto è un segnaposto: sostituiscilo con il tuo per far funzionare
// questa sorgente.
// ==========================================
const JAMENDO_CLIENT_ID = 'bce97195';

async function searchJamendo(query, requestId) {
  if(!JAMENDO_CLIENT_ID || JAMENDO_CLIENT_ID.startsWith('INSERISCI')) {
    resultsList.innerHTML = '<div class="result-item-empty">Sorgente Jamendo non configurata: serve un client_id gratuito da developer.jamendo.com (vedi commento in script.js).</div>';
    updateGlitchText(songTitle, "NO_API_KEY");
    songArtist.textContent = "Jamendo client_id mancante";
    return;
  }

  try {
    const url = `https://api.jamendo.com/v3.0/tracks/?client_id=${encodeURIComponent(JAMENDO_CLIENT_ID)}&format=json&limit=15&namesearch=${encodeURIComponent(query)}&include=musicinfo&audioformat=mp32`;
    const res = await fetch(url);
    if(!res.ok) throw new Error(`Jamendo HTTP ${res.status}`);
    const data = await res.json();

    // Se nel frattempo è partita una ricerca più recente (es. l'utente ha
    // cambiato sorgente o digitato altro), questa risposta è "vecchia":
    // scartarla evita di sovrascrivere risultati corretti con dati superati.
    if(requestId !== searchRequestId) return;

    const tracks = Array.isArray(data.results) ? data.results.filter(track => track && typeof track.audio === 'string' && track.audio) : [];
    if(tracks.length > 0) {
      // Normalizza i risultati Jamendo nella stessa forma usata per iTunes,
      // così tutto il resto del player (coda, next/prev, shuffle...) funziona
      // senza modifiche. isFull=true segna che è un brano completo e legale.
      searchResults = tracks.map(t => ({
        trackId: 'jamendo_' + t.id,
        trackName: t.name,
        artistName: t.artist_name,
        artworkUrl100: t.album_image || t.image || '',
        previewUrl: t.audio,
        isFull: true
      }));
      currentTrackIndex = 0;
      playingFrom = 'results';
      dropdownArrow.classList.remove('disabled');
      renderActiveList();
      loadTrack(currentTrackIndex);
    } else {
      resultsList.innerHTML = `<div class="result-item-empty">${Array.isArray(data.results) && data.results.length ? 'Jamendo non ha restituito URL audio riproducibili.' : 'Nessun risultato trovato su Jamendo.'}</div>`;
      updateGlitchText(songTitle, "NOT_FOUND");
      songArtist.textContent = "Query error: 404";
    }
  } catch(err) {
    if(requestId !== searchRequestId) return;
    resultsList.innerHTML = '<div class="result-item-empty">Errore di connessione a Jamendo.</div>';
    updateGlitchText(songTitle, "NETWORK_ERR");
    songArtist.textContent = "Impossibile contattare Jamendo";
  }
}

function renderSkeletons(count = 5) {
  resultsList.innerHTML = "";
  for(let i = 0; i < count; i++) {
    const sk = document.createElement('div');
    sk.classList.add('result-skeleton');
    sk.innerHTML = `
      <div class="skeleton-thumb"></div>
      <div class="skeleton-lines">
        <div class="skeleton-line"></div>
        <div class="skeleton-line short"></div>
      </div>
    `;
    resultsList.appendChild(sk);
  }
}

window.handleITunesData = function(data, requestId) {
  // Compatibilità: se per qualche motivo la callback viene invocata senza id
  // (non dovrebbe succedere col nuovo schema dinamico) si applica comunque.
  if(requestId !== undefined && requestId !== searchRequestId) return;

  const tracks = data && Array.isArray(data.results)
    ? data.results.filter(track => track && typeof track.previewUrl === 'string' && track.previewUrl)
    : [];
  if(tracks.length > 0) {
    searchResults = tracks;
    currentTrackIndex = 0;
    playingFrom = 'results';
    dropdownArrow.classList.remove('disabled');
    renderActiveList();
    loadTrack(currentTrackIndex);
  } else {
    resultsList.innerHTML = `<div class="result-item-empty">${data && Array.isArray(data.results) && data.results.length ? 'Risultati trovati, ma senza anteprima riproducibile.' : 'Nessun risultato trovato.'}</div>`;
    updateGlitchText(songTitle, "NOT_FOUND");
    songArtist.textContent = "Query error: 404";
  }
};

// ==========================================
// TENDINA: TAB RISULTATI / CODA / PREFERITI
// ==========================================
function switchTab(tab) {
  activeTab = tab;
  tabResults.classList.toggle('active', tab === 'results');
  tabQueue.classList.toggle('active', tab === 'queue');
  if(tabFavorites) tabFavorites.classList.toggle('active', tab === 'favorites');
  if(tabHistory) tabHistory.classList.toggle('active', tab === 'history');
  if(tabPlaylists) tabPlaylists.classList.toggle('active', tab === 'playlists');
  if(playlistActions) playlistActions.classList.toggle('hidden', tab !== 'playlists');
  if(addCurrentToPlaylistBtn) {
    addCurrentToPlaylistBtn.classList.toggle('hidden', tab !== 'playlists' || !activePlaylistId || !currentTrack);
  }
  renderActiveList();
}

tabResults.addEventListener('click', (e) => { e.stopPropagation(); switchTab('results'); });
tabQueue.addEventListener('click', (e) => { e.stopPropagation(); switchTab('queue'); });
if(tabFavorites) tabFavorites.addEventListener('click', (e) => { e.stopPropagation(); switchTab('favorites'); });
if(tabHistory) tabHistory.addEventListener('click', (e) => { e.stopPropagation(); switchTab('history'); });
if(tabPlaylists) tabPlaylists.addEventListener('click', (e) => { e.stopPropagation(); switchTab('playlists'); });

function renderActiveList() {
  if(activeTab === 'queue') renderQueueList();
  else if(activeTab === 'favorites') renderFavoritesList();
  else if(activeTab === 'history') renderHistoryList();
  else if(activeTab === 'playlists') renderPlaylistsList();
  else renderResultsList();
  if(queueCountEl) queueCountEl.textContent = queue.length;
  if(favCountEl) favCountEl.textContent = favorites.length;
  const hasDropdownContent = searchResults.length || queue.length || favorites.length || playHistory.length || playlists.length;
  if(dropdownArrow) dropdownArrow.classList.toggle('disabled', !hasDropdownContent);
}

function escapeHTML(value) {
  return String(value ?? '').replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[char]);
}

function renderHistoryList() {
  resultsList.innerHTML = '';
  if(!playHistory.length) {
    resultsList.innerHTML = '<div class="result-item-empty">Qui compariranno i brani ascoltati.</div>';
    return;
  }
  playHistory.forEach((track, idx) => {
    const item = document.createElement('div');
    item.className = 'result-item';
    const artwork = track.artworkUrl100 ? track.artworkUrl100.replace('100x100bb', '60x60bb') : '';
    item.innerHTML = `
      <img src="${escapeHTML(artwork)}" alt="">
      <div class="result-item-info">
        <span class="result-item-title">${escapeHTML(track.trackName)}</span>
        <span class="result-item-artist">${escapeHTML(track.artistName)} · ${new Date(track.playedAt).toLocaleDateString()}</span>
      </div>
      <button type="button" class="result-item-queue-btn" title="Rimuovi dalla cronologia">×</button>
    `;
    item.addEventListener('click', e => {
      if(e.target.closest('button')) return;
      searchResults = [track];
      currentTrackIndex = 0;
      playingFrom = 'results';
      loadTrack(0);
      startPlayback();
    });
    item.querySelector('button').addEventListener('click', e => {
      e.stopPropagation();
      playHistory.splice(idx, 1);
      persistCollectionState();
      renderActiveList();
    });
    resultsList.appendChild(item);
  });
}

function renderPlaylistsList() {
  resultsList.innerHTML = '';
  const playlist = playlists.find(entry => entry.id === activePlaylistId);
  if(playlist) {
    const heading = document.createElement('div');
    heading.className = 'playlist-heading';
    heading.innerHTML = `<button id="playlistBackBtn" class="secondary-action-btn" type="button">← PLAYLIST</button><strong>${escapeHTML(playlist.name)}</strong><button id="deletePlaylistBtn" class="secondary-action-btn" type="button">ELIMINA</button>`;
    resultsList.appendChild(heading);
    heading.querySelector('#playlistBackBtn').addEventListener('click', () => {
      activePlaylistId = null;
      renderActiveList();
    });
    heading.querySelector('#deletePlaylistBtn').addEventListener('click', () => {
      playlists = playlists.filter(entry => entry.id !== playlist.id);
      activePlaylistId = null;
      persistCollectionState();
      renderActiveList();
    });
    if(!playlist.tracks.length) {
      resultsList.insertAdjacentHTML('beforeend', '<div class="result-item-empty">Playlist vuota. Aggiungi il brano in riproduzione.</div>');
      return;
    }
    playlist.tracks.forEach((savedTrack, idx) => {
      const track = savedTrack;
      const item = document.createElement('div');
      item.className = 'result-item';
      item.innerHTML = `<div class="result-item-info"><span class="result-item-title">${escapeHTML(savedTrack.trackName)}</span><span class="result-item-artist">${escapeHTML(savedTrack.artistName)}</span></div><button class="result-item-queue-btn" type="button" aria-label="Rimuovi dalla playlist">×</button>`;
      item.addEventListener('click', e => {
        if(e.target.closest('button')) return;
        searchResults = playlist.tracks.slice();
        playingFrom = 'results';
        currentTrackIndex = searchResults.findIndex(entry => entry.trackId === track.trackId);
        loadTrack(currentTrackIndex);
        startPlayback();
      });
      item.querySelector('button').addEventListener('click', e => {
        e.stopPropagation();
        playlist.tracks.splice(idx, 1);
        persistCollectionState();
        renderActiveList();
      });
      resultsList.appendChild(item);
    });
    return;
  }
  if(!playlists.length) {
    resultsList.innerHTML = '<div class="result-item-empty">Crea una playlist e aggiungi i brani in riproduzione.</div>';
    return;
  }
  playlists.forEach(entry => {
    const item = document.createElement('button');
    item.className = 'playlist-entry';
    item.type = 'button';
    item.innerHTML = `<span>${escapeHTML(entry.name)}</span><span>${entry.tracks.length} brani →</span>`;
    item.addEventListener('click', () => {
      activePlaylistId = entry.id;
      renderActiveList();
    });
    resultsList.appendChild(item);
  });
}

if(createPlaylistBtn) {
  createPlaylistBtn.addEventListener('click', () => {
    const name = prompt('Nome della playlist:')?.trim();
    if(!name) return;
    playlists.push({ id: `playlist_${Date.now()}_${Math.random().toString(36).slice(2)}`, name, tracks: [] });
    activePlaylistId = playlists[playlists.length - 1].id;
    persistCollectionState();
    renderActiveList();
  });
}

if(addCurrentToPlaylistBtn) {
  addCurrentToPlaylistBtn.addEventListener('click', () => {
    const playlist = playlists.find(entry => entry.id === activePlaylistId);
    if(!playlist || !currentTrack) return;
    if(!playlist.tracks.some(track => track.trackId === currentTrack.trackId)) {
      playlist.tracks.push(serializableTrack(currentTrack));
      persistCollectionState();
      renderActiveList();
    }
  });
}

function renderResultsList() {
  resultsList.innerHTML = "";
  if(searchResults.length === 0) {
    resultsList.innerHTML = '<div class="result-item-empty">Cerca un brano per iniziare.</div>';
    return;
  }
  searchResults.forEach((track, idx) => {
    const item = document.createElement('div');
    item.classList.add('result-item');
    if(idx === currentTrackIndex && playingFrom === 'results') item.classList.add('selected');

    const artwork = track.artworkUrl100 ? track.artworkUrl100.replace('100x100bb', '60x60bb') : '';
    const inQueue = queue.some(t => t.trackId === track.trackId);
    const liked = isFavorite(track);

    item.innerHTML = `
      <img src="${escapeHTML(artwork)}" alt="">
      <div class="result-item-info">
        <span class="result-item-title">${escapeHTML(track.trackName)}${track.isFull ? '<span class="full-track-badge">FULL</span>' : ''}</span>
        <span class="result-item-artist">${escapeHTML(track.artistName)}</span>
      </div>
      <button type="button" class="result-item-like-btn${liked ? ' liked' : ''}" title="${liked ? 'Rimuovi dai preferiti' : 'Aggiungi ai preferiti'}">${liked ? '★' : '☆'}</button>
      <button type="button" class="result-item-queue-btn${inQueue ? ' in-queue' : ''}" title="${inQueue ? 'Rimuovi dalla coda' : 'Aggiungi alla coda'}">${inQueue ? '✓' : '+'}</button>
    `;

    item.addEventListener('click', (e) => {
      e.stopPropagation();
      if(e.target.closest('.result-item-queue-btn, .result-item-like-btn')) return;
      currentTrackIndex = idx;
      playingFrom = 'results';
      shuffleOrder = [];
      loadTrack(currentTrackIndex);
      startPlayback();
      closeDropdown();
    });

    item.querySelector('.result-item-queue-btn').addEventListener('click', (e) => {
      e.stopPropagation();
      toggleQueueTrack(track);
      renderActiveList();
    });

    item.querySelector('.result-item-like-btn').addEventListener('click', (e) => {
      e.stopPropagation();
      toggleFavorite(track);
      renderActiveList();
      if(playingFrom === 'results' && idx === currentTrackIndex) updateLikeButtonState(track);
    });

    resultsList.appendChild(item);
  });
}

function renderQueueList() {
  resultsList.innerHTML = "";
  if(queue.length === 0) {
    resultsList.innerHTML = '<div class="result-item-empty">Coda vuota. Aggiungi brani dai risultati (+).</div>';
    return;
  }
  queue.forEach((track, idx) => {
    const item = document.createElement('div');
    item.classList.add('result-item');
    item.dataset.queueIdx = idx;
    if(idx === currentTrackIndex && playingFrom === 'queue') item.classList.add('selected');

    const artwork = track.artworkUrl100 ? track.artworkUrl100.replace('100x100bb', '60x60bb') : '';
    const liked = isFavorite(track);

    item.innerHTML = `
      <span class="result-item-drag-handle" title="Trascina per riordinare">⠿</span>
      <img src="${escapeHTML(artwork)}" alt="">
      <div class="result-item-info">
        <span class="result-item-title">${escapeHTML(track.trackName)}</span>
        <span class="result-item-artist">${escapeHTML(track.artistName)}</span>
      </div>
      <button type="button" class="result-item-like-btn${liked ? ' liked' : ''}" title="${liked ? 'Rimuovi dai preferiti' : 'Aggiungi ai preferiti'}">${liked ? '★' : '☆'}</button>
      <button type="button" class="result-item-queue-btn" title="Rimuovi dalla coda">✖</button>
    `;

    item.addEventListener('click', (e) => {
      e.stopPropagation();
      if(e.target.closest('.result-item-queue-btn, .result-item-like-btn, .result-item-drag-handle')) return;
      currentTrackIndex = idx;
      playingFrom = 'queue';
      shuffleOrder = [];
      loadTrack(currentTrackIndex);
      startPlayback();
      closeDropdown();
    });

    item.querySelector('.result-item-queue-btn').addEventListener('click', (e) => {
      e.stopPropagation();
      removeFromQueueAt(idx);
    });

    item.querySelector('.result-item-like-btn').addEventListener('click', (e) => {
      e.stopPropagation();
      toggleFavorite(track);
      renderActiveList();
      if(playingFrom === 'queue' && idx === currentTrackIndex) updateLikeButtonState(track);
    });

    attachQueueDragHandle(item.querySelector('.result-item-drag-handle'), item, idx);

    resultsList.appendChild(item);
  });
}

function renderFavoritesList() {
  resultsList.innerHTML = "";
  if(favorites.length === 0) {
    resultsList.innerHTML = '<div class="result-item-empty">Nessun preferito ancora. Tocca ☆ su un brano.</div>';
    return;
  }
  favorites.forEach((track) => {
    const item = document.createElement('div');
    item.classList.add('result-item');
    const artwork = track.artworkUrl100 ? track.artworkUrl100.replace('100x100bb', '60x60bb') : '';
    const inQueue = queue.some(t => t.trackId === track.trackId);

    item.innerHTML = `
      <img src="${escapeHTML(artwork)}" alt="">
      <div class="result-item-info">
        <span class="result-item-title">${escapeHTML(track.trackName)}${track.isFull ? '<span class="full-track-badge">FULL</span>' : ''}</span>
        <span class="result-item-artist">${escapeHTML(track.artistName)}</span>
      </div>
      <button type="button" class="result-item-like-btn liked" title="Rimuovi dai preferiti">★</button>
      <button type="button" class="result-item-queue-btn${inQueue ? ' in-queue' : ''}" title="${inQueue ? 'Rimuovi dalla coda' : 'Aggiungi alla coda'}">${inQueue ? '✓' : '+'}</button>
    `;

    item.addEventListener('click', (e) => {
      e.stopPropagation();
      if(e.target.closest('.result-item-queue-btn, .result-item-like-btn')) return;
      // Riproduce direttamente il preferito: lo trattiamo come un mini-risultato singolo
      searchResults = [track];
      currentTrackIndex = 0;
      playingFrom = 'results';
      shuffleOrder = [];
      loadTrack(currentTrackIndex);
      startPlayback();
      closeDropdown();
    });

    item.querySelector('.result-item-queue-btn').addEventListener('click', (e) => {
      e.stopPropagation();
      toggleQueueTrack(track);
      renderActiveList();
    });

    item.querySelector('.result-item-like-btn').addEventListener('click', (e) => {
      e.stopPropagation();
      toggleFavorite(track);
      renderActiveList();
    });

    resultsList.appendChild(item);
  });
}

// ==========================================
// RIORDINO CODA VIA DRAG (pointer events: mouse + touch)
// ==========================================
function attachQueueDragHandle(handle, item, idx) {
  if(!handle) return;
  let dragging = false;
  let placeholderIdx = idx;

  handle.addEventListener('pointerdown', (e) => {
    e.stopPropagation();
    dragging = true;
    placeholderIdx = Number(item.dataset.queueIdx);
    item.classList.add('dragging');
    try { handle.setPointerCapture(e.pointerId); } catch(err) {}
  });

  handle.addEventListener('pointermove', (e) => {
    if(!dragging) return;
    const overEl = document.elementFromPoint(e.clientX, e.clientY);
    const overItem = overEl ? overEl.closest('.result-item') : null;
    resultsList.querySelectorAll('.result-item').forEach(el => el.classList.remove('drag-over'));
    if(overItem && overItem !== item) {
      overItem.classList.add('drag-over');
      placeholderIdx = Number(overItem.dataset.queueIdx);
    }
  });

  function finishDrag() {
    if(!dragging) return;
    dragging = false;
    item.classList.remove('dragging');
    resultsList.querySelectorAll('.result-item').forEach(el => el.classList.remove('drag-over'));
    const fromIdx = Number(item.dataset.queueIdx);
    if(placeholderIdx !== fromIdx) {
      reorderQueue(fromIdx, placeholderIdx);
    }
  }
  handle.addEventListener('pointerup', finishDrag);
  handle.addEventListener('pointercancel', finishDrag);
}

function reorderQueue(fromIdx, toIdx) {
  if(fromIdx < 0 || fromIdx >= queue.length || toIdx < 0 || toIdx >= queue.length) return;
  const wasCurrentFrom = (playingFrom === 'queue' && currentTrackIndex === fromIdx);
  const [moved] = queue.splice(fromIdx, 1);
  queue.splice(toIdx, 0, moved);

  // Mantiene puntato lo stesso brano in riproduzione dopo il riordino
  if(playingFrom === 'queue') {
    if(wasCurrentFrom) currentTrackIndex = toIdx;
    else if(fromIdx < currentTrackIndex && toIdx >= currentTrackIndex) currentTrackIndex--;
    else if(fromIdx > currentTrackIndex && toIdx <= currentTrackIndex) currentTrackIndex++;
  }
  shuffleOrder = [];
  persistCollectionState();
  renderActiveList();
}

function toggleQueueTrack(track) {
  const existingIdx = queue.findIndex(t => t.trackId === track.trackId);
  if(existingIdx > -1) {
    removeFromQueueAt(existingIdx);
  } else {
    queue.push(track);
    dropdownArrow.classList.remove('disabled');
    persistCollectionState();
  }
  if(queueCountEl) queueCountEl.textContent = queue.length;
}

function removeFromQueueAt(idx) {
  const wasPlayingThis = (playingFrom === 'queue' && idx === currentTrackIndex);
  queue.splice(idx, 1);
  if(playingFrom === 'queue' && idx < currentTrackIndex) currentTrackIndex--;
  if(queueCountEl) queueCountEl.textContent = queue.length;
  persistCollectionState();
  renderActiveList();
  if(wasPlayingThis) {
    // il brano in riproduzione è stato rimosso dalla coda: passa al successivo se possibile
    if(queue.length > 0) {
      currentTrackIndex = Math.min(currentTrackIndex, queue.length - 1);
      loadTrack(currentTrackIndex);
    } else {
      stopPlayback();
    }
  }
}

// ==========================================
// LISTA ATTIVA (risultati o coda) IN BASE A CHI STA SUONANDO
// ==========================================
function getActiveList() {
  return playingFrom === 'queue' ? queue : searchResults;
}

function loadTrack(index) {
  const list = getActiveList();
  if(!list[index]) return;
  const track = list[index];
  currentTrack = track;
  lyricsRequestId++;
  if(lyricsPanel) lyricsPanel.classList.add('hidden');

  audioPlayer.pause();
  audioPlayer.currentTime = 0;
  playBtn.classList.remove('playing');

  updateGlitchText(songTitle, track.trackName.toUpperCase());
  songArtist.textContent = `${track.artistName} (${index+1}/${list.length})${playingFrom === 'queue' ? ' · CODA' : ''}${track.isFull ? ' · BRANO COMPLETO' : ''}`;
  const artworkUrl = track.artworkUrl100 ? track.artworkUrl100.replace('100x100bb', '300x300bb') : '';
  songCover.src = artworkUrl;
  songCover.classList.toggle('hidden', !artworkUrl);
  updateVinylOrb(artworkUrl);

  if (document.body.getAttribute('data-theme') === 'auto') {
    extractPaletteFromImage(songCover.src);
  }

  audioPlayer.src = track.previewUrl;
  playBtn.classList.add('ready');
  if(lyricsBtn) lyricsBtn.classList.remove('disabled');
  glitchBtn.classList.remove('disabled');
  if(eightBitBtn) eightBitBtn.classList.remove('disabled');
  if(likeBtn) likeBtn.classList.remove('disabled');

  const hasMultiple = list.length > 1;
  if(hasMultiple) { nextBtn.classList.remove('disabled'); prevBtn.classList.remove('disabled'); }
  else { nextBtn.classList.add('disabled'); prevBtn.classList.add('disabled'); }

  shuffleBtn.classList.toggle('disabled', !hasMultiple);
  repeatBtn.classList.toggle('disabled', list.length === 0);

  renderActiveList();
  updateLikeButtonState(track);
  updateMediaSessionMetadata(track);
  loadWaveform(track);
}

dropdownArrow.addEventListener('click', (e) => {
  e.stopPropagation();
  if(searchResults.length === 0 && queue.length === 0 && favorites.length === 0 && playHistory.length === 0 && playlists.length === 0) return;
  if(dropdownContainer.classList.contains('open')) closeDropdown();
  else openDropdown();
});

function startPlayback() {
  initAudioAnalyser();
  audioPlayer.play()
    .then(() => playBtn.classList.add('playing'))
    .catch(error => {
      playBtn.classList.remove('playing');
      songArtist.textContent = error.name === 'NotAllowedError'
        ? 'Il browser ha bloccato la riproduzione: premi Play per riprovare.'
        : `Riproduzione non riuscita: ${error.message || 'sorgente non disponibile'}`;
    });
}

function stopPlayback() {
  audioPlayer.pause();
  playBtn.classList.remove('playing');
}

function handlePlayToggle(e) {
  e.stopPropagation();
  if(!audioPlayer || !audioPlayer.src) return;
  if(audioPlayer.paused) startPlayback();
  else stopPlayback();
}

// ==========================================
// PRECEDENTE / SUCCESSIVO / SHUFFLE / REPEAT
// ==========================================
function buildShuffleOrder(length) {
  const arr = Array.from({ length }, (_, i) => i);
  for(let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  const curPos = arr.indexOf(currentTrackIndex);
  if(curPos > -1) {
    arr.splice(curPos, 1);
    arr.unshift(currentTrackIndex);
  }
  shuffleOrder = arr;
  shufflePos = 0;
}

function handleNext(isAutoplay) {
  const list = getActiveList();
  if(!list.length) return;
  let nextIndex;

  if(isShuffle) {
    if(shuffleOrder.length !== list.length) buildShuffleOrder(list.length);
    if(shufflePos >= shuffleOrder.length - 1) {
      if(repeatMode !== 'all') {
        if(isAutoplay) { stopPlayback(); return; }
        buildShuffleOrder(list.length);
        nextIndex = shuffleOrder[0];
      } else {
        buildShuffleOrder(list.length);
        nextIndex = shuffleOrder[0];
      }
    } else {
      shufflePos++;
      nextIndex = shuffleOrder[shufflePos];
    }
  } else {
    nextIndex = currentTrackIndex + 1;
    if(nextIndex >= list.length) {
      if(repeatMode === 'all') nextIndex = 0;
      else { if(isAutoplay) stopPlayback(); return; }
    }
  }

  currentTrackIndex = nextIndex;
  transitionToTrack(currentTrackIndex);
}

function handlePrev() {
  const list = getActiveList();
  if(!list.length) return;
  let prevIndex;

  if(isShuffle && shuffleOrder.length === list.length) {
    shufflePos = (shufflePos - 1 + shuffleOrder.length) % shuffleOrder.length;
    prevIndex = shuffleOrder[shufflePos];
  } else {
    prevIndex = currentTrackIndex - 1;
    if(prevIndex < 0) prevIndex = repeatMode === 'all' ? list.length - 1 : 0;
  }

  currentTrackIndex = prevIndex;
  transitionToTrack(currentTrackIndex);
}

nextBtn.addEventListener('click', (e) => { e.stopPropagation(); handleNext(false); });
prevBtn.addEventListener('click', (e) => { e.stopPropagation(); handlePrev(); });

shuffleBtn.addEventListener('click', (e) => {
  e.stopPropagation();
  isShuffle = !isShuffle;
  shuffleBtn.classList.toggle('active', isShuffle);
  if(isShuffle) buildShuffleOrder(getActiveList().length);
  else shuffleOrder = [];
});

function updateAudioEffects() {
  glitchBtn.classList.toggle('active', isGlitchEnabled);
  if(eightBitBtn) eightBitBtn.classList.toggle('active', isEightBitEnabled);
  if(!audioFilters.distortion || !audioFilters.lowpass) return;
  const curve = new Float32Array(1024);
  for(let i = 0; i < curve.length; i++) {
    const input = (i * 2) / (curve.length - 1) - 1;
    if(isGlitchEnabled) {
      curve[i] = Math.tanh(input * 5);
    } else if(isEightBitEnabled) {
      const levels = 256;
      curve[i] = Math.round(((input + 1) / 2) * (levels - 1)) / (levels - 1) * 2 - 1;
    } else {
      curve[i] = input;
    }
  }
  audioFilters.distortion.curve = isGlitchEnabled || isEightBitEnabled ? curve : null;
  audioFilters.distortion.oversample = isGlitchEnabled ? '4x' : 'none';
  audioFilters.lowpass.frequency.setTargetAtTime(isGlitchEnabled ? 2200 : 18000, getAudioContext().currentTime, 0.04);
}

glitchBtn.addEventListener('click', e => {
  e.stopPropagation();
  isGlitchEnabled = !isGlitchEnabled;
  updateAudioEffects();
});

if(eightBitBtn) {
  eightBitBtn.addEventListener('click', e => {
    e.stopPropagation();
    isEightBitEnabled = !isEightBitEnabled;
    updateAudioEffects();
  });
}

repeatBtn.addEventListener('click', (e) => {
  e.stopPropagation();
  if(repeatMode === 'off') repeatMode = 'all';
  else if(repeatMode === 'all') repeatMode = 'one';
  else repeatMode = 'off';
  repeatBtn.classList.toggle('active', repeatMode !== 'off');
  repeatBtn.classList.toggle('repeat-one', repeatMode === 'one');
});

// AUTOPLAY: quando una traccia finisce, passa automaticamente alla successiva
// (o la ripete, se repeatMode è 'one').
audioPlayer.addEventListener('ended', () => {
  if(repeatMode === 'one') {
    audioPlayer.currentTime = 0;
    audioPlayer.play().catch(() => {});
    return;
  }
  handleNext(true);
});

playBtn.addEventListener('click', handlePlayToggle);
playBtn.addEventListener('keydown', e => {
  if(e.key === 'Enter' || e.key === ' ') {
    e.preventDefault();
    handlePlayToggle(e);
  }
});
searchBtn.addEventListener('click', (e) => {
  if(e.target === dropdownArrow || dropdownArrow.contains(e.target)) return;
  clearTimeout(searchDebounceTimer);
  searchSong();
});

searchInput.addEventListener('keypress', (e) => {
  if(e.key === "Enter") {
    clearTimeout(searchDebounceTimer);
    searchSong();
  }
});

// ==========================================
// 5. SELEZIONE TEMI
// ==========================================
const themeChips = document.querySelectorAll('.theme-chip');

themeChips.forEach(chip => {
  chip.addEventListener('click', () => {
    themeChips.forEach(c => c.classList.remove('active'));
    chip.classList.add('active');

    const selectedTheme = chip.getAttribute('data-theme-val');
    document.body.setAttribute('data-theme', selectedTheme);

    const newColors = themeColorPalette[selectedTheme] || themeColorPalette.cyan;
    floatingTexts.forEach((state, index) => {
      state.element.style.color = newColors[index % newColors.length];
    });

    if (selectedTheme === 'auto' && songCover.src) {
      extractPaletteFromImage(songCover.src);
    } else if (selectedTheme !== 'auto') {
      document.body.style.removeProperty('--neon-cyan');
      document.body.style.removeProperty('--neon-pink');
      document.body.style.removeProperty('--neon-blue');
      document.body.style.removeProperty('--neon-amber');
      document.body.style.removeProperty('--bg-dark');
    }

    playRetroSound(1000, 'sine', 0.05);
    triggerStaticEffect();
    saveSettings();
  });
});

// ==========================================
// SELEZIONE SORGENTE RICERCA (ITUNES / JAMENDO)
// ==========================================
const sourceChips = document.querySelectorAll('.source-chip');

sourceChips.forEach(chip => {
  chip.addEventListener('click', () => {
    sourceChips.forEach(c => c.classList.remove('active'));
    chip.classList.add('active');
    searchSource = chip.getAttribute('data-source-val');
    playRetroSound(900, 'sine', 0.05);
    saveSettings();

    // Se c'è già una ricerca digitata, la rilancia subito sulla nuova sorgente
    if(searchInput.value.trim()) searchSong();
  });
});

function extractPaletteFromImage(imgUrl) {
  if (!imgUrl) return;
  const img = new Image();
  img.crossOrigin = "Anonymous";
  img.src = imgUrl;

  img.onload = () => {
    const canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d');
    canvas.width = 80;
    canvas.height = 80;
    ctx.drawImage(img, 0, 0, 80, 80);

    try {
      const imageData = ctx.getImageData(0, 0, 80, 80).data;
      let r = 0, g = 0, b = 0, count = 0;

      for (let i = 0; i < imageData.length; i += 16) {
        r += imageData[i];
        g += imageData[i + 1];
        b += imageData[i + 2];
        count++;
      }

      r = Math.floor(r / count);
      g = Math.floor(g / count);
      b = Math.floor(b / count);

      const luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b;

      let neonR = r, neonG = g, neonB = b;
      
      if (luminance < 110) {
        const factor = 150 / Math.max(luminance, 10);
        neonR = Math.min(255, Math.floor(r * factor));
        neonG = Math.min(255, Math.floor(g * factor));
        neonB = Math.min(255, Math.floor(b * factor));
      }

      const dominantColor = `rgb(${neonR}, ${neonG}, ${neonB})`;
      const secondaryColor = `rgb(${Math.min(255, 255 - neonR + 50)}, ${Math.min(255, 255 - neonG + 50)}, ${Math.min(255, 255 - neonB + 50)})`;
      const darkBg = `rgb(${Math.floor(r * 0.12)}, ${Math.floor(g * 0.12)}, ${Math.floor(b * 0.12)})`;

      if (document.body.getAttribute('data-theme') === 'auto') {
        document.body.style.setProperty('--neon-cyan', dominantColor);
        document.body.style.setProperty('--neon-pink', secondaryColor);
        document.body.style.setProperty('--neon-amber', dominantColor);
        document.body.style.setProperty('--neon-blue', secondaryColor);
        document.body.style.setProperty('--bg-dark', darkBg);

        floatingTexts.forEach((state, index) => {
          state.element.style.color = (index % 2 === 0) ? dominantColor : secondaryColor;
        });
      }
    } catch (e) {}
  };
}

// ==========================================
// 6. PERSISTENZA (localStorage): tema, volume, sorgente, preferiti, cronologia
// ==========================================
const LS_KEYS = {
  settings: 'musicEngine.settings',
  favorites: 'musicEngine.favorites',
  recentSearches: 'musicEngine.recentSearches',
  history: 'musicEngine.history',
  playlists: 'musicEngine.playlists',
  queue: 'musicEngine.queue'
};

let favorites = [];
let recentSearches = [];

function loadFromStorage(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch(e) { return fallback; }
}

function saveToStorage(key, value) {
  try { localStorage.setItem(key, JSON.stringify(value)); } catch(e) {}
}

function serializableTrack(track) {
  return { ...track };
}

function persistCollectionState() {
  saveToStorage(LS_KEYS.history, playHistory.slice(0, 100));
  saveToStorage(LS_KEYS.playlists, playlists.map(playlist => ({
    id: playlist.id,
    name: playlist.name,
    tracks: playlist.tracks.map(serializableTrack)
  })));
  saveToStorage(LS_KEYS.queue, queue.map(serializableTrack));
}

function saveSettings() {
  saveToStorage(LS_KEYS.settings, {
    theme: document.body.getAttribute('data-theme'),
    volume: audioPlayer ? audioPlayer.volume : 0.8,
    source: searchSource
  });
}

function restoreSettings() {
  const s = loadFromStorage(LS_KEYS.settings, null);
  if(!s) return;

  if(s.theme) {
    const chip = document.querySelector(`.theme-chip[data-theme-val="${s.theme}"]`);
    if(chip) {
      document.querySelectorAll('.theme-chip').forEach(c => c.classList.remove('active'));
      chip.classList.add('active');
      document.body.setAttribute('data-theme', s.theme);
      const newColors = themeColorPalette[s.theme] || themeColorPalette.cyan;
      floatingTexts.forEach((state, index) => {
        state.element.style.color = newColors[index % newColors.length];
      });
    }
  }

  if(typeof s.volume === 'number' && volumeSlider && audioPlayer) {
    audioPlayer.volume = s.volume;
    volumeSlider.value = s.volume;
    volIcon.textContent = s.volume === 0 ? "🔇" : (s.volume < 0.5 ? "🔉" : "🔊");
  }

  if(s.source) {
    const chip = document.querySelector(`.source-chip[data-source-val="${s.source}"]`);
    if(chip) {
      document.querySelectorAll('.source-chip').forEach(c => c.classList.remove('active'));
      chip.classList.add('active');
      searchSource = s.source;
    }
  }
}

function updateFavoritesBadge() {
  if(favCountEl) favCountEl.textContent = String(favorites.length);
}

function updateQueueBadge() {
  if(queueCountEl) queueCountEl.textContent = String(queue.length);
}

function loadSettings() {
  restoreSettings();
  updateFavoritesBadge();
  updateQueueBadge();
}

function runBootScreen() {
  if(bootScreen) {
    bootScreen.classList.add('hidden');
  }
  updateFavoritesBadge();
  updateQueueBadge();
  renderRecentSearches();
  if(searchInput && searchInput.value.trim() === '') showRecentSearches();
  if(volumeSlider && audioPlayer) {
    audioPlayer.volume = parseFloat(volumeSlider.value || "0.8");
  }
}

// ==========================================
// PREFERITI
// ==========================================
function isFavorite(track) {
  return favorites.some(t => t.trackId === track.trackId);
}

function toggleFavorite(track) {
  const idx = favorites.findIndex(t => t.trackId === track.trackId);
  if(idx > -1) favorites.splice(idx, 1);
  else favorites.push(track);
  saveToStorage(LS_KEYS.favorites, favorites.map(serializableTrack));
  if(favCountEl) favCountEl.textContent = favorites.length;
}

function updateLikeButtonState(track) {
  if(!likeBtn) return;
  const liked = isFavorite(track);
  likeBtn.classList.toggle('active', liked);
  likeBtn.textContent = liked ? '♥' : '♡';
}

if(likeBtn) {
  likeBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    const list = getActiveList();
    const track = list[currentTrackIndex];
    if(!track) return;
    toggleFavorite(track);
    updateLikeButtonState(track);
    renderActiveList();
  });
}

// ==========================================
// CRONOLOGIA RICERCHE RECENTI
// ==========================================
function saveRecentSearch(query) {
  recentSearches = recentSearches.filter(q => q.toLowerCase() !== query.toLowerCase());
  recentSearches.unshift(query);
  recentSearches = recentSearches.slice(0, 8);
  saveToStorage(LS_KEYS.recentSearches, recentSearches);
}

function renderRecentSearches() {
  if(!recentSearchesEl) return;
  if(recentSearches.length === 0) { recentSearchesEl.innerHTML = ''; return; }
  recentSearchesEl.innerHTML = recentSearches.map(q =>
    `<button type="button" class="recent-chip">${escapeHTML(q)}</button>`
  ).join('');
  recentSearchesEl.querySelectorAll('.recent-chip').forEach((chip, i) => {
    chip.addEventListener('click', (e) => {
      e.stopPropagation();
      searchInput.value = recentSearches[i];
      hideRecentSearches();
      searchSong();
    });
  });
}

function showRecentSearches() {
  if(!recentSearchesEl) return;
  if(searchInput.value.trim() !== '' || recentSearches.length === 0) return;
  renderRecentSearches();
  recentSearchesEl.classList.add('visible');
}

function hideRecentSearches() {
  if(recentSearchesEl) recentSearchesEl.classList.remove('visible');
}

if(searchInput) {
  searchInput.addEventListener('focus', showRecentSearches);
  searchInput.addEventListener('input', () => {
    if(searchInput.value.trim() !== '') hideRecentSearches();
    else showRecentSearches();
  });
  document.addEventListener('click', (e) => {
    if(!e.target.closest('.search-wrapper')) hideRecentSearches();
  });
}

// ==========================================
// MEDIA SESSION API (lockscreen, notifiche, tasti multimediali)
// ==========================================
function updateMediaSessionMetadata(track) {
  if(!('mediaSession' in navigator)) return;
  try {
    navigator.mediaSession.metadata = new MediaMetadata({
      title: track.trackName,
      artist: track.artistName,
      album: track.isFull ? 'Jamendo (brano completo)' : 'iTunes (anteprima)',
      artwork: track.artworkUrl100 ? [
        { src: track.artworkUrl100.replace('100x100bb', '300x300bb'), sizes: '300x300', type: 'image/jpeg' }
      ] : []
    });
  } catch(e) {}
}

function updateMediaSessionPosition() {
  if(!('mediaSession' in navigator) || !navigator.mediaSession.setPositionState) return;
  if(!audioPlayer.duration || isNaN(audioPlayer.duration)) return;
  try {
    navigator.mediaSession.setPositionState({
      duration: audioPlayer.duration,
      playbackRate: audioPlayer.playbackRate || 1,
      position: Math.min(audioPlayer.currentTime, audioPlayer.duration)
    });
  } catch(e) {}
}

function setupMediaSessionHandlers() {
  if(!('mediaSession' in navigator)) return;
  try {
    navigator.mediaSession.setActionHandler('play', () => startPlayback());
    navigator.mediaSession.setActionHandler('pause', () => stopPlayback());
    navigator.mediaSession.setActionHandler('previoustrack', () => handlePrev());
    navigator.mediaSession.setActionHandler('nexttrack', () => handleNext(false));
    navigator.mediaSession.setActionHandler('seekto', (details) => {
      if(details.seekTime != null && audioPlayer.duration) {
        audioPlayer.currentTime = details.seekTime;
      }
    });
  } catch(e) {}
}
setupMediaSessionHandlers();

audioPlayer.addEventListener('play', () => {
  document.body.classList.add('is-playing');
  if('mediaSession' in navigator) navigator.mediaSession.playbackState = 'playing';
  recordPlayedTrack();
});
audioPlayer.addEventListener('pause', () => {
  document.body.classList.remove('is-playing');
  if('mediaSession' in navigator) navigator.mediaSession.playbackState = 'paused';
});
audioPlayer.addEventListener('error', () => {
  if(!currentTrack) return;
  playBtn.classList.remove('playing');
  const code = audioPlayer.error ? audioPlayer.error.code : 0;
  songArtist.textContent = code
    ? `Errore audio ${code}: il formato o la sorgente non è riproducibile.`
    : 'La sorgente audio non è disponibile.';
});

function recordPlayedTrack() {
  if(!currentTrack) return;
  const saved = { ...serializableTrack(currentTrack), playedAt: Date.now() };
  playHistory = playHistory.filter(track => track.trackId !== saved.trackId);
  playHistory.unshift(saved);
  playHistory = playHistory.slice(0, 100);
  persistCollectionState();
  if(activeTab === 'history') renderActiveList();
}

if(lyricsBtn) {
  lyricsBtn.addEventListener('click', async () => {
    if(!currentTrack) return;
    const track = currentTrack;
    const requestId = ++lyricsRequestId;
    lyricsPanel.classList.remove('hidden');
    lyricsContent.textContent = 'Ricerca del testo in corso…';
    lyricsSource.classList.add('hidden');
    try {
      const params = new URLSearchParams({
        track_name: track.trackName,
        artist_name: track.artistName
      });
      const response = await fetch(`https://lrclib.net/api/get?${params.toString()}`);
      if(!response.ok) throw new Error(response.status === 404 ? 'Testo non disponibile per questo brano.' : `Servizio testi non disponibile (${response.status}).`);
      const data = await response.json();
      if(requestId !== lyricsRequestId) return;
      const lyrics = data.syncedLyrics || data.plainLyrics;
      if(!lyrics) {
        lyricsContent.textContent = 'Testo non disponibile per questo brano.';
        return;
      }
      lyricsContent.textContent = lyrics;
      lyricsSource.href = data.url || 'https://lrclib.net/';
      lyricsSource.classList.remove('hidden');
    } catch(error) {
      if(requestId !== lyricsRequestId) return;
      lyricsContent.textContent = error.message || 'Impossibile recuperare il testo. Verifica la connessione.';
    }
  });
}

if(closeLyricsBtn) {
  closeLyricsBtn.addEventListener('click', () => lyricsPanel.classList.add('hidden'));
}

// ==========================================
// SCORCIATOIE DA TASTIERA
// ==========================================
document.addEventListener('keydown', (e) => {
  const tag = (document.activeElement && document.activeElement.tagName) || '';
  if(tag === 'INPUT' || tag === 'TEXTAREA') return; // non intercettare mentre si scrive

  switch(e.key) {
    case ' ':
    case 'Spacebar':
      e.preventDefault();
      if(audioPlayer.src) handlePlayToggle(e);
      break;
    case 'ArrowRight':
      if(audioPlayer.duration) audioPlayer.currentTime = Math.min(audioPlayer.duration, audioPlayer.currentTime + 5);
      break;
    case 'ArrowLeft':
      if(audioPlayer.duration) audioPlayer.currentTime = Math.max(0, audioPlayer.currentTime - 5);
      break;
    case 'ArrowUp':
      e.preventDefault();
      audioPlayer.volume = Math.min(1, audioPlayer.volume + 0.05);
      if(volumeSlider) volumeSlider.value = audioPlayer.volume;
      if(volIcon) volIcon.textContent = audioPlayer.volume === 0 ? '🔇' : (audioPlayer.volume < 0.5 ? '🔉' : '🔊');
      saveSettings();
      break;
    case 'ArrowDown':
      e.preventDefault();
      audioPlayer.volume = Math.max(0, audioPlayer.volume - 0.05);
      if(volumeSlider) volumeSlider.value = audioPlayer.volume;
      if(volIcon) volIcon.textContent = audioPlayer.volume === 0 ? '🔇' : (audioPlayer.volume < 0.5 ? '🔉' : '🔊');
      saveSettings();
      break;
    case 'n': case 'N':
      handleNext(false);
      break;
    case 'p': case 'P':
      handlePrev();
      break;
  }
});

if(miniPlayerBtn) {
  miniPlayerBtn.addEventListener('click', e => {
    e.stopPropagation();
    const enabled = document.body.classList.toggle('mini-player-mode');
    miniPlayerBtn.setAttribute('aria-pressed', String(enabled));
    miniPlayerBtn.setAttribute('aria-label', enabled ? 'Esci dal mini player' : 'Attiva mini player');
    miniPlayerBtn.title = enabled ? 'Esci dal mini player' : 'Mini player';
  });
}

// ==========================================
// WAVEFORM REALE (analisi del buffer audio)
// ==========================================
let waveformPeaks = null;
let waveformLoadToken = 0;

async function loadWaveform(track) {
  if(!waveformCanvas) return;
  const myToken = ++waveformLoadToken;
  waveformPeaks = null;
  drawWaveformProgress(); // pulisce/mostra placeholder mentre carica

  try {
    const ctx = getAudioContext();
    const res = await fetch(track.previewUrl);
    const arrayBuffer = await res.arrayBuffer();
    if(myToken !== waveformLoadToken) return; // il brano è già cambiato di nuovo
    const audioBuffer = await ctx.decodeAudioData(arrayBuffer);
    if(myToken !== waveformLoadToken) return;

    const channelData = audioBuffer.getChannelData(0);
    const barCount = 90;
    const blockSize = Math.floor(channelData.length / barCount);
    const peaks = [];
    for(let i = 0; i < barCount; i++) {
      let sum = 0;
      const start = i * blockSize;
      for(let j = 0; j < blockSize; j++) sum += Math.abs(channelData[start + j] || 0);
      peaks.push(sum / blockSize);
    }
    const max = Math.max(...peaks, 0.0001);
    waveformPeaks = peaks.map(p => p / max);
    drawWaveformProgress();
  } catch(e) {
    // CORS bloccato o formato non decodificabile: si degrada silenziosamente
    // alla semplice progress bar (l'input range resta comunque interattivo).
    waveformPeaks = null;
    drawWaveformProgress();
  }
}

function drawWaveformProgress() {
  if(!waveformCanvas) return;
  const wctx = waveformCanvas.getContext('2d');
  const w = waveformCanvas.width, h = waveformCanvas.height;
  wctx.clearRect(0, 0, w, h);

  const cyan = getComputedStyle(document.body).getPropertyValue('--neon-cyan').trim() || '#00ffcc';
  const pink = getComputedStyle(document.body).getPropertyValue('--neon-pink').trim() || '#ff007f';
  const progress = audioPlayer.duration ? (audioPlayer.currentTime / audioPlayer.duration) : 0;

  if(!waveformPeaks) {
    // Placeholder: linea piatta tratteggiata finché la waveform non è pronta
    wctx.strokeStyle = cyan;
    wctx.globalAlpha = 0.3;
    wctx.setLineDash([2, 3]);
    wctx.beginPath();
    wctx.moveTo(0, h/2);
    wctx.lineTo(w, h/2);
    wctx.stroke();
    wctx.setLineDash([]);
    wctx.globalAlpha = 1;
    return;
  }

  const barCount = waveformPeaks.length;
  const barWidth = w / barCount;
  waveformPeaks.forEach((peak, i) => {
    const barHeight = Math.max(2, peak * h);
    const x = i * barWidth;
    const y = (h - barHeight) / 2;
    wctx.fillStyle = (i / barCount) <= progress ? pink : cyan;
    wctx.globalAlpha = (i / barCount) <= progress ? 1 : 0.45;
    wctx.fillRect(x, y, Math.max(1, barWidth - 1), barHeight);
  });
  wctx.globalAlpha = 1;
}

// ==========================================
// AVVIO DIRETTO SENZA BOOT SCREEN
// ==========================================
document.addEventListener('DOMContentLoaded', () => {
  if (typeof renderRecentSearches === 'function') renderRecentSearches();
  if (typeof updateFavoritesBadge === 'function') updateFavoritesBadge();
  if (typeof updateQueueBadge === 'function') updateQueueBadge();
  if (typeof loadSettings === 'function') loadSettings();
});

// ==========================================
// RUMORE STATICO CRT (al cambio tema)
// ==========================================
function triggerStaticEffect() {
  if(!crtStaticEl) return;
  crtStaticEl.classList.remove('active');
  // forza il reflow per poter far ripartire l'animazione anche se il tema
  // viene cambiato più volte di seguito
  void crtStaticEl.offsetWidth;
  crtStaticEl.classList.add('active');
  setTimeout(() => crtStaticEl.classList.remove('active'), 400);
}

// ==========================================
// INIZIALIZZAZIONE
// ==========================================
favorites = loadFromStorage(LS_KEYS.favorites, []);
recentSearches = loadFromStorage(LS_KEYS.recentSearches, []);
playHistory = loadFromStorage(LS_KEYS.history, []);
playlists = loadFromStorage(LS_KEYS.playlists, []);
queue = loadFromStorage(LS_KEYS.queue, []);
if(!Array.isArray(favorites)) favorites = [];
if(!Array.isArray(recentSearches)) recentSearches = [];
if(!Array.isArray(playHistory)) playHistory = [];
if(!Array.isArray(playlists)) playlists = [];
if(!Array.isArray(queue)) queue = [];
if(favCountEl) favCountEl.textContent = favorites.length;
restoreSettings();
runBootScreen();