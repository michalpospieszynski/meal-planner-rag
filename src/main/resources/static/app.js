// Strona nie używa bibliotek. Teksty wstawiamy tylko przez textContent, więc przepis nie wstrzyknie kodu.

const MEALS = {BREAKFAST: 'Śniadanie', LUNCH: 'Obiad', SNACK: 'Przekąska', DINNER: 'Kolacja'};
const DIETS = {'': 'Bez diety', VEGETARIAN: 'Wegetariańska', VEGAN: 'Wegańska'};
const MICRONUTRIENTS = {
  CALCIUM: 'wapń', IRON: 'żelazo', MAGNESIUM: 'magnez', POTASSIUM: 'potas', VITAMIN_C: 'witamina C', FOLATE: 'foliany',
  VITAMIN_B12: 'witamina B12', VITAMIN_D: 'witamina D',
};
const STORES = {LIDL: 'Lidl', BIEDRONKA: 'Biedronka'};
const UNITS = {GRAM: 'g', MILLILITRE: 'ml', PIECE: 'szt.'};
const GROUPS = {
  MEAT: 'mięso', FISH: 'ryby', SEAFOOD: 'owoce morza', DAIRY: 'nabiał', CHEESE: 'sery', EGGS: 'jajka', HONEY: 'miód',
};
const ALLERGENS = {
  GLUTEN: 'gluten', MILK: 'mleko', EGGS: 'jaja', NUTS: 'orzechy', PEANUTS: 'orzeszki ziemne', SOYBEANS: 'soja',
  FISH: 'ryby', CRUSTACEANS: 'skorupiaki', MOLLUSCS: 'mięczaki', CELERY: 'seler', MUSTARD: 'gorczyca',
  SESAME: 'sezam', SULPHITES: 'siarczyny', LUPIN: 'łubin',
};

/** Problemy, które mogą się zdarzyć przy każdym żądaniu. */
const COMMON_PROBLEMS = {
  502: 'Serwer chwilowo nie odpowiada (kod 502). Spróbuj ponownie za minutę.',
  503: 'Część serwera chwilowo nie działa (kod 503). Spróbuj ponownie za minutę.',
  504: 'Serwer nie odpowiedział na czas (kod 504). Spróbuj ponownie za minutę.',
  401: 'Sesja wygasła. Odśwież stronę i zaloguj się ponownie.',
  429: 'Dzisiejszy limit zapytań do AI jest wykorzystany. Odnowi się o północy.',
  403: 'Brak dostępu. Odśwież stronę, żeby sprawdzić stan konta.',
};

const EXAMPLES = [
  'Szybkie obiady na 3 dni dla dwóch osób',
  'Wegetariański plan na tydzień dla jednej osoby',
  'Kolacje bez laktozy na 4 dni dla rodziny z dwójką dzieci',
];

const STEPS = ['start', 'sprawdz', 'plan'];
const VIEWS = [...STEPS, 'przepis', 'szkic', 'ulubione', 'ulubiony', 'preferencje', 'konta', 'zuzycie'];

const askForm = document.querySelector('#ask');
const askText = document.querySelector('#text');
const live = document.querySelector('#live');

/** Zalogowana osoba z dostępem. Bez niej widać tylko ekran logowania. */
let user = null;

/** Tworzy element. Dzieci to elementy albo teksty, a puste są pomijane. */
function el(tag, properties = {}, ...children) {
  const element = Object.assign(document.createElement(tag), properties);
  element.append(...children.flat().filter(child => child !== null && child !== undefined && child !== ''));
  return element;
}

function section(id) {
  return document.getElementById(id);
}

function title(text) {
  return el('h1', {tabIndex: -1}, text);
}

/** Podmienia widok pod nagłówkiem. Nagłówek zostaje w dokumencie, bo może być na nim klawiatura. */
function setContent(panel, ...parts) {
  const heading = panel.querySelector('h1');
  while (heading.nextSibling) {
    heading.nextSibling.remove();
  }
  heading.after(...parts);
}

function alertLine() {
  return el('p', {className: 'error', role: 'alert'});
}

class ApiError extends Error {
  constructor(status) {
    super(`HTTP ${status}`);
    this.status = status;
  }
}

/** Serwer zapisuje token w ciasteczku. Obca strona go nie odczyta, więc nie wyśle żądania w imieniu użytkownika. */
function csrfToken() {
  return document.cookie.split('; ').find(cookie => cookie.startsWith('XSRF-TOKEN='))?.split('=')[1] ?? '';
}

async function send(method, path, body) {
  const response = await fetch(path, {
    method,
    // Typ żądania z plikiem ustawia przeglądarka.
    headers: {'X-XSRF-TOKEN': csrfToken(), ...(body instanceof FormData ? {} : {'Content-Type': 'application/json'})},
    body: body instanceof FormData ? body : JSON.stringify(body),
  });
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  return response;
}

async function post(path, body) {
  return (await send('POST', path, body)).json();
}

async function get(path) {
  const response = await fetch(path);
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  return response.json();
}

function problem(error, problems, otherwise) {
  console.error(error);
  return {...COMMON_PROBLEMS, ...problems}[error.status] ?? otherwise + (error.status ? ` (kod ${error.status})` : '');
}

/**
 * Pokazuje w przycisku, że praca trwa, i nie pozwala zacząć jej drugi raz. Błąd wpisuje do `status`.
 * Przycisk nie jest wyłączany, bo klawiatura straciłaby na nim miejsce.
 */
async function busy(button, waiting, status, problems, work) {
  if (button.ariaBusy === 'true') {
    return;
  }
  const content = [...button.childNodes];
  button.ariaBusy = 'true';
  button.replaceChildren(el('span', {className: 'spinner', ariaHidden: 'true'}), waiting);
  live.textContent = waiting;
  status.textContent = '';
  try {
    await work();
  } catch (error) {
    status.textContent = problem(error, problems, 'Coś poszło nie tak. Spróbuj ponownie za chwilę.');
  } finally {
    live.textContent = '';
    button.replaceChildren(...content);
    button.ariaBusy = 'false';
  }
}

/** Widoki mają adresy, więc działa przycisk „Wstecz” w telefonie. Pusty widok zamienia się na początek. */
function currentView() {
  const [id] = location.hash.slice(1).split('/');
  const ready = {sprawdz: section('sprawdz').hasChildNodes(), plan: section('plan').hasChildNodes(),
    szkic: section('szkic').hasChildNodes(), konta: user.admin, zuzycie: user.admin};
  return VIEWS.includes(id) && (ready[id] ?? true) ? id : 'start';
}

function showView(moveFocus) {
  if (user === null) {
    return;
  }
  const id = currentView();
  if (id === 'przepis') {
    showImport();
  } else if (id === 'ulubione') {
    showFavourites();
  } else if (id === 'ulubiony') {
    showFavourite(location.hash.split('/')[1]);
  } else if (id === 'preferencje') {
    showPreferences();
  } else if (id === 'konta') {
    showAccounts();
  } else if (id === 'zuzycie') {
    showUsage();
  }
  VIEWS.forEach(view => { section(view).hidden = view !== id; });
  showSteps(id);
  document.querySelectorAll('#nav a').forEach(link => setCurrent(link, link.hash === `#${{szkic: 'przepis', ulubiony: 'ulubione', zuzycie: 'konta'}[id] ?? id}`, 'page'));
  const heading = section(id).querySelector('h1');
  document.title = `${heading.textContent} - Meal Planner`;
  if (moveFocus) {
    scrollTo(0, 0);
    heading.focus({preventScroll: true});
  }
}

/** Krok, do którego nie ma jeszcze danych, nie jest odnośnikiem. */
function showSteps(id) {
  document.querySelector('#steps').hidden = !STEPS.includes(id);
  document.querySelectorAll('#steps a').forEach((link, step) => {
    if (step === 0 || section(STEPS[step]).hasChildNodes()) {
      link.href = `#${STEPS[step]}`;
    } else {
      link.removeAttribute('href');
    }
    setCurrent(link, STEPS[step] === id, 'step');
  });
}

function setCurrent(link, current, value) {
  if (current) {
    link.setAttribute('aria-current', value);
  } else {
    link.removeAttribute('aria-current');
  }
}

/** Przechodzi dalej tylko z widoku, w którym zaczęła się praca, żeby nie zabrać kogoś z innego miejsca. */
function moveOn(from, to) {
  if (currentView() === from) {
    location.hash = to;
  } else {
    showSteps(currentView());
  }
}

addEventListener('hashchange', () => showView(true));

document.querySelector('#examples').append(...EXAMPLES.map(text => {
  const button = el('button', {type: 'button', className: 'chip'}, text);
  button.addEventListener('click', () => {
    askText.value = text;
    askText.focus();
  });
  return button;
}));

