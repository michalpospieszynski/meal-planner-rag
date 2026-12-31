# Meal Planner RAG

A retrieval-augmented meal planner: it stores recipes and builds a multi-day meal plan
that respects dietary constraints, using only recipes that exist in the database.

> **Status:** early development. A local web page turns a plain sentence into a meal plan with a shopping list; users sign in through Auth0 and an administrator must approve each account.

## Planned design
- **Hard constraints in SQL and code**, not in the prompt (search filters are done)
- **Hybrid retrieval**: pgvector and PostgreSQL full-text search, merged with Reciprocal Rank Fusion
- **Reranking**: several rerankers compared on the same test set
- **Validated output**: every plan is checked in code before it is returned
- **Less food waste**: plans aim to use up whole packages bought at Lidl and Biedronka
- **Recipe import from photos, PDFs and links**, with follow-up questions about missing details
- **User accounts** with private recipes and preferences, usable from a phone
- **Deployed on a VPS** with Docker
- **Measured quality**: retrieval and generation evaluated separately

## Stack
Java 25, Spring Boot 4.2, Spring AI 2.1, PostgreSQL 19 + pgvector, Testcontainers

## Running locally
Requires Docker, [Ollama](https://ollama.com) and JDK 25, with `JAVA_HOME` pointing to it.

```
ollama pull bge-m3
ollama pull gemma4:e4b
docker compose up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-login
```

The `local-login` profile signs in a fixed test user and listens on 127.0.0.1 only. For real sign-in use the `auth0` profile, configured as described in [`docs/logowanie.md`](docs/logowanie.md) (in Polish). Without either profile nobody can get in.

Load the sample recipes from `data/recipes.json`, ingredient allergens from `data/ingredients.json`, nutrition values from `data/nutrition.json` and shop products from `data/products.json` (safe to run again: recipes are updated by `key`, only unknown allergens are filled in, and the product and nutrition tables are replaced):

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=import
```

After changing the embedding model or the text used for embeddings, update the outdated ones:

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=reindex
```

After starting the application, open http://localhost:8080 and describe the plan you want in Polish. The page shows how the request was understood, builds the plan after you confirm it, and lets you swap single meals. Health check: http://localhost:8080/actuator/health.
The database listens on `localhost:5433`, so it does not clash with a local PostgreSQL on 5432.

Recipes added through the API are private: only their owner finds them in search, plans or by ID. Imported recipes are shared.

Endpoints: `POST /api/recipes`, `GET /api/recipes/{id}`, `GET /api/recipes/{id}/nutrition`, `GET /api/recipes/search?query=...` (optional filters: `withoutAllergens`, `withoutIngredients`, `maxTimeMinutes`, `mealType`, `withoutGroups`, `diet`, `onlyOwnRecipes`), `GET` and `PUT /api/preferences`, `GET /api/ratings`, `PUT` and `DELETE /api/ratings/{recipeId}`, `DELETE /api/account`, `GET /api/ingredients`, `PUT /api/ingredients/{id}/allergens`, `PUT /api/ingredients/{id}/possible-allergens`, `PUT /api/ingredients/{id}/food-groups`, `PUT /api/ingredients/{id}/aliases/{alias}`, `GET /api/ingredients/recognitions`, `POST /api/ingredients/{id}/recognition` and `PUT /api/ingredients/{id}/recognition/separate`. `POST /api/plans` builds a meal plan with shopping from a single store, or from two only when no single store is enough. It uses up what you already have (`pantry`) first and returns the shopping list, leftovers and what goes to the pantry. Ingredients that neither store sells do not hide a recipe: they are listed in `buyElsewhere` with the amount from the recipe. Recipes added by the user get a small bonus, and `onlyOwnRecipes` limits the plan to them. Ingredient recognition uses a paid Anthropic model and is off by default. `GET /api/admin/accounts` and `PUT /api/admin/accounts/{id}/status` let the administrator approve accounts and revoke access. Only the administrator can change ingredients or run ingredient recognition; other approved users can list ingredients. Every endpoint except the health check needs a signed-in, approved account ([ADR 0009](docs/adr/0009-logowanie-przez-auth0.md)), and requests that change data need the `XSRF-TOKEN` cookie value in the `X-XSRF-TOKEN` header.

Plans have breakfast, lunch and dinner by default. A snack is planned only on request: add `"SNACK"` to `meals`, or write e.g. "z przekąską" or "4 posiłki" in the sentence.

Each day also lists eight vitamins and minerals (`micronutrients`) next to the EU daily reference intake. They are informational only and never influence which recipes are chosen. When an ingredient has no known value, it is named and the amount means "at least".

Every plan includes `nutrition`: estimated energy, protein, fat, carbohydrates (without fibre) and fibre per person for each day and meal. Values come from raw ingredients, so treat them as an estimate, not dietary advice. When a value of any ingredient is unknown, the sum is `null` and `missingIngredients` names it. Add `"targets": [{"energyKcal": 1700}, {"energyKcal": 2500}]`, one entry per person (`null` for a person without a target, optionally `protein` and `fibre` minimums in grams), to give everyone their own portion of the shared meals and prefer recipes that reach the daily targets; without it nutrition does not affect the plan.

`POST /api/plan-requests` reads a request written as a plain sentence, e.g. `{"text": "Obiady na 3 dni dla dwóch osób, bez soi"}`. It returns `request`, ready to be sent to `POST /api/plans`, and `questions` about anything missing or unclear. A local model (`gemma4:e4b`) only copies the user's words; code maps them to allergens, food groups and ingredients, and asks when it cannot or when the model skipped an allergen mentioned in the text. Daily energy targets such as "1700 kcal i 2500 kcal" are read by code, not by the model.

`POST /api/recipe-drafts` reads a recipe pasted as text, e.g. `{"text": "Omlet\n2 jajka\n1 łyżka mleka\n..."}`. It returns the recipe fields and `questions` about anything missing or unclear, and saves nothing. The model only copies fragments of the text; code checks that they are really there and converts them to grams, millilitres or pieces. `POST /api/recipe-drafts/from-link` does the same for a web page, e.g. `{"url": "https://..."}`; it connects only to public addresses over HTTPS. `POST /api/recipe-drafts/from-file` accepts a JPEG, PNG or PDF up to 10 MB in the multipart field `file`. The file is not stored. Text is taken straight from a PDF that has it; photos and scans are transcribed by the model, so the draft always asks the user to compare it with the image. It returns a list, because one photo may show several recipes. On the page, "Dodaj przepis" shows each draft next to the photo; nothing is saved until you correct and confirm it.

`POST /api/plans/swaps` replaces one meal in a plan, keeps the others and the main store, and recalculates the shopping. The plan is not stored, so the request carries the original request, the meals and the place to change; `rejectedRecipeIds` lists recipes not to be proposed again.

`POST /api/plans/shopping-list/pdf` turns a shopping list into a printable A4 PDF. The plan is not stored, so the page sends the list it shows.

`POST /api/plan-descriptions` describes a finished plan in a few sentences. Code rejects a description that mentions a recipe outside the plan, an ingredient missing from a dish it names, digits, or health and allergy claims. After one retry the plan is returned without a description.

Example plan request (`days` up to 7, `people` up to 20; `meals` defaults to all three and accepts the same filters as search):

```
POST /api/plans
{"query": "szybkie dania z warzywami", "days": 3, "people": 2, "meals": ["LUNCH", "DINNER"], "withoutAllergens": ["MILK"],
 "pantry": [{"ingredient": "ryż", "amount": 500, "unit": "GRAM"}]}
```

Tests (`./mvnw verify`) start their own temporary database, so they need Docker, but not Ollama.

## Results
Full-text search with Polish stemming, vector search (`bge-m3`), both merged with RRF, and reranking with two local models, measured on 2026-12-31 with 70 recipes and 18 held-out queries that have a matching recipe.

| Variant | Recall@20 | nDCG@10 | MRR@10 | p95 latency |
|---|---|---|---|---|
| Full-text + SQL filters | 0.722 | 0.705 | 0.722 | 4 ms |
| Vector + SQL filters | 0.838 | 0.772 | 0.806 | 26 ms |
| Hybrid (RRF) + SQL filters | 0.847 | 0.822 | 0.852 | 37 ms |
| Hybrid + SQL filters + reranker `d1:3b` | 0.847 | 0.868 | 0.944 | 1415 ms (RTX 3060) |
| Hybrid + SQL filters + reranker `polish-reranker-roberta-v3` | 0.847 | 0.824 | 0.906 | 4472 ms (CPU) |

SQL filters reject recipes that break an allergen, ingredient, food group, diet, time or meal constraint. In an earlier run with 60 recipes, on the development queries, the first filters raised nDCG@10 of vector search by 0.131 (95% bootstrap interval 0.065 to 0.208), and food groups and diets by another 0.046 (0.002 to 0.112). The constraints were read from the queries by hand, so these figures assume perfect extraction, which a model will have to do later.

Vector search is the default: hybrid search is ahead on the held-out queries but ties with it on the development queries (nDCG@10 difference 0.000, 95% interval -0.013 to 0.015), and variants are chosen on the development queries only. With filters, full-text search scores lower on the development queries (nDCG@10 -0.118, 95% interval -0.213 to -0.043) and finds nothing for vague requests, but it is faster because it needs no query embedding.

Reranking is off by default ([ADR 0007](docs/adr/0007-reranker-domyslnie-wylaczony.md)). On the development queries `d1:3b` raises nDCG@10 from 0.785 to 0.808 and the Polish cross-encoder to 0.813, but both 95% intervals of the difference (-0.035 to 0.084 and -0.052 to 0.109) include zero. Both help vague requests (0.178 to 0.356 and 0.328 over all 8 of them) and hurt negations (0.960 to 0.879 and 0.882). They are also slow: scoring 20 recipes on a CPU takes about 34 s with `d1:3b` and 2.4 s with the cross-encoder.

With filtered vector search, simple queries (nDCG@10 0.970) and negations (0.898) work well, but vague requests (0.182) do not. Those figures cover all queries of a given type, not only the held-out ones. The recipe set is small, so Recall@20 is optimistic. Queries and grades were drafted by Claude and approved by the author. Full reports: [full-text](evaluation/reports/full-text.md), [vector](evaluation/reports/vector-bge-m3.md), [hybrid](evaluation/reports/hybrid-bge-m3.md), [hybrid with `d1:3b`](evaluation/reports/hybrid-bge-m3-rerank-d1-3b.md), [hybrid with the cross-encoder](evaluation/reports/hybrid-bge-m3-rerank-polish-reranker-roberta-v3.md), [vector with `d1:3b`](evaluation/reports/vector-bge-m3-rerank-d1-3b.md).

Replacing `bge-m3` with `qwen3-embedding:0.6b`, or adding ingredient names to the embedded text, made no difference beyond noise in an earlier run with 60 recipes and no filters (at most 0.010 nDCG@10 on the development queries), so the simplest variant stays.

Run the evaluation (it uses a separate database schema, so your data stays untouched):

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate,full-text
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate,hybrid,rerank
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate,hybrid,cross-encoder
```

The `rerank` profile needs `ollama pull d1:3b` (3.7 GB). The `cross-encoder` profile needs `docker compose --profile rerank up -d`, which downloads about 2 GB on first use.

## Data
Product data in `data/products.json` contains information from [Open Food Facts](https://world.openfoodfacts.org), available under the [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/). Nutrition values come from USDA FoodData Central (public domain) and, for two ingredients, from Open Food Facts. See [`data/README.md`](data/README.md).

## Documentation
Design notes (in Polish) are in [`docs/`](docs/).
