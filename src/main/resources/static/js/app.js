/* Same-origin UI: cookies identify the session; CSRF tokens stay in memory, never browser storage. */
'use strict';
const $ = (id) => document.getElementById(id);
const state = { user: null, csrf: null, categories: [], subcategories: [], selected: null,
  page: 0, size: 10, filters: {}, result: null, request: 0, epoch: 0,
  editingExpense: null, editingCategory: null, editingSubcategory: null, deletion: null };
const amountFormat = new Intl.NumberFormat(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
let toastTimer;

function text(tag, value, className) {
  const node = document.createElement(tag);
  node.textContent = value;
  if (className) node.className = className;
  return node;
}
function errorAt(id, message = '') { $(id).textContent = message; $(id).hidden = !message; }
function toast(message) {
  clearTimeout(toastTimer);
  $('toast').textContent = message;
  $('toast').hidden = false;
  toastTimer = setTimeout(() => { $('toast').hidden = true; }, 4500);
}
function localDate() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
}
function dateLabel(value) {
  // A LocalDate has no timezone. Construct at local noon to avoid shifting it to the previous day.
  return new Date(`${value}T12:00:00`).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
}
async function refreshCsrf() {
  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
  if (!response.ok) throw new Error('Could not start a secure session. Please refresh the page.');
  state.csrf = await response.json();
}
async function api(path, { method = 'GET', body } = {}) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (!['GET', 'HEAD'].includes(method)) {
    if (!state.csrf) await refreshCsrf();
    headers[state.csrf.headerName] = state.csrf.token;
  }
  let response;
  try {
    response = await fetch(path, { method, headers, credentials: 'same-origin', cache: 'no-store',
      ...(body !== undefined ? { body: JSON.stringify(body) } : {}) });
  } catch {
    throw new Error('Could not reach the server. Check your connection and try again.');
  }
  let payload = null;
  if (response.status !== 204) {
    try { payload = await response.json(); } catch { /* A non-JSON server error still gets a useful fallback. */ }
  }
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith('/api/auth/')) {
      const expired = Boolean(state.user);
      showAuth();
      if (expired) errorAt('auth-error', 'Your session has ended. Please sign in again.');
      throw new Error('Your session has ended. Please sign in again.');
    }
    if (response.status === 403) {
      // Refresh the token, but do not silently replay writes. Let the user decide to retry.
      await refreshCsrf();
      throw new Error('The security token expired or access was denied. Please try again.');
    }
    const fields = payload?.errors ? Object.values(payload.errors).join('\n') : '';
    throw new Error(fields || payload?.detail || `The request could not be completed (${response.status}).`);
  }
  return payload;
}
async function submit(form, errorId, action) {
  if (form.dataset.busy === 'true') return;
  errorAt(errorId);
  form.dataset.busy = 'true';
  const controls = [...form.querySelectorAll('button')];
  const disabled = controls.map((button) => button.disabled);
  controls.forEach((button) => { button.disabled = true; });
  try { await action(); } catch (error) {
    errorAt(errorId, error.message);
    if ((form.closest('dialog') && !form.closest('dialog').open) || (errorId === 'auth-error' && $('auth').hidden)) toast(error.message);
  }
  finally {
    form.dataset.busy = 'false';
    controls.forEach((button, i) => { button.disabled = disabled[i]; });
  }
}
function authMode(register) {
  $('login-form').hidden = register;
  $('register-form').hidden = !register;
  $('show-login').classList.toggle('active', !register);
  $('show-register').classList.toggle('active', register);
  $('show-login').setAttribute('aria-pressed', String(!register));
  $('show-register').setAttribute('aria-pressed', String(register));
  $('auth-heading').textContent = register ? 'A fresh start.' : 'Welcome back.';
  $('auth-description').textContent = register ? 'Start with a few editable categories, then make them your own.' : 'Sign in to pick up where you left off.';
  errorAt('auth-error');
}
function showAuth() {
  // Clear private UI data as well as hiding it when a session expires or the user logs out.
  state.epoch++;
  state.request++;
  Object.assign(state, { user: null, categories: [], subcategories: [], selected: null,
    result: null, csrf: null, filters: {}, page: 0, size: 10, editingExpense: null, editingCategory: null,
    editingSubcategory: null, deletion: null });
  document.querySelectorAll('dialog[open]').forEach((dialog) => dialog.close());
  document.querySelectorAll('form').forEach((form) => form.reset());
  ['expense-rows', 'category-list', 'subcategory-list', 'user-name', 'user-email', 'avatar'].forEach((id) => $(id).replaceChildren());
  categoryOptions($('filter-category'), 'All categories', '');
  categoryOptions($('expense-category'), 'Select a category', '');
  categoryOptions($('subcategory-parent'), 'Select a category', '');
  $('expense-subcategory').replaceChildren(new Option('No subcategory', ''));
  $('subcategory-heading').textContent = 'Subcategories';
  $('delete-copy').textContent = '';
  $('sort').value = 'date,desc';
  $('page-size').value = '10';
  ['stat-count', 'stat-amount', 'stat-categories', 'list-count', 'page-description', 'page-number'].forEach((id) => { $(id).textContent = '—'; });
  $('boot').hidden = true;
  $('workspace').hidden = true;
  $('auth').hidden = false;
  authMode(false);
}
async function showWorkspace(user) {
  state.epoch++;
  state.user = user;
  $('user-name').textContent = user.name;
  $('user-email').textContent = user.email;
  $('avatar').textContent = user.name.slice(0, 1).toUpperCase();
  $('auth').hidden = true;
  $('boot').hidden = true;
  $('workspace').hidden = false;
  switchView('expenses');
  try {
    await refreshReferences();
    await loadExpenses();
  } catch (error) {
    if (state.user) errorAt('list-error', `${error.message} Use Refresh to try again.`);
    else errorAt('auth-error', error.message);
  }
}
function switchView(view) {
  ['expenses', 'categories'].forEach((name) => {
    const active = name === view;
    $(`${name}-view`).hidden = !active;
    $(`nav-${name}`).classList.toggle('active', active);
    if (active) $(`nav-${name}`).setAttribute('aria-current', 'page');
    else $(`nav-${name}`).removeAttribute('aria-current');
  });
  $('breadcrumb').textContent = view === 'expenses' ? 'Expenses' : 'Categories';
}
function categoryOptions(select, placeholder, selected = select.value) {
  select.replaceChildren(new Option(placeholder, ''));
  state.categories.forEach((category) => select.add(new Option(category.name, category.id)));
  select.value = selected;
}
async function refreshReferences() {
  const epoch = state.epoch;
  const [categories, subcategories] = await Promise.all([api('/api/categories'), api('/api/subcategories')]);
  if (epoch !== state.epoch) return;
  state.categories = categories;
  state.subcategories = subcategories;
  if (!categories.some((category) => category.id === state.selected)) state.selected = categories[0]?.id ?? null;
  categoryOptions($('filter-category'), 'All categories');
  if (state.filters.categoryId && !categories.some((category) => String(category.id) === state.filters.categoryId)) {
    delete state.filters.categoryId;
    $('filter-category').value = '';
  }
  $('stat-categories').textContent = categories.length;
  renderCategories();
}
function actionButton(label, action, deleteStyle = false) {
  const button = text('button', label, `icon-button${deleteStyle ? ' delete-button' : ''}`);
  button.type = 'button';
  button.addEventListener('click', action);
  return button;
}
function renderCategories() {
  $('category-count').textContent = state.categories.length;
  const list = $('category-list');
  list.replaceChildren();
  if (!state.categories.length) list.append(text('p', 'No categories yet. Add one to organize your first expense.', 'small-empty'));
  state.categories.forEach((category) => {
    const row = text('div', '', `category-row${category.id === state.selected ? ' selected' : ''}`);
    const select = text('button', category.name, 'category-select');
    select.type = 'button';
    select.setAttribute('aria-pressed', String(category.id === state.selected));
    const count = state.subcategories.filter((sub) => sub.categoryId === category.id).length;
    select.append(text('small', `${count} subcategor${count === 1 ? 'y' : 'ies'}`));
    select.addEventListener('click', () => { state.selected = category.id; renderCategories(); });
    const actions = text('div', '', 'row-actions');
    actions.append(actionButton('Edit', () => openCategory(category)), actionButton('Delete', () => confirmDelete('category', category), true));
    row.append(select, actions);
    list.append(row);
  });
  const category = state.categories.find((item) => item.id === state.selected);
  $('subcategory-heading').textContent = category ? `Inside ${category.name}` : 'Subcategories';
  $('subcategory-description').textContent = category ? 'Optional detail for your expenses.' : 'Select a category to get started.';
  $('add-subcategory').disabled = !category;
  const subList = $('subcategory-list');
  subList.replaceChildren();
  const subs = state.subcategories.filter((sub) => sub.categoryId === state.selected);
  if (!subs.length) subList.append(text('p', category ? 'No subcategories here yet. Add one when you need more detail.' : 'Your subcategories will appear here.', 'small-empty'));
  subs.forEach((sub) => {
    const row = text('div', '', 'subcategory-row');
    const actions = text('div', '', 'row-actions');
    actions.append(actionButton('Edit', () => openSubcategory(sub)), actionButton('Delete', () => confirmDelete('subcategory', sub), true));
    row.append(text('span', sub.subCategoryName), actions);
    subList.append(row);
  });
}
async function loadExpenses() {
  const request = ++state.request;
  errorAt('list-error');
  $('list-loading').hidden = false;
  $('expense-table').hidden = true;
  $('expense-empty').hidden = true;
  $('prev-page').disabled = true;
  $('next-page').disabled = true;
  const params = new URLSearchParams({ ...state.filters, page: state.page, size: state.size, sort: $('sort').value });
  try {
    const result = await api(`/api/expenses?${params}`);
    if (request !== state.request) return;
    // After deleting the last item on a page, move back to the last available page.
    if (state.page > 0 && state.page >= result.totalPages) {
      state.page = Math.max(0, result.totalPages - 1);
      return await loadExpenses();
    }
    state.result = result;
    renderExpenses();
  } catch (error) {
    if (request !== state.request) return;
    errorAt('list-error', error.message);
    state.result = null;
    $('stat-count').textContent = '—';
    $('stat-amount').textContent = '—';
    $('page-description').textContent = 'Could not load expenses. Apply filters to retry.';
  } finally {
    if (request === state.request) $('list-loading').hidden = true;
  }
}
function renderExpenses() {
  const result = state.result;
  $('stat-count').textContent = result.totalElements;
  $('list-count').textContent = result.totalElements;
  // Sum decimal amounts as cents so a UI total does not accumulate floating-point rounding errors.
  const cents = result.content.reduce((total, expense) => total + Math.round(Number(expense.amount) * 100), 0);
  $('stat-amount').textContent = amountFormat.format(cents / 100);
  const rows = $('expense-rows');
  rows.replaceChildren();
  result.content.forEach((expense) => {
    const row = document.createElement('tr');
    const description = document.createElement('td');
    const wrapper = text('div', '', 'description-cell');
    const descriptionLabel = expense.description || 'Untitled expense';
    wrapper.append(text('span', '↗', 'expense-glyph'), text('span', descriptionLabel, 'description-text'));
    description.title = descriptionLabel;
    description.append(wrapper);
    const category = document.createElement('td');
    category.append(text('span', expense.categoryName, 'category-text'));
    if (expense.subCategoryName) category.append(text('span', expense.subCategoryName, 'subcategory-text'));
    const payment = document.createElement('td');
    payment.append(text('span', expense.paymentType.toLowerCase(), 'payment-tag'));
    const actions = document.createElement('td');
    const actionRow = text('div', '', 'row-actions');
    actionRow.append(actionButton('Edit', () => openExpense(expense)), actionButton('Delete', () => confirmDelete('expense', expense), true));
    actions.append(actionRow);
    row.append(description, text('td', dateLabel(expense.date)), category, payment,
      text('td', amountFormat.format(Number(expense.amount)), 'amount-col'), actions);
    rows.append(row);
  });
  const empty = result.content.length === 0;
  $('expense-table').hidden = empty;
  $('expense-empty').hidden = !empty;
  const filtered = Object.keys(state.filters).length > 0;
  $('empty-title').textContent = filtered ? 'Nothing matches just yet.' : 'A fresh start.';
  $('empty-copy').textContent = filtered ? 'Try a wider date range or reset your filters.' : 'Add your first expense to start seeing the bigger picture.';
  $('empty-add').hidden = filtered;
  const start = result.totalElements ? result.page * result.size + 1 : 0;
  const end = Math.min((result.page + 1) * result.size, result.totalElements);
  $('page-description').textContent = `Showing ${start}–${end} of ${result.totalElements} expenses`;
  $('page-number').textContent = `Page ${result.page + 1} of ${Math.max(1, result.totalPages)}`;
  $('prev-page').disabled = result.page === 0;
  $('next-page').disabled = result.page + 1 >= result.totalPages;
}
function openExpense(expense = null) {
  if (!state.categories.length) {
    switchView('categories');
    openCategory();
    toast('Create a category first, then add your expense.');
    return;
  }
  state.editingExpense = expense?.id ?? null;
  const form = $('expense-form');
  form.reset();
  errorAt('expense-error');
  $('expense-dialog-title').textContent = expense ? 'Edit expense' : 'Add expense';
  categoryOptions($('expense-category'), 'Select a category', String(expense?.categoryId ?? ''));
  form.elements.date.value = expense?.date ?? localDate();
  form.elements.amount.value = expense?.amount ?? '';
  form.elements.description.value = expense?.description ?? '';
  form.elements.paymentType.value = expense?.paymentType ?? 'CASH';
  populateSubcategories(expense?.subCategoryId);
  $('expense-dialog').showModal();
}
function populateSubcategories(selected = null) {
  const categoryId = Number($('expense-category').value);
  const select = $('expense-subcategory');
  select.replaceChildren(new Option('No subcategory', ''));
  state.subcategories.filter((sub) => sub.categoryId === categoryId)
    .forEach((sub) => select.add(new Option(sub.subCategoryName, sub.subCategoryId)));
  select.value = selected ? String(selected) : '';
  select.disabled = !categoryId;
}
function openCategory(category = null) {
  state.editingCategory = category?.id ?? null;
  $('category-form').reset();
  errorAt('category-error');
  $('category-dialog-title').textContent = category ? 'Edit category' : 'Add category';
  $('category-form').elements.name.value = category?.name ?? '';
  $('category-dialog').showModal();
}
function openSubcategory(subcategory = null) {
  state.editingSubcategory = subcategory?.subCategoryId ?? null;
  $('subcategory-form').reset();
  errorAt('subcategory-error');
  $('subcategory-dialog-title').textContent = subcategory ? 'Edit subcategory' : 'Add subcategory';
  categoryOptions($('subcategory-parent'), 'Select a category', String(subcategory?.categoryId ?? state.selected ?? ''));
  $('subcategory-form').elements.subCategoryName.value = subcategory?.subCategoryName ?? '';
  $('subcategory-dialog').showModal();
}
function confirmDelete(type, item) {
  const name = type === 'expense' ? (item.description || 'this expense') : type === 'category' ? item.name : item.subCategoryName;
  const id = type === 'subcategory' ? item.subCategoryId : item.id;
  const path = type === 'category' ? 'categories' : type === 'subcategory' ? 'subcategories' : 'expenses';
  state.deletion = { type, id, path };
  $('delete-dialog-title').textContent = `Delete ${type}?`;
  $('delete-copy').textContent = `“${name}” will be permanently removed. This cannot be undone.`;
  errorAt('delete-error');
  $('delete-dialog').showModal();
}