askForm.addEventListener('submit', event => {
  event.preventDefault();
  const text = askText.value.trim();
  if (!text) {
    return;
  }
  busy(askForm.querySelector('.wide'), 'Czytam prośbę…', askForm.querySelector('.error'), {}, async () => {
    showUnderstanding(await post('/api/plan-requests', {text}));
    moveOn('start', 'sprawdz');
  });
});

askText.addEventListener('keydown', event => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault();
    askForm.requestSubmit();
  }
});

function field(label, input) {
  return el('label', {}, label, input);
}

/** Liczba z przyciskami, bo na telefonie szybciej stuknąć niż pisać. */
function stepper(label, properties) {
  const input = el('input', {type: 'number', inputMode: 'numeric', ariaLabel: label, ...properties});
  const step = (text, name, change) => {
    const button = el('button', {type: 'button', className: 'secondary icon', ariaLabel: `${label}: ${name}`}, text);
    button.addEventListener('click', () => {
      input.value = Math.min(input.max, Math.max(input.min, (input.valueAsNumber || 0) + change));
      input.dispatchEvent(new Event('input', {bubbles: true}));
    });
    return button;
  };
  return el('div', {}, el('span', {className: 'label', ariaHidden: 'true'}, label),
    el('div', {className: 'stepper'}, step('−', 'mniej', -1), input, step('+', 'więcej', 1)));
}

function select(name, options, selected) {
  return el('select', {name}, Object.entries(options).map(([value, text]) =>
    el('option', {value, selected: value === (selected ?? '')}, text)));
}

function choices(legend, name, options, selected) {
  return el('fieldset', {}, el('legend', {}, legend), el('div', {className: 'chips'},
    Object.entries(options).map(([value, text]) => el('label', {className: 'chip'},
      el('input', {type: 'checkbox', name, value, checked: selected.includes(value)}), text))));
}

/** Wspólne pola preferencji i prośby. */
function exclusionFields(saved) {
  return [
    choices('Bez grup produktów', 'withoutGroups', GROUPS, saved.withoutGroups),
    field('Bez składników (po przecinku)',
      el('input', {name: 'withoutIngredients', value: saved.withoutIngredients.join(', ')})),
  ];
}

/** Po jednym polu kcal na osobę. Zmiana liczby osób zachowuje wpisane wartości. */
function connectTargets(form, targets, saved) {
  const show = values => {
    const people = Math.min(form.people.valueAsNumber || 0, form.people.max);
    targets.hidden = people < 1;
    targets.replaceChildren(el('legend', {}, 'Cel kcal na dzień, puste oznacza zwykłą porcję'),
      el('div', {className: 'fields'}, Array.from({length: people}, (_, person) => field(`Osoba ${person + 1}`,
        el('input', {name: 'energyKcal', type: 'number', inputMode: 'numeric', min: 1000, max: 5000, value: values[person] ?? ''})))));
  };
  show(saved);
  form.people.addEventListener('input', () => show(new FormData(form).getAll('energyKcal')));
}

/** Zwinięta część formularza nadal mówi, co jest w niej ustawione, żeby nie przeoczyć alergenu. */
function foldedFields(name, open, describe, ...fields) {
  const summary = el('span', {className: 'muted'});
  const details = el('details', {className: 'card', open},
    el('summary', {}, el('span', {}, name, summary)), el('div', {className: 'stack'}, fields));
  // Przeglądarka nie pokaże błędu w polu, którego nie widać.
  details.addEventListener('invalid', () => { details.open = true; }, true);
  return {details, refresh: plan => { summary.textContent = describe(plan); }};
}

function limitsText(plan) {
  const without = [
    ...plan.withoutAllergens.map(name => ALLERGENS[name]),
    ...plan.withoutGroups.map(name => GROUPS[name]),
    ...plan.withoutIngredients,
  ];
  return (plan.diet === null ? 'Bez diety' : `Dieta ${DIETS[plan.diet].toLowerCase()}`)
    + (without.length === 0 ? ', bez wykluczeń' : `, bez: ${[...new Set(without)].join(', ')}`);
}

function extrasText(plan) {
  const targets = plan.targets.filter(Boolean).map(target => `${target.energyKcal} kcal`);
  return (plan.maxTimeMinutes === null ? 'Dowolny czas' : `Do ${plan.maxTimeMinutes} min`)
    + (targets.length === 0 ? ', zwykłe porcje' : `, ${targets.join(' i ')}`);
}

/** Odczyt prośby do poprawienia. Pytania o wykluczenia trzeba potwierdzić, żeby nie przeoczyć alergenu. */
function showUnderstanding({request, questions, usedPreferences}) {
  const asksAbout = (...topics) => questions.some(question => topics.includes(question.topic));
  const mustConfirm = asksAbout('EXCLUSIONS', 'DIET', 'TARGETS', 'MEALS');
  const button = el('button', {className: 'wide'}, 'Ułóż plan');
  const status = alertLine();
  const targets = el('fieldset', {});
  const limits = foldedFields('Dieta i wykluczenia', asksAbout('EXCLUSIONS', 'DIET'), limitsText,
    field('Dieta', select('diet', DIETS, request.diet)),
    choices('Bez alergenów', 'withoutAllergens', ALLERGENS, request.withoutAllergens),
    ...exclusionFields(request));
  const extras = foldedFields('Czas i kalorie', asksAbout('TARGETS'), extrasText,
    field('Najdłuższy czas przygotowania w minutach',
      el('input', {name: 'maxTimeMinutes', type: 'number', inputMode: 'numeric', min: 1, value: request.maxTimeMinutes ?? ''})),
    targets);
  const form = el('form', {},
    el('div', {className: 'card'},
      field('Ochota na', el('input', {name: 'query', value: request.query, required: true})),
      el('div', {className: 'fields'},
        stepper('Dni', {name: 'days', min: 1, max: 7, required: true, value: request.days ?? ''}),
        stepper('Osoby', {name: 'people', min: 1, max: 20, required: true, value: request.people ?? ''})),
      choices('Posiłki', 'meals', MEALS, request.meals),
      el('label', {className: 'confirm'}, el('input', {type: 'checkbox', name: 'onlyOwnRecipes'}),
        'Tylko z moich przepisów')),
    limits.details,
    extras.details,
    mustConfirm ? el('label', {className: 'confirm'},
      el('input', {type: 'checkbox', required: true}), 'Odpowiedzi na pytania są już w formularzu') : null,
    el('div', {className: 'submit stack'}, status, button));
  const refresh = () => {
    const plan = readPlanRequest(new FormData(form));
    limits.refresh(plan);
    extras.refresh(plan);
  };
  connectTargets(form, targets, request.targets.map(target => target?.energyKcal));
  refresh();
  form.addEventListener('input', () => {
    status.textContent = '';
    refresh();
  });
  form.addEventListener('submit', event => {
    event.preventDefault();
    const plan = readPlanRequest(new FormData(form));
    if (plan.meals.length === 0) {
      status.textContent = 'Zaznacz co najmniej jeden posiłek.';
      return;
    }
    busy(button, 'Układam plan…', status, {
      400: 'Nie znam któregoś z wykluczonych składników albo pole ma złą wartość. Popraw formularz.',
      422: plan.onlyOwnRecipes ? 'Masz za mało własnych przepisów na taki plan. Zmniejsz liczbę dni lub posiłków, dodaj przepisy '
          + 'albo odznacz „Tylko z moich przepisów”.'
        : 'Nie da się ułożyć takiego planu z obecnych przepisów. Zmniejsz liczbę dni albo wykluczeń.',
    }, async () => {
      renderPlan(plan, await post('/api/plans', plan), [], crypto.randomUUID());
      moveOn('sprawdz', 'plan');
    });
  });
  section('sprawdz').replaceChildren(...[
    title('Czy dobrze rozumiem?'),
    usedPreferences ? el('p', {className: 'muted'}, 'Dodałem Twoje zapisane preferencje. W tym planie możesz je zmienić.') : null,
    questions.length === 0 ? null : el('div', {className: 'notice stack'}, el('strong', {}, 'Sprawdź przed ułożeniem planu:'),
      el('ul', {}, questions.map(question => el('li', {}, question.text)))),
    form].filter(Boolean));
}

function readPlanRequest(data) {
  const number = name => data.get(name) ? Number(data.get(name)) : null;
  return {
    query: data.get('query'),
    days: number('days'),
    people: number('people'),
    meals: data.getAll('meals'),
    maxTimeMinutes: number('maxTimeMinutes'),
    diet: data.get('diet') || null,
    withoutAllergens: data.getAll('withoutAllergens'),
    withoutGroups: data.getAll('withoutGroups'),
    withoutIngredients: data.get('withoutIngredients').split(',').map(name => name.trim()).filter(Boolean),
    onlyOwnRecipes: data.has('onlyOwnRecipes'),
    targets: data.getAll('energyKcal').map(energyKcal => energyKcal ? {energyKcal: Number(energyKcal)} : null),
  };
}

