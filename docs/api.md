# API

Every endpoint except `GET /actuator/health` needs a signed-in account approved by the administrator
([ADR 0009](adr/0009-logowanie-przez-auth0.md)); the two account endpoints work before approval too. Requests that change data
must send the value of the `XSRF-TOKEN` cookie in the `X-XSRF-TOKEN` header. After 50 AI requests or 20 saved recipes in a day
the server answers 429.

## Plans
| Endpoint | What it does |
|---|---|
| `POST /api/plan-requests` | reads a sentence and returns `request`, ready for `POST /api/plans`, and `questions` |
| `POST /api/plans` | builds the plan, the shopping list and the leftovers |
| `POST /api/plans/swaps` | replaces one meal and recalculates the shopping |
| `POST /api/plans/shopping-list/pdf` | turns a shopping list into a printable A4 PDF |
| `POST /api/plan-descriptions` | describes a finished plan in a few sentences |
| `GET /api/saved-plans`, `GET`, `PUT`, `DELETE /api/saved-plans/{id}` | the user's favourite plans |

```
POST /api/plans
{"query": "szybkie dania z warzywami", "days": 3, "people": 2, "meals": ["LUNCH", "DINNER"], "withoutAllergens": ["MILK"],
 "pantry": [{"ingredient": "ryż", "amount": 500, "unit": "GRAM"}]}
```

- `days` up to 7, `people` up to 20. `meals` defaults to breakfast, lunch and dinner; add `"SNACK"` for a fourth meal.
- The filters are the same as in recipe search.
- `pantry` is used up first. Shopping comes from one store, or from two only when no single store is enough. Ingredients that
  neither store sells do not hide a recipe: `buyElsewhere` lists them with the amount from the recipe.
- `"targets": [{"energyKcal": 1700}, {"energyKcal": 2500}]`, one entry per person, gives everyone their own portion of the
  shared meals. Use `null` for a person without a target; `protein` and `fibre` are optional minimums in grams. Without targets
  nutrition does not affect the plan.
- `nutrition` holds estimated energy, protein, fat, carbohydrates (without fibre) and fibre per person, day and meal. When a
  value of any ingredient is unknown, the sum is `null` and `missingIngredients` names it.
- `micronutrients` lists eight vitamins and minerals next to the EU daily reference intake. They never influence the choice of
  recipes.
- Building a plan stores nothing. A swap therefore carries the original request, the meals and the place to change, and
  `rejectedRecipeIds` lists recipes not to propose again.
- `PUT /api/saved-plans/{id}` takes a plan exactly as `POST /api/plans` returned it. The client picks the UUID, so a repeated
  request does not create a second plan. Without consent to store allergens every meal comes back with `"warnings": null`.
  One account keeps up to 50 plans ([ADR 0013](adr/0013-ulubiony-plan-jako-pelna-kopia.md)).
- A description is rejected when it mentions a recipe outside the plan, an ingredient missing from a dish it names, digits, or
  health and allergy claims. After one retry the plan stays without a description.

## Recipes
| Endpoint | What it does |
|---|---|
| `POST /api/recipe-drafts` | reads a recipe pasted as `{"text": "..."}` |
| `POST /api/recipe-drafts/from-link` | reads a web page, `{"url": "https://..."}` |
| `POST /api/recipe-drafts/from-file` | reads a JPEG, PNG or PDF up to 10 MB from the multipart field `file` |
| `POST /api/recipes` | saves a recipe, private to its owner |
| `GET /api/recipes/{id}`, `GET /api/recipes/{id}/nutrition` | one recipe and its nutrition |
| `GET /api/recipes/search?query=...` | search with optional filters |

- Search filters: `withoutAllergens`, `withoutIngredients`, `withoutGroups`, `diet`, `maxTimeMinutes`, `mealType`, `onlyOwnRecipes`.
- Drafts save nothing. They return the recipe fields and `questions` about anything missing or unclear.
- A link is fetched only over HTTPS and only from public addresses.
- Files are not stored. Text comes straight from a PDF that has it; the model transcribes photos and scans. The result is a list,
  because one photo may show several recipes.

## Account
| Endpoint | What it does |
|---|---|
| `GET`, `DELETE /api/account` | own account; deleting it removes the user's data |
| `GET`, `PUT /api/preferences` | people, daily calories, diet, exclusions, allergens |
| `GET /api/ratings`, `PUT`, `DELETE /api/ratings/{recipeId}` | liked and disliked recipes |
| `GET /api/ingredients` | the shared ingredient list |

## Administrator
| Endpoint | What it does |
|---|---|
| `GET /api/admin/accounts`, `PUT /api/admin/accounts/{id}/status` | approve accounts and revoke access |
| `GET /api/admin/model-usage?days=7` | cost, time and failures of model calls |
| `PUT /api/ingredients/{id}/allergens`, `.../possible-allergens`, `.../food-groups`, `.../aliases/{alias}` | correct an ingredient |
| `GET /api/ingredients/recognitions`, `POST /api/ingredients/{id}/recognition`, `PUT .../recognition/separate` | match a new name with a known ingredient (paid model, off by default) |
