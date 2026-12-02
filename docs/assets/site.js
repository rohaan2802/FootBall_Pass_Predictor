// This manifest is shared with the README: order, titles, captions, and file stems.
const figures = [
  ['01_project_scope','Project overview','overview','Input-to-output scope: receiver ranking, not match prediction.'],
  ['02_dataset_schema','MLSA18-style CSV schema','data','Verified 60-column event and coordinate contract.'],
  ['03_dataset_profile','Local data profile','data','CSV counts and missing-pair convention measured locally.'],
  ['04_xls_csv_comparison','CSV and XLS roles','data','Equivalent records; CSV runs the program and XLS supports inspection.'],
  ['05_parser_validation','Strict parser validation','method','Schema, width, ID, numeric and coordinate-pair checks.'],
  ['06_tracking_snapshot','Representative tracking snapshot','data','First CSV snapshot plotted in pitch coordinates.'],
  ['07_candidate_filter','Eligible receiver filtering','method','Only on-field teammates become receiver candidates.'],
  ['08_distance_geometry','Distance geometry','method','Euclidean sender-to-candidate distance starts every ranking.'],
  ['09_pressure_rule','Pressure rule','method','A close opponent adds a documented pressure cost.'],
  ['10_passing_lane','Passing-lane awareness','method','Opponents close to the open segment add lane costs.'],
  ['11_progression_proxy','Progression proxy','method','Experimental orientation proxy is labelled, not promoted as fact.'],
  ['12_grouping_workflow','Formation grouping workflow','method','Deterministic 56-value formation clustering into 14 groups.'],
  ['13_group_counts','Inferred group counts','data','All inferred group sizes sum to the parsed-row total.'],
  ['14_partition_invariant','Partition invariant','verification','Every parsed row belongs to exactly one inferred group.'],
  ['15_baseline_definition','Expected uniform baseline','results','Unrankable recorded receivers contribute zero expected hits.'],
  ['16_top1_comparison','Top-1 comparison','results','Top-1 rates on one common eligible-row denominator.'],
  ['17_top2_comparison','Top-2 comparison','results','Top-2 rates on the same eligible examples.'],
  ['18_top3_comparison','Top-3 comparison','results','Top-3 rates on the same eligible examples.'],
  ['19_strategy_matrix','Eight strategy matrix','results','Heuristic and exploratory status is visible.'],
  ['20_demo_ranking','Real demo ranking','results','A saved receiver ranking from the actual dataset.'],
  ['21_error_samples','Saved error samples','verification','Representative misses remain available for inspection.'],
  ['22_test_checks','Focused test checks','verification','Nine behaviour-oriented checks verified locally.'],
  ['23_build_run','Build and run workflow','verification','Windows scripts compile, test and reproduce reports.'],
  ['24_reproducibility_limits','Reproducibility boundaries','verification','Supported conclusions and important limitations.']
];

const root = document.documentElement;
const gallery = document.querySelector('#gallery');
const themeButton = document.querySelector('#theme');
const menuButton = document.querySelector('#menu');
const navigation = document.querySelector('#nav-links');
const topButton = document.querySelector('#to-top');

gallery.innerHTML = figures.map(([file, title, category, caption], index) => `
  <button class="figure" type="button" data-category="${category}" data-index="${index}"
    aria-label="Open figure ${index + 1}: ${title}">
    <img src="assets/figures/previews/${file}.png" alt="Figure ${index + 1}: ${title}"
      width="960" height="600" loading="eager">
    <span class="caption">
      <strong>${String(index + 1).padStart(2, '0')}. ${title}</strong>
      <span>${caption}</span><span>${category}</span>
    </span>
  </button>
`).join('');

function setTheme(value) {
  root.dataset.theme = value;
  localStorage.setItem('fpp-theme', value);
  themeButton.setAttribute('aria-label', value === 'dark' ? 'Use light theme' : 'Use dark theme');
}