function number(value, digits = 0) {
  return value.toLocaleString('pl-PL', {maximumFractionDigits: digits});
}

function amount(value, unit) {
  return `${number(value, unit === 'PIECE' ? 2 : 0)}\u00a0${UNITS[unit]}`;
}

function nutritionText(nutrition) {
  return `${number(nutrition.energyKcal)}\u00a0kcal, białko ${number(nutrition.protein)}\u00a0g, tłuszcz ${number(nutrition.fat)}\u00a0g, `
      + `węglowodany ${number(nutrition.carbohydrates)}\u00a0g, błonnik ${number(nutrition.fibre)}\u00a0g`;
}

function days(count) {
  return count === 1 ? '1 dzień' : `${count} dni`;
}

/** Dla każdej osoby osobno, a raz, gdy wszyscy jedzą to samo. `describe` dostaje numer osoby. */
function perPerson(values, describe) {
  const same = values.every(value => JSON.stringify(value) === JSON.stringify(values[0]));
  return same ? el('p', {className: 'muted'}, `Na osobę: ${describe(0)}`)
    : values.map((_, person) => el('p', {className: 'muted'}, `Osoba ${person + 1}: ${describe(person)}`));
}

function dayNutrition(people) {
  return people === null ? el('p', {className: 'muted'}, 'Brak wartości odżywczych')
    : perPerson(people, person => nutritionText(people[person]));
}

/** Wielkość porcji i energia są widoczne od razu, a reszta wartości po rozwinięciu przepisu. */
function mealPortions(people, portions) {
  const values = portions.map((portion, person) => [portion, people?.[person]]);
  return perPerson(values, person => (portions[person] === 1 ? 'zwykła porcja' : `porcja × ${number(portions[person], 2)}`)
    + (people === null ? ', brak wartości odżywczych' : `, ${number(people[person].energyKcal)}\u00a0kcal`));
}

/** Ilości i procent dziennej wartości referencyjnej, bez oceny. Braki w danych oznaczają "co najmniej". */
function micronutrientsView(micronutrients) {
  const text = ({name, unit, dailyIntake, people, missingIngredients}, person) =>
    `${MICRONUTRIENTS[name]}: ${missingIngredients.length > 0 ? 'co najmniej ' : ''}${number(people[person], dailyIntake < 20 ? 1 : 0)} ${unit} `
    + `(${number(people[person] / dailyIntake * 100, 0)}%)`
    + (missingIngredients.length > 0 ? `, brak danych: ${missingIngredients.join(', ')}` : '');
  const same = micronutrients.every(({people}) => people.every(value => value === people[0]));
  const people = same ? ['Na osobę'] : micronutrients[0].people.map((_, person) => `Osoba ${person + 1}`);
  return el('details', {}, el('summary', {}, 'Witaminy i składniki mineralne'),
    people.map((label, person) => [el('p', {}, `${label}:`),
      el('ul', {}, micronutrients.map(micronutrient => el('li', {}, text(micronutrient, person))))]).flat(),
    el('p', {className: 'muted'}, 'Procent dziennej wartości referencyjnej dla dorosłych w UE, licząc tylko posiłki z planu. '
      + 'Wartości dotyczą surowych produktów, a gotowanie zmniejsza zwłaszcza ilość witaminy C i folianów.'));
}

function items(entries) {
  return el('ul', {className: 'items'}, entries.map(([name, value]) => el('li', {}, el('span', {}, name), el('span', {}, value))));
}

function stock(name, entries, hint) {
  return entries.length === 0 ? null : el('details', {}, el('summary', {}, name),
    el('p', {className: 'muted'}, hint), items(entries.map(item => [item.ingredient, amount(item.amount, item.unit)])));
}

/** Produkty na sztuki, np. cebula, mają też przybliżoną wagę, bo sztuki bywają różnej wielkości. */
function purchase({packageAmount, packageUnit, gramsPerPiece}, packages) {
  if (packageUnit !== 'PIECE' || packageAmount !== 1) {
    return `${packages} × ${amount(packageAmount, packageUnit)}`;
  }
  return amount(packages, 'PIECE') + (gramsPerPiece ? ` (ok.\u00a0${amount(Math.round(packages * gramsPerPiece / 10) * 10, 'GRAM')})` : '');
}

/** Zakupy z podziałem na sklepy, takie same na stronie i w PDF. */
function shoppingSections(plan, stores) {
  return [
    ...stores.map(store => ({
      name: STORES[store],
      items: plan.shoppingList.filter(({product}) => product.store === store)
        .map(({product, packages}) => ({name: product.name, amount: purchase(product, packages)})),
    })),
    {
      name: 'Kup samodzielnie',
      hint: 'Nie mam tych składników w katalogu Lidla ani Biedronki, więc podaję ilość z przepisu.',
      items: plan.buyElsewhere.map(item => ({name: item.ingredient, amount: amount(item.amount, item.unit)})),
    },
  ].filter(({items}) => items.length > 0);
}

function pdfButton(title, sections) {
  const status = alertLine();
  const button = el('button', {type: 'button', className: 'secondary'}, 'Pobierz PDF');
  button.addEventListener('click', () => busy(button, 'Tworzę PDF…', status, {}, async () => {
    const response = await send('POST', '/api/plans/shopping-list/pdf',
      {title, sections: sections.map(({name, items}) => ({name, items}))});
    const url = URL.createObjectURL(await response.blob());
    el('a', {href: url, download: 'lista-zakupow.pdf'}).click();
    // Przeglądarka czyta plik już po kliknięciu, więc adres nie może zniknąć od razu.
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  }));
  return [button, status];
}

function shoppingView(plan, stores) {
  const sections = shoppingSections(plan, stores);
  return el('aside', {className: 'card shopping', ariaLabel: 'Zakupy'},
    el('h2', {tabIndex: -1}, 'Lista zakupów'),
    stores.length === 1 ? null : el('p', {className: 'warning'}, 'Jeden sklep nie wystarcza na ten plan.'),
    sections.length === 0 ? el('p', {}, 'Nic nie trzeba kupować.')
      : [...sections.map(({name, hint, items: products}) => [el('h3', {}, name),
        hint ? el('p', {className: 'muted'}, hint) : null,
        items(products.map(product => [product.name, product.amount]))]).flat(),
      ...pdfButton(`Zakupy na ${days(plan.nutrition.length)}, osoby: ${plan.meals[0].portions.length}`, sections)],
    stock('Resztki do zużycia', plan.leftovers, 'Otwarte produkty, które szybko się psują.'),
    stock('Zostaje w spiżarni', plan.pantry, 'Produkty trwałe na kolejne plany.'),
    plan.sharedProducts.length === 0 ? null : el('details', {}, el('summary', {}, 'Produkty użyte w kilku daniach'),
      el('ul', {}, plan.sharedProducts.map(item => el('li', {}, `${item.ingredient}: ${item.recipes.join(', ')}`)))));
}

/** Nowy plan. `rejected` to przepisy już wymienione, żeby kolejna wymiana ich nie proponowała. */
function renderPlan(request, plan, rejected, id) {
  section('plan').replaceChildren(title(`Plan na ${days(request.days)}`), ...planView(plan, id, {swapping: {request, rejected}}));
  showRatings();
}

/** Ten sam widok dla nowego i ulubionego planu. Bez `swapping` nie ma wymiany dań, bo wymaga całej prośby. */
function planView(plan, id, {swapping, savedAt}) {
  const people = plan.meals[0].portions.length;
  const stores = [plan.store, plan.secondStore].filter(Boolean);
  const shopping = shoppingView(plan, stores);
  favourite(id).plan = plan;
  const [heart, status] = favouriteButton(id);
  const toShopping = el('button', {type: 'button', className: 'secondary to-shopping'}, 'Lista zakupów');
  toShopping.addEventListener('click', () => {
    shopping.scrollIntoView();
    shopping.querySelector('h2').focus({preventScroll: true});
  });
  return [
    el('div', {className: 'row between'},
      el('p', {className: 'muted'}, `${days(plan.nutrition.length)}, osoby: ${people}, zakupy: ${storeNames(plan)}`
        + (savedAt ? `, zapisany ${savedDate(savedAt)}` : '')),
      el('div', {className: 'row'}, heart, toShopping)),
    status,
    plan.meals.some(meal => meal.warnings === null) ? el('p', {className: 'warning'},
      'Ten plan nie ma ostrzeżeń o Twoich alergenach, bo zapisuję je tylko za zgodą z „Preferencji”. Przy alergii sprawdź etykiety.') : null,
    // Ulubiony plan sprzed tej zmiany nie ma tego pola.
    plan.repeatedIngredients?.length > 0 ? el('p', {className: 'notice'},
      `Nie udało się ułożyć bardziej różnorodnego planu, więc częściej powtarzają się: ${plan.repeatedIngredients.join(', ')}.`) : null,
    el('div', {className: 'plan'},
      el('div', {className: 'days'}, plan.nutrition.map(day => el('article', {className: 'card'},
        el('div', {className: 'stack'}, el('h2', {}, `Dzień ${day.day}`), dayNutrition(day.people)),
        plan.meals.filter(meal => meal.day === day.day).map(meal =>
          mealView(plan, id, swapping, meal, day.meals[meal.type])),
        micronutrientsView(day.micronutrients)))),
      shopping),
    el('p', {className: 'muted'}, 'Wartości odżywcze to szacunek, a nie porada dietetyczna. '
      + 'Alergeny pochodzą z typowego składu produktów, więc przy alergii zawsze sprawdź etykietę.'),
  ].filter(Boolean);
}

