// A small plain-JavaScript client for the candidates API.
// The page is served by the same application as the API, so the API is called with relative URLs.

const PER_PAGE = 10;
let page = 1;

const el = (id) => document.getElementById(id);

// ---- Talking to the API

// Returns the parsed body, or null when the API answers 204 (nothing found).
// Throws an Error with a readable message when the API reports an error.
async function api(path) {
  const response = await fetch(path);
  if (response.status === 204) {
    return null;
  }
  const body = await response.json();
  if (!response.ok) {
    throw new Error(describeError(body));
  }
  return body;
}

function describeError(error) {
  const details = error.details || {};
  const parts = [error.message];
  if (details.api_name) parts.push('field: ' + details.api_name);
  if (details.path) parts.push('at: ' + details.path);
  if (details.expected) parts.push('expected: ' + details.expected);
  if (details.reason) parts.push(details.reason);
  return parts.join(' | ');
}

// ---- Skills dropdown: read every page of the system skill list

async function loadSkills() {
  const select = el('skills');
  for (let p = 1; ; p++) {
    const body = await api('skills?per_page=50&page=' + p);
    if (!body) break;
    for (const skill of body.skills) {
      const option = document.createElement('option');
      option.value = skill.id;
      option.textContent = skill.name;
      select.appendChild(option);
    }
    if (!body.info.more_records) break;
  }
}

// ---- Building the filter from the form

function condition(apiName, comparator, value) {
  return { field: { api_name: apiName }, comparator: comparator, value: value };
}

// Returns the "filters" JSON for the API, or null when no filter is set.
function buildFilters() {
  const conditions = [];

  const skillIds = Array.from(el('skills').selectedOptions).map((o) => Number(o.value));
  if (skillIds.length > 0) conditions.push(condition('skills', 'in', skillIds));

  const city = el('city').value.trim();
  if (city) conditions.push(condition('city', 'starts_with', city));

  const status = el('status').value;
  if (status) conditions.push(condition('status', 'equal', status));

  // The form takes years; the API stores experience in months.
  const min = el('expMin').value;
  if (min !== '') conditions.push(condition('total_experience_months', 'greater_equal', Number(min) * 12));
  const max = el('expMax').value;
  if (max !== '') conditions.push(condition('total_experience_months', 'less_equal', Number(max) * 12));

  if (conditions.length === 0) return null;
  // One condition is sent as it is; several are joined in an "and" group.
  const criteria = conditions.length === 1 ? conditions[0] : { group: conditions, group_operator: 'and' };
  return JSON.stringify({ criteria: criteria });
}

// ---- Loading and showing a page of candidates

async function loadCandidates() {
  const params = new URLSearchParams({ page: page, per_page: PER_PAGE });
  const filters = buildFilters();
  if (filters) params.set('filters', filters);

  // With a search word the search endpoint is used; otherwise the list endpoint.
  const word = el('word').value.trim();
  let path = 'candidates';
  if (word) {
    path = 'candidates/search';
    params.set('word', word);
  }

  showMessage('Loading...');
  try {
    const body = await api(path + '?' + params.toString());
    const candidates = body ? body.candidates : [];
    showRows(candidates);
    showMessage(candidates.length === 0 ? 'No candidates found.' : '');
    el('next').disabled = !(body && body.info.more_records);
  } catch (error) {
    showRows([]);
    showMessage(error.message, true);
    el('next').disabled = true;
  }
  el('prev').disabled = page === 1;
  el('pageLabel').textContent = 'Page ' + page;
}

// Rows are built with textContent, never innerHTML, so candidate data cannot inject markup.
function showRows(candidates) {
  const tbody = el('rows');
  tbody.replaceChildren();
  for (const c of candidates) {
    const row = document.createElement('tr');
    addCell(row, [c.first_name, c.last_name].filter(Boolean).join(' '));
    addCell(row, c.email);
    addCell(row, [c.current_title, c.current_company].filter(Boolean).join(' at '));
    addCell(row, [c.city, c.country].filter(Boolean).join(', '));

    const skillsCell = document.createElement('td');
    for (const skill of c.skills) {
      const tag = document.createElement('span');
      tag.className = 'skill';
      tag.textContent = skill.name;
      skillsCell.appendChild(tag);
    }
    row.appendChild(skillsCell);

    addCell(row, formatExperience(c.total_experience_months));
    addCell(row, c.status);
    addCell(row, c.modified_time.replace('T', ' ').substring(0, 16));
    tbody.appendChild(row);
  }
}

function addCell(row, text) {
  const cell = document.createElement('td');
  cell.textContent = text || '';
  row.appendChild(cell);
}

function formatExperience(months) {
  if (months === null || months === undefined) return '';
  const years = Math.floor(months / 12);
  const rest = months % 12;
  return years + 'y' + (rest ? ' ' + rest + 'm' : '');
}

function showMessage(text, isError) {
  const message = el('message');
  message.textContent = text;
  message.className = isError ? 'error' : '';
}

// ---- Events

el('controls').addEventListener('submit', (event) => {
  event.preventDefault();
  page = 1;
  loadCandidates();
});

el('clear').addEventListener('click', () => {
  el('controls').reset();
  page = 1;
  loadCandidates();
});

el('prev').addEventListener('click', () => {
  page -= 1;
  loadCandidates();
});

el('next').addEventListener('click', () => {
  page += 1;
  loadCandidates();
});

loadSkills()
  .catch((error) => showMessage('Could not load skills: ' + error.message, true))
  .then(loadCandidates);
