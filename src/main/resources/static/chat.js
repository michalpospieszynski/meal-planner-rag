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

const SESSION_PROBLEMS = {
  401: 'Sesja wygasła. Odśwież stronę i zaloguj się ponownie.',
  403: 'Brak dostępu. Odśwież stronę, żeby sprawdzić stan konta.',
};

const messages = document.querySelector('#messages');
const askForm = document.querySelector('#ask');
const askText = document.querySelector('#text');

/** Tworzy element. Dzieci to elementy albo teksty, a puste są pomijane. */
function el(tag, properties = {}, ...children) {
  const element = Object.assign(document.createElement(tag), properties);
  element.append(...children.flat().filter(child => child !== null && child !== undefined && child !== ''));
  return element;
}

function say(className, ...children) {
  const message = el('article', {className: `message ${className}`}, ...children);
  messages.append(message);
  message.scrollIntoView({block: 'start', behavior: 'smooth'});
  return message;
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
    headers: {'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken()},
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  return response;
}

async function post(path, body) {
  return (await send('POST', path, body)).json();
}

/**
 * Blokuje przycisk i pokazuje, co się dzieje, aż do końca pracy. Błąd opisuje słowami dla danej czynności.
 * Przy wymianie posiłku pisze obok niego, żeby strona nie uciekała na dół.
 */
async function busy(button, waiting, problems, work) {
  const meal = button.closest('.meal');
  const show = (className, text) => {
    const line = el('p', {className}, text);
    if (!meal) {
      return say('app', line);
    }
    meal.querySelector('.error')?.remove();
    meal.append(line);
    return line;
  };
  const status = show('muted', waiting);
  button.disabled = true;
  try {
    await work();
  } catch (error) {
    console.error(error);
    show('error', {...problems, ...SESSION_PROBLEMS}[error.status] ?? 'Coś poszło nie tak. Spróbuj ponownie za chwilę.');
  } finally {
    status.remove();
    button.disabled = false;
  }
}

askForm.addEventListener('submit', event => {
  event.preventDefault();
  const text = askText.value.trim();
  if (!text) {
    return;
  }
  say('user', text);
  busy(askForm.querySelector('button'), 'Czytam prośbę…', {}, async () => {
    showUnderstanding(await post('/api/plan-requests', {text}));
    askText.value = '';
  });
});

askText.addEventListener('keydown', event => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault();
    if (!askForm.querySelector('button').disabled) {
      askForm.requestSubmit();
    }
  }
});

function field(label, input) {
  return el('label', {}, label, input);
}

function select(name, options, selected) {
  return el('select', {name}, Object.entries(options).map(([value, text]) =>
    el('option', {value, selected: value === (selected ?? '')}, text)));
}

function choices(legend, name, options, selected) {
  return el('fieldset', {}, el('legend', {}, legend), el('div', {className: 'choices'},
    Object.entries(options).map(([value, text]) => el('label', {},
      el('input', {type: 'checkbox', name, value, checked: selected.includes(value)}), text))));
}