function mealView(plan, id, swapping, meal, nutrition) {
  const {recipe} = meal;
  const factor = meal.portions.reduce((sum, portion) => sum + portion, 0) / recipe.servings;
  const status = alertLine();
  return el('div', {className: 'meal'},
    el('p', {className: 'type'}, `${MEALS[meal.type]}, ${recipe.totalTimeMinutes} min`),
    el('h3', {}, recipe.title),
    mealPortions(nutrition.people, meal.portions),
    (meal.warnings ?? []).map(warning => el('p', {className: 'notice'},
      `Sprawdź etykietę, ${warning.ingredient} może zawierać: ${warning.allergens.map(name => ALLERGENS[name]).join(', ')}`)),
    el('details', {}, el('summary', {}, 'Składniki i przygotowanie'),
      el('p', {className: 'muted'}, `Ilości na wszystkie porcje, osoby: ${meal.portions.length}`),
      items(recipe.ingredients.map(item => [item.name, amount(item.amount * factor, item.unit)])),
      el('p', {className: 'instructions'}, recipe.instructions),
      nutrition.people === null ? null : perPerson(nutrition.people, person => nutritionText(nutrition.people[person]))),
    el('div', {className: 'row between'}, ratingButtons(recipe.id, recipe.title),
      swapping ? swapButton(plan, id, swapping, meal, status) : null),
    status);
}

/** Wymiana zmienia też plan zapisany już w ulubionych. */
function swapButton(plan, id, {request, rejected}, meal, status) {
  const {recipe} = meal;
  const place = `${meal.day}-${meal.type}`;
  const button = el('button', {className: 'secondary swap', type: 'button', ariaLabel: `Wymień: ${recipe.title}`}, 'Wymień');
  button.dataset.place = place;
  button.addEventListener('click', () => {
    // Każda wymiana wychodzi z całego planu, więc dwie naraz nadpisałyby się nawzajem.
    if (section('plan').querySelector('.swap[aria-busy=true]')) {
      return;
    }
    busy(button, 'Szukam…', status, {
      409: 'Jeden z przepisów nie pasuje już do prośby. Ułóż plan od nowa.',
      422: request.onlyOwnRecipes ? 'Nie masz innego własnego przepisu, który pasuje w to miejsce.'
        : 'Nie ma innego przepisu, który pasuje w to miejsce.',
    }, async () => {
      const changed = await post('/api/plans/swaps', {
        request,
        store: plan.store,
        meals: plan.meals.map(({day, type, recipe: {id}}) => ({day, type, recipeId: id})),
        swap: {day: meal.day, type: meal.type},
        rejectedRecipeIds: rejected,
      });
      if (!button.isConnected) {
        return; // W międzyczasie powstał nowy plan.
      }
      const hadFocus = document.activeElement === button;
      renderPlan(request, changed, [...rejected, recipe.id], id);
      if (hadFocus) {
        section('plan').querySelector(`.swap[data-place="${place}"]`).focus();
      }
      await favouriteChange;
      if (favourite(id).saved) {
        await saveFavourite(id, true);
      }
    });
  });
  return button;
}

/** Ulubione plany według id: `saved` mówi, czy plan jest w bazie. Ten sam plan bywa naraz w kilku widokach. */
const favourites = new Map();
/** Ostatni zapis lub usunięcie. Lista czeka na jego koniec, żeby nie pokazać stanu sprzed chwili. */
let favouriteChange = Promise.resolve();

function favourite(id) {
  if (!favourites.has(id)) {
    favourites.set(id, {saved: false, plan: null, changing: false});
  }
  return favourites.get(id);
}

/** Zmienia serduszko od razu, a gdy serwer odmówi, cofa zmianę i mówi dlaczego. */
async function saveFavourite(id, saved) {
  const state = favourite(id);
  const before = state.saved;
  const statuses = text => document.querySelectorAll(`[data-favourite-status="${id}"]`).forEach(line => { line.textContent = text; });
  state.saved = saved;
  state.changing = true;
  statuses('');
  showFavouriteButtons();
  const change = async () => {
    if (saved) {
      await send('PUT', `/api/saved-plans/${id}`, state.plan);
    } else {
      // Kopia pozwala przywrócić plan drugim dotknięciem.
      state.plan ??= (await get(`/api/saved-plans/${id}`)).plan;
      await send('DELETE', `/api/saved-plans/${id}`);
    }
  };
  const result = change();
  favouriteChange = result.catch(() => {});
  try {
    await result;
    live.textContent = saved ? 'Plan jest w ulubionych.' : 'Plan usunięty z ulubionych.';
  } catch (error) {
    // Nieudana zmiana zapisanego planu: puste serduszko, a dotknięcie ponowi zapis pod tym samym id.
    state.saved = !saved;
    statuses((saved && before ? 'Danie jest wymienione, ale w ulubionych został poprzedni plan. Dotknij serduszka, żeby go zaktualizować. ' : '')
      + problem(error, {409: 'Masz już 50 ulubionych planów. Usuń któryś w „Ulubionych” i spróbuj ponownie.'},
        saved ? 'Nie udało się zapisać planu. Spróbuj ponownie.' : 'Nie udało się usunąć planu. Spróbuj ponownie.'));
  } finally {
    state.changing = false;
    showFavouriteButtons();
  }
}

/** Przycisk i miejsce na błąd. Na liście jest samo serduszko, więc `name` mówi czytnikowi ekranu, którego planu dotyczy. */
function favouriteButton(id, name) {
  const status = alertLine();
  status.dataset.favouriteStatus = id;
  const button = el('button', {type: 'button', className: `secondary favourite${name ? ' icon' : ''}`},
    icon('M12 20.5S3.5 15.3 3.5 9.2A4.7 4.7 0 0 1 12 6.5a4.7 4.7 0 0 1 8.5 2.7c0 6.1-8.5 11.3-8.5 11.3z'),
    name ? null : el('span', {}));
  button.dataset.favourite = id;
  button.dataset.name = name ?? '';
  button.addEventListener('click', () => {
    if (!favourite(id).changing) {
      saveFavourite(id, !favourite(id).saved);
    }
  });
  showFavouriteButton(button);
  return [button, status];
}

function showFavouriteButton(button) {
  const {saved} = favourite(button.dataset.favourite);
  const {name} = button.dataset;
  button.classList.toggle('saved', saved);
  if (name) {
    button.title = saved ? 'Usuń z ulubionych' : 'Przywróć';
    button.ariaLabel = `${button.title}: ${name}`;
  } else {
    button.querySelector('span').textContent = saved ? 'Zapisany' : 'Zapisz plan';
    button.title = saved ? 'Usuń z ulubionych' : 'Dodaj do ulubionych';
    button.ariaLabel = saved ? 'Zapisany, usuń z ulubionych' : 'Zapisz plan w ulubionych';
  }
}

function showFavouriteButtons() {
  document.querySelectorAll('[data-favourite]').forEach(showFavouriteButton);
  document.querySelectorAll('[data-favourite-item]').forEach(item => {
    const {saved} = favourite(item.dataset.favouriteItem);
    item.classList.toggle('removed', !saved);
    const link = item.querySelector('a');
    if (saved) {
      link.href = `#ulubiony/${item.dataset.favouriteItem}`;
    } else {
      link.removeAttribute('href');
    }
  });
}

/** Usunięty plan zostaje na liście do wyjścia z widoku, więc pomyłkę cofa drugie dotknięcie. */
function favouriteItem({id, savedAt, days: count, people, store, secondStore, dishes}) {
  const name = `Plan na ${days(count)}`;
  const date = savedDate(savedAt);
  const shown = dishes.slice(0, 4);
  const [button, status] = favouriteButton(id, `${name}, ${date}`);
  const item = el('li', {className: 'card'},
    el('div', {className: 'stack'}, el('h2', {}, el('a', {}, name)),
      el('p', {className: 'muted'}, `${date}, osoby: ${people}, zakupy: ${storeNames({store, secondStore})}`),
      el('p', {}, shown.join(', ') + (dishes.length > shown.length ? ` i jeszcze ${dishes.length - shown.length}` : '')),
      el('p', {className: 'restore'}, 'Usunięty. Dotknij serduszka, żeby go przywrócić.')),
    button, status);
  item.dataset.favouriteItem = id;
  return item;
}