$('show-login').addEventListener('click', () => authMode(false));
$('show-register').addEventListener('click', () => authMode(true));
$('login-form').addEventListener('submit', (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  submit(form, 'auth-error', async () => {
    const user = await api('/api/auth/login', { method: 'POST', body: Object.fromEntries(new FormData(form)) });
    form.reset();
    $('register-form').reset();
    await refreshCsrf(); // Authentication invalidates the pre-login token.
    await showWorkspace(user);
  });
});
$('register-form').addEventListener('submit', (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  submit(form, 'auth-error', async () => {
    const body = Object.fromEntries(new FormData(form));
    if (new TextEncoder().encode(body.password).length > 72) throw new Error('Password must not exceed 72 UTF-8 bytes.');
    await api('/api/auth/register', { method: 'POST', body });
    form.reset();
    authMode(false);
    $('login-form').elements.email.value = body.email;
    $('login-form').elements.password.focus();
    toast('Account created with starter categories. Sign in to get started.');
  });
});
$('logout').addEventListener('click', async () => {
  $('logout').disabled = true;
  try {
    await api('/api/auth/logout', { method: 'POST' });
    showAuth();
    await refreshCsrf();
    toast('You have signed out.');
  } catch (error) { toast(error.message); }
  finally { $('logout').disabled = false; }
});
$('refresh-data').addEventListener('click', async () => {
  $('refresh-data').disabled = true;
  try { await refreshReferences(); await loadExpenses(); }
  catch (error) { toast(error.message); }
  finally { $('refresh-data').disabled = false; }
});
$('nav-expenses').addEventListener('click', () => switchView('expenses'));
$('nav-categories').addEventListener('click', () => switchView('categories'));
$('manage-categories').addEventListener('click', () => switchView('categories'));
$('add-expense').addEventListener('click', () => openExpense());
$('empty-add').addEventListener('click', () => openExpense());
$('add-category').addEventListener('click', () => openCategory());
$('add-subcategory').addEventListener('click', () => openSubcategory());
$('expense-category').addEventListener('change', () => populateSubcategories());
$('filters').addEventListener('submit', (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  if (form.elements.from.value && form.elements.to.value && form.elements.from.value > form.elements.to.value) {
    errorAt('list-error', 'The start date must be on or before the end date.');
    return;
  }
  state.filters = Object.fromEntries([...new FormData(form)].filter(([, value]) => value.trim()));
  state.page = 0;
  loadExpenses();
});
$('filters').addEventListener('reset', () => {
  state.filters = {};
  state.page = 0;
  // Clearing forms on logout also fires reset; never fetch private data from the sign-in screen.
  if (state.user) loadExpenses();
});
$('sort').addEventListener('change', () => { state.page = 0; loadExpenses(); });
$('page-size').addEventListener('change', () => { state.size = Number($('page-size').value); state.page = 0; loadExpenses(); });
$('prev-page').addEventListener('click', () => { if (state.page > 0) { state.page--; loadExpenses(); } });
$('next-page').addEventListener('click', () => { if (state.result && state.page + 1 < state.result.totalPages) { state.page++; loadExpenses(); } });
$('expense-form').addEventListener('submit', (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  submit(form, 'expense-error', async () => {
    const fields = Object.fromEntries(new FormData(form));
    const body = { ...fields, categoryId: Number(fields.categoryId), subCategoryId: fields.subCategoryId ? Number(fields.subCategoryId) : null };
    if (state.editingExpense) body.id = state.editingExpense;
    await api('/api/expenses', { method: state.editingExpense ? 'PUT' : 'POST', body });
    $('expense-dialog').close();
    toast(state.editingExpense ? 'Expense updated.' : 'Expense added.');
    await loadExpenses();
  });
});
$('category-form').addEventListener('submit', (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  submit(form, 'category-error', async () => {
    const name = form.elements.name.value.trim();
    if (!name) throw new Error('Enter a category name.');
    const path = `/api/categories${state.editingCategory ? `/${state.editingCategory}` : ''}?${new URLSearchParams({ name })}`;
    const category = await api(path, { method: state.editingCategory ? 'PUT' : 'POST' });
    state.selected = category.id;
    $('category-dialog').close();
    await refreshReferences();
    await loadExpenses();
    toast('Category saved.');
  });
});
$('subcategory-form').addEventListener('submit', (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  submit(form, 'subcategory-error', async () => {
    const fields = Object.fromEntries(new FormData(form));
    if (!fields.subCategoryName.trim()) throw new Error('Enter a subcategory name.');
    await api(`/api/subcategories${state.editingSubcategory ? `/${state.editingSubcategory}` : ''}`, {
      method: state.editingSubcategory ? 'PUT' : 'POST',
      body: { subCategoryName: fields.subCategoryName.trim(), categoryId: Number(fields.categoryId) }
    });
    state.selected = Number(fields.categoryId);
    $('subcategory-dialog').close();
    await refreshReferences();
    await loadExpenses();
    toast('Subcategory saved.');
  });
});
$('delete-form').addEventListener('submit', (event) => {
  event.preventDefault();
  submit(event.currentTarget, 'delete-error', async () => {
    const deletion = state.deletion;
    await api(`/api/${deletion.path}/${deletion.id}`, { method: 'DELETE' });
    $('delete-dialog').close();
    if (deletion.type !== 'expense') await refreshReferences();
    await loadExpenses();
    toast(`${deletion.type[0].toUpperCase()}${deletion.type.slice(1)} deleted.`);
  });
});
document.querySelectorAll('.close-dialog').forEach((button) => button.addEventListener('click', () => button.closest('dialog').close()));
document.querySelectorAll('dialog').forEach((dialog) => dialog.addEventListener('cancel', (event) => {
  if (dialog.querySelector('form').dataset.busy === 'true') event.preventDefault();
}));
$('today').textContent = new Date().toLocaleDateString(undefined, { weekday: 'short', day: 'numeric', month: 'long', year: 'numeric' });
(async function initialize() {
  try {
    await refreshCsrf();
    const user = await api('/api/users/me');
    await showWorkspace(user);
  } catch (error) {
    if (!state.user) {
      showAuth();
      if (!error.message.startsWith('Your session has ended')) errorAt('auth-error', error.message);
    } else { toast(error.message); }
  }
})();