/** Odczyt prośby do poprawienia. Pytania o wykluczenia trzeba potwierdzić, żeby nie przeoczyć alergenu. */
function showUnderstanding({request, questions, usedPreferences}) {
  const mustConfirm = questions.some(question => ['EXCLUSIONS', 'DIET', 'TARGETS', 'MEALS'].includes(question.topic));
  const button = el('button', {}, 'Ułóż plan');
  const targets = el('fieldset', {});
  const form = el('form', {},
    el('h2', {}, 'Tak rozumiem prośbę'),
    usedPreferences ? el('p', {className: 'muted'}, 'Dodałem Twoje zapisane preferencje. W tym planie możesz je zmienić.') : null,
    questions.length === 0 ? null
      : el('ul', {className: 'warning'}, questions.map(question => el('li', {}, question.text))),
    el('div', {className: 'fields'},
      field('Ochota na', el('input', {name: 'query', value: request.query, required: true})),
      field('Dni', el('input', {name: 'days', type: 'number', min: 1, max: 7, required: true, value: request.days ?? ''})),
      field('Osoby', el('input', {name: 'people', type: 'number', min: 1, max: 20, required: true, value: request.people ?? ''})),
      field('Czas do (min)', el('input', {name: 'maxTimeMinutes', type: 'number', min: 1, value: request.maxTimeMinutes ?? ''})),
      field('Dieta', select('diet', DIETS, request.diet))),
    targets,
    choices('Posiłki', 'meals', MEALS, request.meals),
    choices('Bez alergenów', 'withoutAllergens', ALLERGENS, request.withoutAllergens),
    choices('Bez grup produktów', 'withoutGroups', GROUPS, request.withoutGroups),
    field('Bez składników (po przecinku)',
      el('input', {name: 'withoutIngredients', value: request.withoutIngredients.join(', ')})),
    mustConfirm ? el('label', {className: 'confirm'},
      el('input', {type: 'checkbox', required: true}), 'Odpowiedzi na pytania są już w formularzu') : null,
    el('p', {}, button));
  const showTargets = values => {
    const people = Math.min(form.people.valueAsNumber || 0, form.people.max);
    targets.hidden = people < 1;
    targets.replaceChildren(el('legend', {}, 'Cel kcal na dzień, puste oznacza zwykłą porcję'),
      el('div', {className: 'fields'}, Array.from({length: people}, (_, person) => field(`Osoba ${person + 1}`,
        el('input', {name: 'energyKcal', type: 'number', min: 1000, max: 5000, value: values[person] ?? ''})))));
  };
  showTargets(request.targets.map(target => target.energyKcal));
  form.people.addEventListener('input', () => showTargets(new FormData(form).getAll('energyKcal')));
  form.addEventListener('submit', event => {
    event.preventDefault();
    const plan = readPlanRequest(new FormData(form));
    if (plan.meals.length === 0) {
      say('app error', el('p', {}, 'Zaznacz co najmniej jeden posiłek.'));
      return;
    }
    busy(button, 'Układam plan…', {
      400: 'Nie znam któregoś z wykluczonych składników albo pole ma złą wartość. Popraw formularz.',
      422: 'Nie da się ułożyć takiego planu z obecnych przepisów. Zmniejsz liczbę dni albo wykluczeń.',
    }, async () => showPlan(plan, await post('/api/plans', plan)));
  });
  say('app', form);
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
    targets: data.getAll('energyKcal').map(energyKcal => energyKcal ? {energyKcal: Number(energyKcal)} : null),
  };
}

function number(value, digits = 0) {
  return value.toLocaleString('pl-PL', {maximumFractionDigits: digits});
}

function amount(value, unit) {
  return `${number(value, unit === 'PIECE' ? 2 : 0)} ${UNITS[unit]}`;
}

function nutritionText(nutrition) {
  return `${number(nutrition.energyKcal)} kcal, białko ${number(nutrition.protein)} g, tłuszcz ${number(nutrition.fat)} g, `
      + `węglowodany ${number(nutrition.carbohydrates)} g, błonnik ${number(nutrition.fibre)} g`;
}