async function showFavourites() {
  const panel = section('ulubione');
  if (!panel.hasChildNodes()) {
    panel.append(title('Ulubione plany'));
  }
  setContent(panel, el('p', {className: 'muted'}, 'Wczytuję…'));
  try {
    await favouriteChange;
    const saved = await get('/api/saved-plans');
    // Plan mógł zniknąć albo zmienić się na innym urządzeniu.
    favourites.forEach(state => { state.saved = false; });
    saved.forEach(({id}) => { favourite(id).saved = true; });
    setContent(panel, ...saved.length === 0
      ? [el('p', {}, 'Nie masz jeszcze ulubionych planów. W gotowym planie dotknij „Zapisz plan”, a wrócisz do niego przy gotowaniu albo za miesiąc.'),
        el('a', {className: 'button', href: '#start'}, 'Ułóż plan')]
      : [el('ul', {className: 'favourites'}, saved.map(favouriteItem))]);
    showFavouriteButtons();
  } catch (error) {
    const status = alertLine();
    status.textContent = problem(error, {}, 'Nie udało się wczytać ulubionych planów.');
    setContent(panel, status);
  }
}

/** Adres zawiera id, więc plan wraca też po odświeżeniu strony, np. gdy telefon ją wyłączył w sklepie. */
async function showFavourite(id) {
  const panel = section('ulubiony');
  if (!panel.hasChildNodes()) {
    panel.append(title('Ulubiony plan'));
  }
  const back = el('p', {}, el('a', {href: '#ulubione'}, 'Wszystkie ulubione'));
  setContent(panel, el('p', {className: 'muted'}, 'Wczytuję…'));
  const isCurrent = () => location.hash === `#ulubiony/${id}`;
  try {
    await favouriteChange;
    const {savedAt, plan} = await get(`/api/saved-plans/${id}`);
    if (isCurrent()) {
      favourite(id).saved = true;
      setContent(panel, ...planView(plan, id, {savedAt}), back);
      showRatings();
      showFavouriteButtons();
    }
  } catch (error) {
    if (isCurrent()) {
      const status = alertLine();
      status.textContent = problem(error, {400: 'Nie ma takiego planu.', 404: 'Tego planu nie ma już w ulubionych.'},
        'Nie udało się wczytać planu.');
      setContent(panel, status, back);
    }
  }
}

function savedDate(savedAt) {
  return new Date(savedAt).toLocaleDateString('pl-PL', {day: 'numeric', month: 'long', year: 'numeric'});
}

function storeNames({store, secondStore}) {
  return [store, secondStore].filter(Boolean).map(name => STORES[name]).join(' i ');
}

/** Ocena zalogowanej osoby według id przepisu: true to plus, false to minus, a brak wpisu to brak oceny. */
const ratings = new Map();

async function loadRatings() {
  const saved = await get('/api/ratings');
  ratings.clear();
  saved.forEach(({recipeId, liked}) => ratings.set(recipeId, liked));
  showRatings();
  return saved;
}

/** To samo danie może być widoczne w planie i w preferencjach. */
function showRatings() {
  document.querySelectorAll('[data-rated]').forEach(button => {
    button.ariaPressed = String(ratings.get(Number(button.dataset.rated)) === (button.dataset.liked === 'true'));
  });
}

function icon(shape) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('aria-hidden', 'true');
  path.setAttribute('d', shape);
  svg.append(path);
  return svg;
}

const THUMB = 'M7 11v10H4V11zM7 11l4-8c1.7 0 2.8 1.2 2.5 3L13 9h6a2 2 0 0 1 2 2.4l-1.5 8A2 2 0 0 1 17.5 21H7';

/** Ponowne kliknięcie wciśniętego przycisku usuwa ocenę. */
function ratingButtons(recipeId, name) {
  const status = alertLine();
  let saving = false;
  const rate = async liked => {
    if (saving) {
      return;
    }
    saving = true;
    status.textContent = '';
    try {
      if (ratings.get(recipeId) === liked) {
        await send('DELETE', `/api/ratings/${recipeId}`);
        ratings.delete(recipeId);
      } else {
        await send('PUT', `/api/ratings/${recipeId}`, {liked});
        ratings.set(recipeId, liked);
      }
      showRatings();
    } catch (error) {
      status.textContent = problem(error, {404: 'Tego przepisu już nie ma.'}, 'Nie udało się zapisać oceny. Spróbuj ponownie.');
    } finally {
      saving = false;
    }
  };
  return el('div', {className: 'row'}, [[true, 'Lubię'], [false, 'Nie lubię']].map(([liked, text]) => {
    const button = el('button', {type: 'button', className: `secondary icon${liked ? '' : ' flipped'}`,
      title: text, ariaLabel: `${text}: ${name}`}, icon(THUMB));
    button.dataset.rated = recipeId;
    button.dataset.liked = liked;
    button.addEventListener('click', () => rate(liked));
    return button;
  }), status);
}

/** Lista ocen, bo danie z minusem może się już nie pojawić w planie, a ocenę trzeba móc cofnąć. */
function ratingsView(saved) {
  return el('div', {className: 'card'}, el('h2', {}, 'Ocenione dania'),
    el('p', {className: 'muted'}, 'Dania ocenisz w gotowym planie. Lubiane proponuję częściej, a nielubiane tylko, gdy nie ma innych.'),
    saved.length === 0 ? null
      : el('ul', {className: 'items'}, saved.map(({recipeId, title: name}) =>
        el('li', {}, el('span', {}, name), ratingButtons(recipeId, name)))));
}

async function showPreferences() {
  const panel = section('preferencje');
  if (!panel.hasChildNodes()) {
    panel.append(title('Preferencje'));
  }
  setContent(panel, el('p', {className: 'muted'}, 'Wczytuję…'));
  const parts = [];
  try {
    const [saved, rated] = await Promise.all([get('/api/preferences'), loadRatings()]);
    parts.push(preferencesForm(saved), ratingsView(rated));
  } catch (error) {
    const status = alertLine();
    status.textContent = problem(error, {}, 'Nie udało się wczytać preferencji.');
    parts.push(status);
  }
  setContent(panel, ...parts, accountView());
  showRatings();
}

/** Alergeny można zaznaczyć dopiero po zgodzie, a jej wycofanie je usuwa. */
function preferencesForm(saved) {
  const allergens = choices('Bez alergenów', 'withoutAllergens', ALLERGENS, saved.withoutAllergens);
  const consent = el('input', {type: 'checkbox', name: 'allergenConsent', checked: saved.allergenConsent});
  const targets = el('fieldset', {});
  const button = el('button', {className: 'wide'}, 'Zapisz');
  const status = alertLine();
  const done = el('p', {className: 'muted', role: 'status'});
  const form = el('form', {className: 'card'},
    el('p', {className: 'muted'}, 'Dodam je do każdej prośby o plan. Przed ułożeniem planu zobaczysz je w formularzu.'),
    el('div', {className: 'fields'},
      stepper('Osoby', {name: 'people', min: 1, max: 20, value: saved.people ?? ''}),
      field('Dieta', select('diet', DIETS, saved.diet))),
    targets,
    exclusionFields(saved),
    el('label', {className: 'confirm'}, consent,
      'Zgadzam się na zapisanie moich alergenów, które mogą być danymi o zdrowiu. Służą tylko do układania planów i do ostrzeżeń w ulubionych. '
      + 'Zgodę mogę wycofać w tym miejscu, a wtedy zostaną usunięte.'),
    allergens,
    status, done, button);
  const showConsent = () => {
    allergens.disabled = !consent.checked;
    if (!consent.checked) {
      allergens.querySelectorAll('input').forEach(input => { input.checked = false; });
    }
  };
  showConsent();
  connectTargets(form, targets, saved.energyKcal);
  consent.addEventListener('change', showConsent);
  form.addEventListener('input', () => { done.textContent = ''; });
  form.addEventListener('submit', event => {
    event.preventDefault();
    const {people, targets: goals, diet, withoutGroups, withoutIngredients, withoutAllergens} = readPlanRequest(new FormData(form));
    done.textContent = '';
    busy(button, 'Zapisuję…', status, {400: 'Nie zapisano. Nie znam któregoś ze składników.'}, async () => {
      await send('PUT', '/api/preferences',
        {people, energyKcal: goals.map(goal => goal?.energyKcal ?? null), diet, withoutGroups, withoutIngredients,
          withoutAllergens, allergenConsent: consent.checked});
      done.textContent = 'Zapisano.';
    });
  });
  return form;
}