setTheme(localStorage.getItem('fpp-theme') ||
  (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'));
themeButton.addEventListener('click', () => {
  setTheme(root.dataset.theme === 'dark' ? 'light' : 'dark');
});

function closeMenu() {
  navigation.classList.remove('open');
  menuButton.classList.remove('is-open');
  menuButton.setAttribute('aria-expanded', 'false');
  menuButton.setAttribute('aria-label', 'Open navigation');
}

menuButton.addEventListener('click', () => {
  const open = navigation.classList.toggle('open');
  menuButton.classList.toggle('is-open', open);
  menuButton.setAttribute('aria-expanded', String(open));
  menuButton.setAttribute('aria-label', open ? 'Close navigation' : 'Open navigation');
});
navigation.querySelectorAll('a').forEach(link => link.addEventListener('click', closeMenu));
document.addEventListener('click', event => {
  if (!navigation.contains(event.target) && !menuButton.contains(event.target)) closeMenu();
});

topButton.addEventListener('click', () => scrollTo({top: 0, behavior: 'smooth'}));
const sections = [...document.querySelectorAll('main section[id]')];
const navLinks = [...navigation.querySelectorAll('a[href^="#"]')];

function updateNavigation() {
  let current = sections[0];
  for (const section of sections) {
    if (section.getBoundingClientRect().top <= 155) current = section;
  }
  if (innerHeight + scrollY >= document.documentElement.scrollHeight - 8) {
    current = sections[sections.length - 1];
  }
  for (const link of navLinks) {
    const active = link.hash === '#' + current.id;
    link.classList.toggle('active', active);
    if (active) link.setAttribute('aria-current', 'location');
    else link.removeAttribute('aria-current');
  }
  topButton.classList.toggle('show', scrollY > 520);
}

addEventListener('scroll', updateNavigation, {passive: true});
addEventListener('resize', updateNavigation);
updateNavigation();

const search = document.querySelector('#figure-search');
const chips = [...document.querySelectorAll('.chip')];
const emptyMessage = document.querySelector('#no-results');
let filter = 'all';

function filterFigures() {
  const term = search.value.toLowerCase().trim();
  let found = 0;
  gallery.querySelectorAll('.figure').forEach(item => {
    const matches = (filter === 'all' || item.dataset.category === filter) &&
      item.textContent.toLowerCase().includes(term);
    item.hidden = !matches;
    if (matches) found++;
  });
  emptyMessage.classList.toggle('show', found === 0);
}

search.addEventListener('input', filterFigures);
chips.forEach(chip => chip.addEventListener('click', () => {
  filter = chip.dataset.filter;
  chips.forEach(item => item.setAttribute('aria-pressed', String(item === chip)));
  filterFigures();
}));

// Native horizontal scrolling remains available; this slider makes it obvious.
document.querySelectorAll('.table-wrap,.code-wrap').forEach((area, index) => {
  const control = document.createElement('div');
  control.className = 'scroll-control';
  const label = document.createElement('label');
  label.htmlFor = `scroll-range-${index}`;
  label.textContent = area.closest('#run') ? 'Slide to see the full command' : 'Slide to see all columns';
  const input = document.createElement('input');
  input.type = 'range';
  input.id = label.htmlFor;
  input.min = '0';
  input.max = '1000';
  input.value = '0';
  input.setAttribute('aria-label', `Horizontal position for ${
    area.closest('section')?.querySelector('h2')?.textContent || 'wide content'
  }`);
  control.append(label, input);
  area.insertAdjacentElement('afterend', control);

  function syncSlider() {
    const max = area.scrollWidth - area.clientWidth;
    control.hidden = max <= 1;
    input.value = max > 0 ? String(Math.round(area.scrollLeft / max * 1000)) : '0';
  }

  input.addEventListener('input', () => {
    area.scrollLeft = (area.scrollWidth - area.clientWidth) * Number(input.value) / 1000;
  });
  area.addEventListener('scroll', syncSlider, {passive: true});
  addEventListener('resize', syncSlider);
  syncSlider();
});

// Copy exactly the commands shown, including their line breaks.
document.querySelectorAll('#run .copy-command').forEach(button => {
  const label = button.querySelector('span');
  const originalLabel = button.getAttribute('aria-label');
  let resetTimer;
  label.setAttribute('aria-live', 'polite');

  button.addEventListener('click', async () => {
    const commands = button.closest('.command-group').querySelector('pre').textContent.trim();
    let copied = false;
    try {
      if (navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(commands);
        copied = true;
      }
    } catch (_) {
      // Local file pages can deny the modern Clipboard API; try the selection fallback.
    }
    if (!copied) {
      const field = document.createElement('textarea');
      field.value = commands;
      field.style.cssText = 'position:fixed;left:-9999px;top:0';
      document.body.append(field);
      field.select();
      try { copied = document.execCommand('copy'); } catch (_) { copied = false; }
      field.remove();
    }
    label.textContent = copied ? 'Copied' : 'Copy failed';
    button.setAttribute('aria-label', copied ? 'Commands copied' : 'Copy failed');
    clearTimeout(resetTimer);
    resetTimer = setTimeout(() => {
      label.textContent = 'Copy';
      button.setAttribute('aria-label', originalLabel);
    }, 2000);
  });
});

const modal = document.querySelector('#modal');
const modalImage = document.querySelector('#modal-image');
const modalTitle = document.querySelector('#modal-title');
const stage = document.querySelector('.modal-stage');
const zoomButton = document.querySelector('#zoom-modal');
const closeButton = document.querySelector('#close-modal');
let activeFigure = 0;
let zoomed = false;
let returnFocus = null;
let startX = 0;
let startY = 0;
let initialScrollLeft = 0;
let initialScrollTop = 0;

function setZoom(value) {
  zoomed = value;
  modalImage.classList.toggle('zoom', value);
  zoomButton.setAttribute('aria-pressed', String(value));
  zoomButton.setAttribute('aria-label', value ? 'Fit figure' : 'Zoom figure');
  if (value) {
    requestAnimationFrame(() => {
      stage.scrollLeft = (stage.scrollWidth - stage.clientWidth) / 2;
      stage.scrollTop = (stage.scrollHeight - stage.clientHeight) / 2;
    });
  } else {
    stage.scrollTo(0, 0);
  }
}

function showFigure(index, trigger = null) {
  if (trigger) returnFocus = trigger;
  activeFigure = (index + figures.length) % figures.length;
  const [file, title] = figures[activeFigure];
  modalImage.src = `assets/figures/full/${file}.png`;
  modalImage.alt = `Figure ${activeFigure + 1}: ${title}`;
  modalTitle.textContent = `${String(activeFigure + 1).padStart(2, '0')}. ${title}`;
  modal.classList.add('open');
  document.body.style.overflow = 'hidden';
  setZoom(false);
  closeButton.focus();
}

function closeFigure() {
  modal.classList.remove('open');
  document.body.style.overflow = '';
  setZoom(false);
  if (returnFocus?.isConnected) returnFocus.focus();
}

gallery.addEventListener('click', event => {
  const figure = event.target.closest('.figure');
  if (figure) showFigure(Number(figure.dataset.index), figure);
});
closeButton.addEventListener('click', closeFigure);
document.querySelector('#previous-modal').addEventListener('click', () => showFigure(activeFigure - 1));
document.querySelector('#next-modal').addEventListener('click', () => showFigure(activeFigure + 1));
zoomButton.addEventListener('click', () => setZoom(!zoomed));
modalImage.addEventListener('dblclick', () => setZoom(!zoomed));
modal.addEventListener('click', event => {
  if (event.target === modal) closeFigure();
});

document.addEventListener('keydown', event => {
  if (event.key === 'Escape') closeMenu();
  if (!modal.classList.contains('open')) return;
  if (event.key === 'Escape') {
    closeFigure();
  } else if (event.key === 'ArrowLeft') {
    showFigure(activeFigure - 1);
  } else if (event.key === 'ArrowRight') {
    showFigure(activeFigure + 1);
  } else if (event.key === '+' || event.key === '=') {
    setZoom(true);
  } else if (event.key === 'Tab') {
    const controls = [...modal.querySelectorAll('button')];
    const first = controls[0];
    const last = controls[controls.length - 1];
    if (event.shiftKey && document.activeElement === first) {
      last.focus();
      event.preventDefault();
    } else if (!event.shiftKey && document.activeElement === last) {
      first.focus();
      event.preventDefault();
    }
  }
});

// Drag a zoomed image in both axes; swipe an unzoomed image to change figures.
stage.addEventListener('pointerdown', event => {
  if (!zoomed) return;
  startX = event.clientX;
  startY = event.clientY;
  initialScrollLeft = stage.scrollLeft;
  initialScrollTop = stage.scrollTop;
  stage.setPointerCapture(event.pointerId);
});
stage.addEventListener('pointermove', event => {
  if (!zoomed || !stage.hasPointerCapture(event.pointerId)) return;
  stage.scrollLeft = initialScrollLeft - (event.clientX - startX);
  stage.scrollTop = initialScrollTop - (event.clientY - startY);
});
let touchX = 0;
stage.addEventListener('touchstart', event => {
  touchX = event.changedTouches[0].clientX;
}, {passive: true});
stage.addEventListener('touchend', event => {
  if (zoomed) return;
  const dx = event.changedTouches[0].clientX - touchX;
  if (Math.abs(dx) > 55) showFigure(activeFigure + (dx < 0 ? 1 : -1));
}, {passive: true});