/** Po jednym wierszu na osobę, a jeden wspólny, gdy wszyscy jedzą to samo. `portions` pomija się dla całego dnia. */
function peopleNutrition(people, portions) {
  const line = (label, person) => el('p', {className: 'muted'}, label
    + (portions && portions[person] !== 1 ? `porcja × ${number(portions[person], 2)}, ` : '')
    + (people === null ? 'brak wartości odżywczych' : nutritionText(people[person])));
  const lines = portions ?? people;
  if (lines === null) {
    return line('', 0);
  }
  const same = lines.every(value => JSON.stringify(value) === JSON.stringify(lines[0]));
  return same ? line('Na osobę: ', 0) : lines.map((_, person) => line(`Osoba ${person + 1}: `, person));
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

function list(title, items) {
  return items.length === 0 ? null : el('section', {}, el('h3', {}, title), el('ul', {}, items.map(item => el('li', {}, item))));
}

function showPlan(request, plan) {
  const card = say('app');
  renderPlan(card, request, plan, []);
}

/** `rejected` to przepisy już wymienione, żeby kolejna wymiana ich nie proponowała. */
function renderPlan(card, request, plan, rejected) {
  const stores = plan.secondStore === null ? STORES[plan.store] : `${STORES[plan.store]} i ${STORES[plan.secondStore]}`;
  const stock = items => items.map(item => `${item.ingredient}: ${amount(item.amount, item.unit)}`);
  card.replaceChildren(
    el('h2', {}, `Plan, zakupy: ${stores}`),
    plan.secondStore === null ? '' : el('p', {className: 'warning'}, 'Jeden sklep nie wystarcza na ten plan.'),
    ...plan.nutrition.map(day => el('section', {},
      el('h3', {}, `Dzień ${day.day}`),
      peopleNutrition(day.people),
      micronutrientsView(day.micronutrients),
      plan.meals.filter(meal => meal.day === day.day).map(meal =>
        mealView(card, request, plan, rejected, meal, day.meals[meal.type])))),
    el('div', {className: 'lists'},
      list('Zakupy', plan.shoppingList.map(({product, packages}) =>
        `${product.name}: ${packages} × ${amount(product.packageAmount, product.packageUnit)}`
        + (plan.secondStore === null ? '' : ` (${STORES[product.store]})`))),
      list('Resztki do zużycia', stock(plan.leftovers)),
      list('Zostaje w spiżarni', stock(plan.pantry)),
      list('Wspólne produkty', plan.sharedProducts.map(item => `${item.ingredient}: ${item.recipes.join(', ')}`))),
    el('p', {className: 'muted'}, 'Wartości odżywcze to szacunek, a nie porada dietetyczna.'));
}

function mealView(card, request, plan, rejected, meal, nutrition) {
  const {recipe} = meal;
  const factor = meal.portions.reduce((sum, portion) => sum + portion, 0) / recipe.servings;
  const swapButton = el('button', {className: 'secondary', type: 'button', ariaLabel: `Wymień: ${recipe.title}`}, 'Wymień');
  swapButton.addEventListener('click', () => busy(swapButton, 'Szukam innego dania…', {
    409: 'Jeden z przepisów nie pasuje już do prośby. Ułóż plan od nowa.',
    422: 'Nie ma innego przepisu, który pasuje w to miejsce.',
  }, async () => {
    const newRejected = [...rejected, recipe.id];
    const changed = await post('/api/plans/swaps', {
      request,
      store: plan.store,
      meals: plan.meals.map(({day, type, recipe: {id}}) => ({day, type, recipeId: id})),
      swap: {day: meal.day, type: meal.type},
      rejectedRecipeIds: rejected,
    });
    renderPlan(card, request, changed, newRejected);
    card.querySelector(`[data-place="${meal.day}-${meal.type}"] button`).focus();
  }));
  const view = el('div', {className: 'meal'},
    el('div', {className: 'meal-head'}, el('span', {}, `${MEALS[meal.type]}: `, el('strong', {}, recipe.title)), swapButton),
    el('p', {className: 'muted'}, `${recipe.totalTimeMinutes} min`),
    ratingButtons(recipe.id, recipe.title),
    peopleNutrition(nutrition.people, meal.portions),
    meal.warnings.map(warning => el('p', {className: 'warning'},
      `Sprawdź etykietę, ${warning.ingredient} może zawierać: ${warning.allergens.map(name => ALLERGENS[name]).join(', ')}`)),
    el('details', {}, el('summary', {}, `Składniki dla ${request.people} os. i przygotowanie`),
      el('ul', {}, recipe.ingredients.map(item => el('li', {}, `${item.name}: ${amount(item.amount * factor, item.unit)}`))),
      el('p', {}, recipe.instructions)));
  view.dataset.place = `${meal.day}-${meal.type}`;
  return view;
}

/** Ocena zalogowanej osoby według id przepisu: true to plus, false to minus, a brak wpisu to brak oceny. */
const ratings = new Map();

async function loadRatings() {
  const response = await fetch('/api/ratings');
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  const saved = await response.json();
  ratings.clear();
  saved.forEach(({recipeId, liked}) => ratings.set(recipeId, liked));
  return saved;
}

/** Ponowne kliknięcie wciśniętego przycisku usuwa ocenę. */
function ratingButtons(recipeId, title) {
  const status = el('p', {className: 'error', role: 'alert'});
  const buttons = [[true, 'Lubię'], [false, 'Nie lubię']].map(([liked, text]) => {
    const button = el('button', {type: 'button', className: 'secondary', ariaLabel: `${text}: ${title}`}, text);
    button.addEventListener('click', () => rate(liked));
    return button;
  });
  const showRating = () => {
    buttons[0].ariaPressed = String(ratings.get(recipeId) === true);
    buttons[1].ariaPressed = String(ratings.get(recipeId) === false);
  };
  const rate = async liked => {
    const remove = ratings.get(recipeId) === liked;
    status.textContent = '';
    buttons.forEach(button => { button.disabled = true; });
    try {
      if (remove) {
        await send('DELETE', `/api/ratings/${recipeId}`);
        ratings.delete(recipeId);
      } else {
        await send('PUT', `/api/ratings/${recipeId}`, {liked});
        ratings.set(recipeId, liked);
      }
    } catch (error) {
      console.error(error);
      status.textContent = {404: 'Tego przepisu już nie ma.', ...SESSION_PROBLEMS}[error.status]
        ?? 'Nie udało się zapisać oceny. Spróbuj ponownie.';
    } finally {
      buttons.forEach(button => { button.disabled = false; });
      showRating();
      buttons[liked ? 0 : 1].focus();
    }
  };
  showRating();
  return el('div', {className: 'rating'}, buttons, status);
}

/** Lista ocen, bo danie z minusem może się już nie pojawić w planie, a ocenę trzeba móc cofnąć. */
function ratingsView(saved) {
  return el('details', {}, el('summary', {}, `Ocenione dania (${saved.length})`),
    el('p', {className: 'muted'}, 'Dania ocenisz w gotowym planie. Lubiane proponuję częściej, a nielubiane tylko, gdy nie ma innych.'),
    saved.length === 0 ? null
      : el('ul', {}, saved.map(({recipeId, title}) => el('li', {}, el('span', {}, title), ratingButtons(recipeId, title)))));
}

const ACCOUNT_STATUSES = {PENDING: 'czeka na decyzję', APPROVED: 'ma dostęp', REJECTED: 'bez dostępu'};
const DECISIONS = {
  PENDING: [['APPROVED', 'Zatwierdź'], ['REJECTED', 'Odrzuć']],
  APPROVED: [['REJECTED', 'Odbierz dostęp']],
  REJECTED: [['APPROVED', 'Zatwierdź']],
};

/** Przycisk pokazuje, ile osób czeka, bo powiadomień nie ma. */
function accountsButton(ownId) {
  const panel = document.querySelector('#accounts');
  const button = panelButton('Konta', panel, () => refresh());
  const refresh = async error => {
    const problem = error ? el('p', {className: 'error', role: 'alert'}, error) : '';
    try {
      const response = await fetch('/api/admin/accounts');
      if (!response.ok) {
        throw new ApiError(response.status);
      }
      const accounts = await response.json();
      const waiting = accounts.filter(account => account.status === 'PENDING').length;
      button.textContent = waiting === 0 ? 'Konta' : `Konta (czeka: ${waiting})`;
      panel.replaceChildren(el('h2', {tabIndex: -1}, 'Konta'), problem,
        el('ul', {}, accounts.map(account => accountItem(account, account.id === ownId, refresh))));
    } catch (failure) {
      console.error(failure);
      panel.replaceChildren(el('h2', {tabIndex: -1}, 'Konta'),
        el('p', {className: 'error', role: 'alert'}, SESSION_PROBLEMS[failure.status] ?? 'Nie udało się wczytać kont. Odśwież stronę.'));
    }
  };
  refresh();
  return button;
}

/** Przycisk, który pokazuje i chowa część strony. `load` wczytuje ją przy każdym pokazaniu. */
function panelButton(text, panel, load) {
  const button = el('button', {type: 'button', className: 'secondary'}, text);
  button.setAttribute('aria-controls', panel.id);
  button.setAttribute('aria-expanded', 'false');
  button.addEventListener('click', () => {
    panel.hidden = !panel.hidden;
    button.setAttribute('aria-expanded', String(!panel.hidden));
    if (!panel.hidden) {
      load();
    }
  });
  return button;
}

/** Rozwijany opis z przyciskiem, żeby nie usunąć konta jednym przypadkowym kliknięciem. */
function accountDeletion(admin) {
  const button = el('button', {type: 'button', className: 'danger'}, 'Usuń konto na zawsze');
  const status = el('p', {className: 'error', role: 'alert'});
  button.addEventListener('click', async () => {
    button.disabled = true;
    status.textContent = '';
    try {
      await send('DELETE', '/api/account');
      // Wylogowanie kończy też sesję w Auth0. Bez tego strona działałaby dalej bez konta.
      document.querySelector('#account form').submit();
    } catch (error) {
      console.error(error);
      status.textContent = SESSION_PROBLEMS[error.status] ?? 'Nie udało się usunąć konta. Spróbuj ponownie.';
      button.disabled = false;
    }
  });
  return el('details', {}, el('summary', {}, 'Usuń konto'),
    el('p', {}, 'Usunę z aplikacji Twoje konto, preferencje z alergenami, oceny dań i własne przepisy. Nie da się tego cofnąć.'),
    el('p', {}, 'Nazwy składników z Twoich przepisów zostaną we wspólnym słowniku, bez informacji, kto je dodał. '
      + 'Konto w Auth0, którym się logujesz, też zostanie. '
      + (admin ? 'Po ponownym zalogowaniu powstanie nowe, puste konto administratora.'
        : 'Po ponownym zalogowaniu powstanie nowe, puste konto, które musi zatwierdzić administrator.')),
    status, button);
}

function preferencesButton(admin) {
  const panel = document.querySelector('#preferences');
  return panelButton('Preferencje', panel, async () => {
    panel.replaceChildren(el('h2', {}, 'Preferencje'), el('p', {className: 'muted'}, 'Wczytuję…'));
    try {
      const response = await fetch('/api/preferences');
      if (!response.ok) {
        throw new ApiError(response.status);
      }
      const saved = await loadRatings();
      panel.replaceChildren(preferencesForm(await response.json()), ratingsView(saved), accountDeletion(admin));
    } catch (error) {
      console.error(error);
      panel.replaceChildren(el('h2', {}, 'Preferencje'),
        el('p', {className: 'error', role: 'alert'}, SESSION_PROBLEMS[error.status] ?? 'Nie udało się wczytać preferencji.'),
        accountDeletion(admin));
    }
  });
}

/** Alergeny można zaznaczyć dopiero po zgodzie, a jej wycofanie je usuwa. */
function preferencesForm(saved) {
  const allergens = choices('Bez alergenów', 'withoutAllergens', ALLERGENS, saved.withoutAllergens);
  const consent = el('input', {type: 'checkbox', name: 'allergenConsent', checked: saved.allergenConsent});
  const button = el('button', {}, 'Zapisz');
  const status = el('p', {role: 'status'});
  const form = el('form', {},
    el('h2', {}, 'Preferencje'),
    el('p', {className: 'muted'}, 'Dodam je do każdej prośby o plan. Przed ułożeniem planu zobaczysz je w formularzu.'),
    el('div', {className: 'fields'},
      field('Osoby', el('input', {name: 'people', type: 'number', min: 1, max: 20, value: saved.people ?? ''})),
      field('Dieta', select('diet', DIETS, saved.diet))),
    choices('Bez grup produktów', 'withoutGroups', GROUPS, saved.withoutGroups),
    field('Bez składników (po przecinku)',
      el('input', {name: 'withoutIngredients', value: saved.withoutIngredients.join(', ')})),
    el('label', {className: 'confirm'}, consent,
      'Zgadzam się na zapisanie moich alergenów, które mogą być danymi o zdrowiu. Służą tylko do układania planów. '
      + 'Zgodę mogę wycofać w tym miejscu, a wtedy zostaną usunięte.'),
    allergens,
    status,
    el('p', {}, button));
  const showConsent = () => {
    allergens.disabled = !consent.checked;
    if (!consent.checked) {
      allergens.querySelectorAll('input').forEach(input => { input.checked = false; });
    }
  };
  showConsent();
  consent.addEventListener('change', showConsent);
  form.addEventListener('input', () => { status.textContent = ''; });
  form.addEventListener('submit', async event => {
    event.preventDefault();
    const {people, diet, withoutGroups, withoutIngredients, withoutAllergens} = readPlanRequest(new FormData(form));
    button.disabled = true;
    try {
      await send('PUT', '/api/preferences',
        {people, diet, withoutGroups, withoutIngredients, withoutAllergens, allergenConsent: consent.checked});
      status.className = 'muted';
      status.textContent = 'Zapisano.';
    } catch (error) {
      console.error(error);
      status.className = 'error';
      status.textContent = {400: 'Nie zapisano. Nie znam któregoś ze składników.', ...SESSION_PROBLEMS}[error.status]
        ?? 'Nie udało się zapisać. Spróbuj ponownie.';
    } finally {
      button.disabled = false;
    }
  });
  return form;
}

function accountItem(account, own, refresh) {
  const label = account.name ?? account.email ?? 'Bez nazwy';
  const buttons = own ? [] : DECISIONS[account.status].map(([status, text]) => {
    const button = el('button', {type: 'button', className: 'secondary'}, text);
    button.setAttribute('aria-label', `${text}: ${label}`);
    button.addEventListener('click', async () => {
      buttons.forEach(other => { other.disabled = true; });
      try {
        await send('PUT', `/api/admin/accounts/${account.id}/status`, {status});
        await refresh();
        // Kliknięty przycisk zniknął, więc klawiatura wraca na początek listy.
        document.querySelector('#accounts h2').focus();
      } catch (error) {
        console.error(error);
        await refresh(SESSION_PROBLEMS[error.status] ?? 'Nie udało się zmienić dostępu. Spróbuj ponownie.');
      }
    });
    return button;
  });
  return el('li', {},
    el('div', {}, el('strong', {}, label), own ? ' (Ty)' : '',
      el('p', {className: 'muted'}, `${account.email ?? 'bez adresu'}, od ${new Date(account.createdAt).toLocaleDateString('pl-PL')}, ${ACCOUNT_STATUSES[account.status]}`),
      account.emailVerified ? '' : el('p', {className: 'warning'}, 'Adres niepotwierdzony: to może być ktoś inny.')),
    buttons);
}

/** Rozmowa jest dostępna dopiero dla zatwierdzonego konta. Pilnuje tego serwer, a strona tylko to pokazuje. */
function logoutForm() {
  return el('form', {method: 'post', action: '/logout'},
    el('input', {type: 'hidden', name: '_csrf', value: csrfToken()}),
    el('button', {className: 'secondary'}, 'Wyloguj'));
}

async function showAccount() {
  const response = await fetch('/api/account');
  if (response.status === 401) {
    if (new URLSearchParams(location.search).get('login') === 'failed') {
      say('app error', el('p', {}, 'Logowanie się nie udało. Spróbuj ponownie.'));
    }
    say('app', el('p', {}, 'Zaloguj się, żeby układać plany. Nowe konto musi najpierw zatwierdzić administrator.'),
      el('p', {}, el('a', {className: 'button', href: '/oauth2/authorization/auth0'}, 'Zaloguj się lub zarejestruj')));
    return;
  }
  if (response.status === 404) {
    // Konto usunięto w innej karcie albo na innym urządzeniu, a ta sesja jeszcze trwa.
    document.querySelector('#account').replaceChildren(logoutForm());
    say('app', el('p', {}, 'To konto zostało usunięte. Wyloguj się, żeby zalogować się ponownie.'));
    return;
  }
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  const {id, name, email, status, admin} = await response.json();
  document.querySelector('#account').replaceChildren(el('span', {}, name ?? email ?? 'Zalogowano'),
    status === 'APPROVED' ? preferencesButton(admin) : '',
    admin ? accountsButton(id) : '',
    logoutForm());
  if (status === 'APPROVED') {
    document.querySelector('#intro').hidden = false;
    askForm.hidden = false;
    // Bez ocen plan też działa, więc błąd nie zatrzymuje strony.
    loadRatings().catch(console.error);
  } else {
    say('app', el('p', {}, status === 'PENDING'
      ? 'Konto czeka na zatwierdzenie przez administratora. Odśwież stronę później.'
      : 'Administrator nie przyznał temu kontu dostępu.'), accountDeletion(admin));
  }
}

showAccount().catch(error => {
  console.error(error);
  say('app error', el('p', {}, 'Nie udało się sprawdzić konta. Odśwież stronę.'));
});