const SOURCES = {file: 'Zdjęcie lub PDF', url: 'Link', text: 'Tekst'};
const MAX_FILE_SIZE = 10 * 1024 * 1024;
const MAX_IMAGE_SIDE = 2000;

/** Formularz powstaje raz, więc po powrocie nadal jest w nim to, co ktoś wpisał. */
function showImport() {
  const panel = section('przepis');
  if (panel.hasChildNodes()) {
    return;
  }
  const inputs = {
    // Bez image/heic, bo wtedy iPhone sam zamienia zdjęcie z galerii na JPEG.
    file: field('Zdjęcie lub PDF z przepisem', el('input', {type: 'file', name: 'file', accept: 'image/jpeg,image/png,application/pdf'})),
    url: field('Adres strony z przepisem', el('input', {type: 'url', name: 'url', placeholder: 'https://', maxLength: 2000})),
    text: field('Tekst przepisu', el('textarea', {name: 'text', rows: 10, maxLength: 4000})),
  };
  const button = el('button', {className: 'wide'}, 'Odczytaj przepis');
  const status = alertLine();
  const form = el('form', {className: 'card'},
    el('fieldset', {}, el('legend', {}, 'Skąd wziąć przepis?'), el('div', {className: 'chips'},
      Object.entries(SOURCES).map(([value, text]) => el('label', {className: 'chip'},
        el('input', {type: 'radio', name: 'source', value, checked: value === 'file'}), text)))),
    Object.values(inputs), status, button);
  const showSource = () => Object.entries(inputs).forEach(([source, label]) => {
    label.hidden = source !== form.source.value;
    label.querySelector('input, textarea').required = !label.hidden;
  });
  showSource();
  form.addEventListener('change', showSource);
  form.addEventListener('input', () => { status.textContent = ''; });
  form.addEventListener('submit', event => {
    event.preventDefault();
    const source = form.source.value;
    busy(button, 'Czytam przepis…', status, {
      400: source === 'url' ? 'To nie jest poprawny adres strony. Musi zaczynać się od https://.' : 'Nie da się odczytać tych danych.',
      413: 'Plik jest za duży. Może mieć najwyżej 10 MB.',
      422: source === 'url' ? 'Nie udało się odczytać tej strony. Skopiuj z niej przepis i wybierz „Tekst”.'
        : 'Nie udało się odczytać przepisu z tego pliku. Wybierz wyraźne zdjęcie JPEG lub PNG albo PDF bez hasła.',
      503: 'Model, który czyta przepisy, teraz nie działa. Spróbuj ponownie za chwilę.',
    }, async () => {
      const known = get('/api/ingredients');
      const [drafts, original] = await readRecipe(source, form);
      showDrafts([drafts].flat(), original, await known);
      moveOn('przepis', 'szkic');
    });
  });
  panel.append(title('Dodaj przepis'),
    el('p', {className: 'muted'}, 'Zanim zapiszę przepis, sprawdzisz go i uzupełnisz braki. Zobaczysz go w planach tylko Ty.'),
    form,
    el('p', {className: 'muted'}, 'Przepis czyta zewnętrzny model AI. Pliku nie zapisuję. Zadbaj, żeby na zdjęciu nie było danych osobowych.'));
}

/** Zwraca szkice i oryginał do porównania: plik albo adres strony. */
async function readRecipe(source, form) {
  if (source === 'text') {
    return [await post('/api/recipe-drafts', {text: form.text.value}), null];
  }
  if (source === 'url') {
    const url = form.url.value.trim();
    return [await post('/api/recipe-drafts/from-link', {url}), url];
  }
  const file = await toReadableFile(form.file.files[0]);
  if (file.size > MAX_FILE_SIZE) {
    throw new ApiError(413);
  }
  const data = new FormData();
  data.append('file', file);
  return [await post('/api/recipe-drafts/from-file', data), file];
}

/**
 * Zamienia na JPEG zdjęcie, którego serwer nie przyjmie: w innym formacie, np. HEIC z iPhone'a wybrany z „Plików”, albo
 * za duże. HEIC odczyta tylko Safari. Gdy przeglądarka nie zna formatu, wysyłamy plik bez zmian, a serwer go sprawdzi.
 */
async function toReadableFile(file) {
  const isPdf = file.type === 'application/pdf';
  const isReadable = ['image/jpeg', 'image/png'].includes(file.type) && file.size <= MAX_FILE_SIZE;
  if (isPdf || isReadable) {
    return file;
  }
  const image = new Image();
  image.src = URL.createObjectURL(file);
  try {
    await image.decode();
    const scale = Math.min(1, MAX_IMAGE_SIDE / Math.max(image.naturalWidth, image.naturalHeight));
    const canvas = el('canvas', {width: Math.round(image.naturalWidth * scale), height: Math.round(image.naturalHeight * scale)});
    const context = canvas.getContext('2d');
    context.fillStyle = 'white';
    context.fillRect(0, 0, canvas.width, canvas.height);
    context.drawImage(image, 0, 0, canvas.width, canvas.height);
    const jpeg = await new Promise(resolve => { canvas.toBlob(resolve, 'image/jpeg', 0.92); });
    return jpeg === null ? file : new File([jpeg], 'przepis.jpg', {type: 'image/jpeg'});
  } catch {
    return file;
  } finally {
    URL.revokeObjectURL(image.src);
  }
}

/** Adres pokazywanego pliku. Zwalniamy go przy następnym, bo trzyma cały plik w pamięci. */
let originalUrl = null;

/** Oryginał obok szkicu, bo tylko człowiek zauważy, że model źle przeczytał literę lub cyfrę. */
function originalView(original) {
  if (originalUrl !== null) {
    URL.revokeObjectURL(originalUrl);
    originalUrl = null;
  }
  if (original === null) {
    return null;
  }
  const isFile = original instanceof File;
  const href = isFile ? originalUrl = URL.createObjectURL(original) : original;
  const link = (...children) => el('a', {href, target: '_blank', rel: 'noopener noreferrer'}, children);
  return el('aside', {className: 'card original', ariaLabel: 'Oryginał'},
    isFile && original.type.startsWith('image/') ? link(el('img', {src: href, alt: 'Zdjęcie przepisu, otwórz w nowej karcie'}))
      : link(isFile ? 'Otwórz plik PDF' : 'Otwórz stronę z przepisem'));
}

function showDrafts(drafts, original, ingredients) {
  // Składnik bez sprawdzonych alergenów dodał ktoś z przepisem, więc nie ma jeszcze produktu.
  const known = new Set(ingredients.filter(({allergens}) => allergens !== null).flatMap(({name, aliases}) => [name, ...aliases]));
  const isPhoto = original instanceof File && original.type.startsWith('image/');
  section('szkic').classList.toggle('narrow', !isPhoto);
  section('szkic').replaceChildren(
    title(drafts.length === 1 ? 'Sprawdź przepis' : `Sprawdź przepisy (${drafts.length})`),
    el('datalist', {id: 'ingredient-names'}, ingredients.map(({name}) => el('option', {value: name}))),
    el('div', {className: isPhoto ? 'plan' : 'stack'}, ...[originalView(original),
      el('div', {className: 'days'}, drafts.map(draft => draftForm(draft, known)))].filter(Boolean)));
}

/** Pole, którego nie było w przepisie. Oznaczenie znika, gdy użytkownik poda własną wartość. */
function estimatedField(label, input, isEstimated) {
  const hint = isEstimated ? el('span', {className: 'estimate'}, 'Szacunek AI') : null;
  input.addEventListener('input', () => hint?.remove());
  return el('label', {}, label, input, hint);
}

function draftForm(draft, known) {
  const isEstimated = topic => draft.estimated.includes(topic);
  const hasEstimates = draft.estimated.length > 0 || draft.ingredients.some(({estimatedByModel}) => estimatedByModel);
  // Pytania o puste pola zastępuje oznaczenie tych pól.
  const questions = draft.questions.filter(({topic}) => ['SOURCE', 'INGREDIENTS', 'INSTRUCTIONS'].includes(topic));
  const hasGaps = draft.questions.length > questions.length;
  const button = el('button', {className: 'wide'}, 'Zapisz przepis');
  const status = alertLine();
  const rows = el('ul', {className: 'ingredients'}, draft.ingredients.map(ingredientRow));
  const add = el('button', {type: 'button', className: 'secondary'}, 'Dodaj składnik');
  add.addEventListener('click', () => {
    rows.append(ingredientRow({name: '', amount: null, unit: 'GRAM'}));
    rows.lastElementChild.querySelector('input').focus();
  });
  const form = el('form', {className: 'card draft'},
    questions.length === 0 && !hasGaps && !hasEstimates ? null : el('div', {className: 'notice'}, el('ul', {},
      hasGaps ? el('li', {}, 'Uzupełnij zaznaczone pola, bo nie ma ich w przepisie albo są niejasne.') : null,
      hasEstimates ? el('li', {}, 'Wartości z podpisem „Szacunek AI” nie wynikają wprost z przepisu. Popraw je, jeśli trzeba.') : null,
      questions.map(question => el('li', {}, question.text)))),
    field('Nazwa', el('input', {name: 'title', value: draft.title ?? '', required: true})),
    el('div', {className: 'fields'},
      estimatedField('Czas w minutach', el('input', {name: 'totalTimeMinutes', type: 'number', inputMode: 'numeric', min: 1, required: true,
        value: draft.totalTimeMinutes ?? ''}), isEstimated('TIME')),
      estimatedField('Porcje', el('input', {name: 'servings', type: 'number', inputMode: 'numeric', min: 1, required: true,
        value: draft.servings ?? ''}), isEstimated('SERVINGS'))),
    choices('Do jakich posiłków pasuje?', 'mealTypes', MEALS, draft.mealTypes),
    el('fieldset', {}, el('legend', {}, 'Składniki na wszystkie porcje'), rows, add),
    field('Przygotowanie', el('textarea', {name: 'instructions', rows: 8, required: true, value: draft.instructions ?? ''})),
    questions.length === 0 ? null : el('label', {className: 'confirm'}, el('input', {type: 'checkbox', required: true}),
      questions.some(({topic}) => topic === 'SOURCE') ? 'Składniki i ilości zgadzają się z oryginałem'
        : 'Odpowiedzi na pytania są już w formularzu'),
    status, button);
  form.addEventListener('input', () => { status.textContent = ''; });
  form.addEventListener('submit', event => {
    event.preventDefault();
    const recipe = readRecipeForm(form);
    if (recipe.mealTypes.length === 0 || recipe.ingredients.length === 0) {
      status.textContent = recipe.ingredients.length === 0 ? 'Dodaj co najmniej jeden składnik.' : 'Zaznacz co najmniej jeden posiłek.';
      return;
    }
    busy(button, 'Zapisuję…', status, {
      400: 'Nie zapisano. Któreś pole ma złą wartość.',
      429: 'Nie zapisano. Dzisiejszy limit nowych przepisów jest wykorzystany. Odnowi się o północy.',
    }, async () => {
      await post('/api/recipes', recipe);
      const saved = savedView(recipe, known);
      form.replaceWith(saved);
      saved.querySelector('h2').focus();
    });
  });
  return form;
}

function ingredientRow({name, amount: value, unit, text, estimated, estimatedByModel}) {
  const amountInput = el('input', {name: 'amount', type: 'number', inputMode: 'decimal', min: 0.001, max: 999999, step: 'any', required: true,
    value: value ?? '', ariaLabel: 'Ilość'});
  const unitSelect = select('unit', UNITS, unit ?? 'GRAM');
  unitSelect.ariaLabel = 'Jednostka';
  const remove = el('button', {type: 'button', className: 'secondary icon', ariaLabel: `Usuń składnik ${name}`, title: 'Usuń'}, '×');
  const pinch = el('button', {type: 'button', className: 'chip'}, 'Do smaku (1 g)');
  pinch.addEventListener('click', () => {
    amountInput.value = 1;
    unitSelect.value = 'GRAM';
    pinch.hidden = true;
    amountInput.focus();
  });
  const estimate = estimatedByModel ? el('p', {className: 'estimate'}, 'Szacunek AI') : null;
  amountInput.addEventListener('input', () => estimate?.remove());
  const row = el('li', {},
    el('input', {name: 'name', value: name, required: true, maxLength: 100, ariaLabel: 'Składnik'}),
    amountInput, unitSelect, remove,
    text && (estimated || value === null) ? el('p', {className: 'muted'}, `W przepisie: ${text}${estimated && !estimatedByModel ? ' (wartość przybliżona)' : ''}`) : null,
    estimate,
    value === null && !text ? pinch : null);
  row.querySelector('input').setAttribute('list', 'ingredient-names');
  remove.addEventListener('click', () => {
    const next = row.nextElementSibling ?? row.previousElementSibling;
    row.remove();
    next?.querySelector('input').focus();
  });
  return row;
}

function readRecipeForm(form) {
  const data = new FormData(form);
  const [names, amounts, units] = ['name', 'amount', 'unit'].map(name => data.getAll(name));
  return {
    title: data.get('title').trim(),
    instructions: data.get('instructions').trim(),
    totalTimeMinutes: Number(data.get('totalTimeMinutes')),
    servings: Number(data.get('servings')),
    mealTypes: data.getAll('mealTypes'),
    // Serwer przyjmuje najwyżej trzy miejsca po przecinku.
    ingredients: names.map((name, i) => ({name: name.trim(), amount: Math.round(Number(amounts[i]) * 1000) / 1000, unit: units[i]})),
  };
}

function savedView(recipe, known) {
  const unknown = recipe.ingredients.map(({name}) => name).filter(name => !known.has(name.toLowerCase()));
  return el('div', {className: 'card'}, el('h2', {tabIndex: -1}, `Zapisano: ${recipe.title}`),
    unknown.length === 0 ? el('p', {}, 'Mogę go teraz proponować w Twoich planach.')
      : el('p', {className: 'notice'}, `Nowe składniki: ${unknown.join(', ')}. Ich alergeny i wartości odżywcze oszacuję zwykle w ciągu kilku minut. `
        + 'Do tego czasu pominę to danie, gdy coś wykluczysz. Te składniki kupisz samodzielnie.'),
    el('a', {className: 'button secondary', href: '#przepis'}, 'Dodaj kolejny przepis'));
}

function logoutForm() {
  return el('form', {method: 'post', action: '/logout'},
    el('input', {type: 'hidden', name: '_csrf', value: csrfToken()}),
    el('button', {className: 'secondary'}, 'Wyloguj'));
}

function accountView() {
  return el('div', {className: 'card'}, el('h2', {}, 'Konto'),
    el('div', {className: 'row between'}, el('span', {}, user.name ?? user.email ?? 'Zalogowano'), logoutForm()),
    accountDeletion(user.admin));
}

/** Rozwijany opis z przyciskiem, żeby nie usunąć konta jednym przypadkowym kliknięciem. */
function accountDeletion(admin) {
  const button = el('button', {type: 'button', className: 'danger'}, 'Usuń konto na zawsze');
  const status = alertLine();
  button.addEventListener('click', () => busy(button, 'Usuwam…', status, {}, async () => {
    await send('DELETE', '/api/account');
    // Wylogowanie kończy też sesję w Auth0. Bez tego strona działałaby dalej bez konta.
    const logout = logoutForm();
    logout.hidden = true;
    document.body.append(logout);
    logout.submit();
  }));
  return el('details', {}, el('summary', {}, 'Usuń konto'),
    el('p', {}, 'Usunę z aplikacji Twoje konto, preferencje z alergenami, ulubione plany, oceny dań i własne przepisy. Nie da się tego cofnąć.'),
    el('p', {}, 'Nazwy składników z Twoich przepisów zostaną we wspólnym słowniku, bez informacji, kto je dodał. '
      + 'Konto w Auth0, którym się logujesz, też zostanie. '
      + (admin ? 'Po ponownym zalogowaniu powstanie nowe, puste konto administratora.'
        : 'Po ponownym zalogowaniu powstanie nowe, puste konto, które musi zatwierdzić administrator.')),
    status, button);
}

const ACCOUNT_STATUSES = {PENDING: 'czeka na decyzję', APPROVED: 'ma dostęp', REJECTED: 'bez dostępu'};
const DECISIONS = {
  PENDING: [['APPROVED', 'Zatwierdź'], ['REJECTED', 'Odrzuć']],
  APPROVED: [['REJECTED', 'Odbierz dostęp']],
  REJECTED: [['APPROVED', 'Zatwierdź']],
};

/** Liczba przy odnośniku mówi, ile osób czeka na decyzję. */
function showWaiting(accounts) {
  const waiting = accounts.filter(account => account.status === 'PENDING').length;
  document.querySelector('#accounts-link').replaceChildren('Konta', waiting === 0 ? ''
    : el('span', {className: 'badge'}, String(waiting), el('span', {className: 'visually-hidden'}, ' czeka')));
}

async function showAccounts(failure) {
  const panel = section('konta');
  if (!panel.hasChildNodes()) {
    panel.append(title('Konta'));
  }
  const status = alertLine();
  status.textContent = failure ?? '';
  const parts = [el('a', {className: 'button secondary', href: '#zuzycie'}, 'Zużycie AI'), status];
  try {
    const accounts = await get('/api/admin/accounts');
    showWaiting(accounts);
    parts.push(el('div', {className: 'card'}, el('ul', {className: 'items'}, accounts.map(accountItem))));
  } catch (error) {
    status.textContent = problem(error, {}, 'Nie udało się wczytać kont. Odśwież stronę.');
  }
  setContent(panel, ...parts);
}

function accountItem(account) {
  const own = account.id === user.id;
  const label = account.name ?? account.email ?? 'Bez nazwy';
  const buttons = own ? [] : DECISIONS[account.status].map(([status, text]) => {
    const button = el('button', {type: 'button', className: 'secondary', ariaLabel: `${text}: ${label}`}, text);
    button.addEventListener('click', async () => {
      buttons.forEach(other => { other.disabled = true; });
      try {
        await send('PUT', `/api/admin/accounts/${account.id}/status`, {status});
        await showAccounts();
      } catch (error) {
        await showAccounts(problem(error, {}, 'Nie udało się zmienić dostępu. Spróbuj ponownie.'));
      }
      // Kliknięty przycisk zniknął, więc klawiatura wraca na początek listy.
      section('konta').querySelector('h1').focus();
    });
    return button;
  });
  return el('li', {},
    el('div', {}, el('strong', {}, label), own ? ' (Ty)' : '',
      el('p', {className: 'muted'}, `${account.email ?? 'bez adresu'}, od ${new Date(account.createdAt).toLocaleDateString('pl-PL')}, ${ACCOUNT_STATUSES[account.status]}`),
      account.emailVerified ? '' : el('p', {className: 'warning'}, 'Adres niepotwierdzony: to może być ktoś inny.')),
    buttons.length === 0 ? null : el('div', {className: 'row'}, buttons));
}

const MODEL_TASKS = {
  PLAN_REQUEST: 'Odczyt prośby o plan',
  PLAN_DESCRIPTION: 'Opis planu',
  RECIPE: 'Odczyt przepisu',
  IMAGE: 'Przepisanie zdjęcia',
  INGREDIENT_ESTIMATE: 'Dane nowego składnika',
  INGREDIENT_PACKAGE: 'Opakowanie nowego składnika',
  INGREDIENT_MERGE: 'Łączenie nazw składników',
};

const MODEL_FAILURES = {
  TIMEOUT: 'brak odpowiedzi na czas',
  RATE_LIMIT: 'za dużo pytań naraz',
  REJECTED: 'odrzucone przez dostawcę, sprawdź klucz i środki',
  UNAVAILABLE: 'awaria lub brak połączenia',
  TRUNCATED: 'odpowiedź ucięta',
  REFUSED: 'model odmówił',
};

const PERIODS = [[1, 'Dziś'], [7, '7 dni'], [30, '30 dni']];
let usageDays = 7;

function dollars(amount) {
  // Jedno wywołanie kosztuje ułamek centa, więc małe kwoty mają więcej cyfr.
  const digits = amount > 0 && amount < 1 ? 4 : 2;
  return `${amount.toLocaleString('pl-PL', {minimumFractionDigits: digits, maximumFractionDigits: digits})} USD`;
}

function seconds(millis) {
  return `${(millis / 1000).toLocaleString('pl-PL', {maximumFractionDigits: 1})} s`;
}

async function showUsage() {
  const panel = section('zuzycie');
  if (!panel.hasChildNodes()) {
    panel.append(title('Zużycie AI'), el('div', {className: 'row', role: 'group', ariaLabel: 'Okres'},
      PERIODS.map(([days, text]) => {
        const button = el('button', {type: 'button', className: 'secondary', value: days}, text);
        button.addEventListener('click', () => {
          usageDays = days;
          showUsage();
        });
        return button;
      })), el('div', {className: 'stack'}));
  }
  panel.querySelectorAll('button').forEach(button => { button.ariaPressed = String(Number(button.value) === usageDays); });
  const days = usageDays;
  const status = alertLine();
  let parts = [status];
  try {
    parts = usageParts(await get(`/api/admin/model-usage?days=${days}`));
  } catch (error) {
    status.textContent = problem(error, {}, 'Nie udało się wczytać zużycia. Odśwież stronę.');
  }
  // Wolniejsza odpowiedź dla poprzedniego okresu nie może zastąpić nowszej.
  if (days === usageDays) {
    panel.lastElementChild.replaceChildren(...parts);
  }
}

function usageParts({tasks, failures}) {
  if (tasks.length === 0) {
    return [el('p', {}, 'W tym okresie nie było pytań do modeli.')];
  }
  const sum = key => tasks.reduce((total, task) => total + task[key], 0);
  const unpriced = tasks.filter(task => task.unpriced > 0).map(task => task.model);
  return [
    el('div', {className: 'card'},
      el('p', {}, el('strong', {}, dollars(sum('costUsd'))), `, wywołania: ${sum('calls')}, nieudane: ${sum('failures')}`),
      unpriced.length === 0 ? null : el('p', {className: 'warning'},
        `Koszt jest niepełny, bo brakuje ceny modelu: ${[...new Set(unpriced)].join(', ')}.`),
      el('ul', {className: 'items'}, tasks.map(task => el('li', {},
        el('div', {}, el('strong', {}, MODEL_TASKS[task.task] ?? task.task),
          el('p', {className: 'muted'}, `${task.model}, wywołania: ${task.calls}, nieudane: ${task.failures}`),
          el('p', {className: 'muted'}, (task.typicalMillis === null ? '' : `zwykle ${seconds(task.typicalMillis)}, `)
            + `najdłużej ${seconds(task.longestMillis)}`)),
        el('span', {}, task.unpriced === task.calls ? 'brak ceny' : dollars(task.costUsd)))))),
    failures.length === 0 ? '' : el('div', {className: 'card'}, el('h2', {}, 'Nieudane wywołania'),
      el('ul', {className: 'items'}, failures.map(failure => el('li', {},
        el('div', {}, el('strong', {}, MODEL_TASKS[failure.task] ?? failure.task),
          el('p', {className: 'muted'}, `${MODEL_FAILURES[failure.failure] ?? failure.failure}, ostatnio `
            + new Date(failure.lastAt).toLocaleString('pl-PL', {dateStyle: 'short', timeStyle: 'short'}))),
        el('span', {}, String(failure.calls)))))),
    el('p', {className: 'muted'}, 'Koszt to szacunek z tokenów i cen w konfiguracji. Dokładną kwotę pokazuje rachunek dostawcy.'),
  ];
}

/** Ekran dla osoby bez dostępu do planów. */
function showGate(heading, ...children) {
  document.querySelector('#loading').hidden = true;
  section('dostep').replaceChildren(title(heading), ...children);
  section('dostep').hidden = false;
}

/** Plany są dostępne dopiero dla zatwierdzonego konta. Pilnuje tego serwer, a strona tylko to pokazuje. */
async function showAccount() {
  const response = await fetch('/api/account');
  if (response.status === 401) {
    const status = alertLine();
    if (new URLSearchParams(location.search).get('login') === 'failed') {
      status.textContent = 'Logowanie się nie udało. Spróbuj ponownie.';
    }
    showGate('Zaplanuj posiłki i zakupy', status,
      el('p', {}, 'Napisz, na co masz ochotę. Ułożę plan na najbliższe dni i listę zakupów tak, żeby jak najmniej się zmarnowało.'),
      el('a', {className: 'button wide', href: '/oauth2/authorization/auth0'}, 'Zaloguj się lub zarejestruj'),
      el('p', {className: 'muted'}, 'Nowe konto musi najpierw zatwierdzić administrator.'));
    return;
  }
  if (response.status === 404) {
    // Konto usunięto w innej karcie albo na innym urządzeniu, a ta sesja jeszcze trwa.
    showGate('To konto zostało usunięte', el('p', {}, 'Wyloguj się, żeby zalogować się ponownie.'), logoutForm());
    return;
  }
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  const account = await response.json();
  if (account.status !== 'APPROVED') {
    const pending = account.status === 'PENDING';
    showGate(pending ? 'Konto czeka na zatwierdzenie' : 'Brak dostępu',
      el('p', {}, pending ? 'Administrator musi je zatwierdzić. Odśwież stronę później.'
        : 'Administrator nie przyznał temu kontu dostępu.'),
      logoutForm(), accountDeletion(account.admin));
    return;
  }
  user = account;
  document.querySelector('#loading').hidden = true;
  document.querySelector('#nav').hidden = false;
  showView(false);
  // Bez ocen i liczby oczekujących plan też działa, więc błąd nie zatrzymuje strony.
  loadRatings().catch(console.error);
  if (user.admin) {
    document.querySelector('#accounts-link').hidden = false;
    get('/api/admin/accounts').then(showWaiting).catch(console.error);
  }
}

showAccount().catch(error => {
  const status = alertLine();
  status.textContent = problem(error, {}, 'Nie udało się sprawdzić konta. Odśwież stronę.');
  showGate('Coś poszło nie tak', status);
});
