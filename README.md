# Meal Planner RAG

Write what you want to eat in one sentence and get a meal plan for the next days with a shopping list. Every dish comes from a
recipe stored in the database, and shopping is matched to real packages from Lidl or Biedronka so that less food is wasted.

The interface is in Polish. The application runs on a VPS; accounts are approved by hand.

![Demo: a sentence becomes a three-day plan with a shopping list, one meal is swapped, and a recipe is read from a photo](docs/images/demo.gif)

*Recorded on sample data, with waiting times cut. Reading a request takes about a second, a recipe from a photo about eight.*

## What it does
- **Plans from a sentence**, e.g. "Plan posiłków na 3 dni dla dwóch osób, 1700 i 2500 kcal, bez orzechów" (a three-day plan for
  two people, 1700 and 2500 kcal, no nuts). You confirm how it was understood before anything is planned.
- **Shopping from one store** whenever one is enough, as a list or a printable PDF.
- **Separate portions** for people with different calorie targets, one-click swaps of a meal, likes and dislikes.
- **Your own recipes** from text, a link, a photo or a PDF. The page asks about what is missing and marks what AI estimated.
- **Accounts** with private recipes, preferences and favourite plans, usable from a phone as an installable web app.

## How it works
```mermaid
flowchart TD
  A[Sentence] --> B[Language model copies the user's words]
  B --> C[Code maps them to allergens, diets and ingredients]
  C --> D{User confirms}
  D --> E[SQL filter: allergens, exclusions, diet, time, meal]
  E --> F[Vector search, pgvector]
  E -. optional .-> G[Full-text search, merged with RRF]
  F --> H[Candidate recipes]
  G -.-> R[Reranker, optional]
  R -.-> H
  H --> I[Algorithm: dishes, portions, packages]
  P[(Store products and pantry)] --> I
  I --> J[Plan, shopping list, leftovers]
```

Three rules shape the design:

1. **Hard constraints never depend on a prompt.** Allergens, exclusions and time limits are enforced by SQL and code. Vector
   search does not understand "without": for "dinner without meat and fish" it put a mackerel salad first.
2. **The model does not choose recipes.** An algorithm picks them, only from search results, because language models are poor at
   counting packages and portions ([ADR 0002](docs/adr/0002-algorytm-wybiera-przepisy.md)).
3. **Model output is checked in code.** When reading a recipe, the model copies fragments and code verifies that they are really
   in the text. Whatever fails the check becomes a question to the user.

### Decisions worth a look
The records are in Polish.

| Decision | Why |
|---|---|
| [PostgreSQL as the vector store](docs/adr/0001-postgres-jako-baza-wektorowa.md) | filters, vectors and full-text search live in one database |
| [Local search builds the plan](docs/adr/0008-przeszukiwanie-lokalne-uklada-plan.md) | weighs relevance, leftovers, nutrition and ratings; it matched the optimum in the three cases small enough to check |
| [Reranker off by default](docs/adr/0007-reranker-domyslnie-wylaczony.md) | the gain was not proven and the cost is seconds per query |
| [Claude Haiku 5.5 on the server](docs/adr/0011-haiku-na-serwerze.md) | a local model does not fit in the server's memory; locally everything runs on Ollama |
| [A model fills in new ingredients](docs/adr/0012-model-uzupelnia-skladniki.md) | users should not have to enter allergens and nutrition by hand |

If the embedding model fails, search falls back to full text. Model calls are logged without content or user, with their cost,
time and failures shown to the administrator.

## Results
Measured between 2026-12-30 and 2027-01-01. **The test sets are small, and most of them were written by Claude**, so treat the
numbers as a comparison of variants, not as a promise. Methods, intervals and failed attempts: [docs/ewaluacja.md](docs/ewaluacja.md) (in Polish).

### Search
70 recipes, 18 held-out queries. All variants use the SQL filters, with constraints read from the queries by hand.

| Variant | Recall@20 | nDCG@10 | MRR@10 | p95 latency |
|---|---|---|---|---|
| Full-text | 0.722 | 0.705 | 0.722 | 4 ms |
| **Vector (`bge-m3`), default** | 0.838 | 0.772 | 0.806 | 26 ms |
| Hybrid (RRF) | 0.847 | 0.822 | 0.852 | 37 ms |
| Hybrid + reranker `d1:3b` | 0.847 | 0.868 | 0.944 | 1415 ms (RTX 3060) |
| Hybrid + reranker `polish-reranker-roberta-v3` | 0.847 | 0.824 | 0.906 | 4472 ms (CPU) |

- Why not hybrid, if it scores higher here? Variants are chosen on the 26 development queries, where it ties with vector search
  (nDCG@10 difference 0.000, 95% interval -0.013 to 0.015).
- SQL filters helped more than any model: +0.131 nDCG@10 for vector search (0.065 to 0.208, development queries, 60 recipes).
- Vague requests such as "traditional Polish dinner" remain weak: nDCG@10 0.182 over 8 queries.

### Plans
44 three-day plans for two people, checked by a script against the data files:

- 0 broken constraints, 0 repeated recipes, 0 needless trips to a second store. Only 22 of the 50 test queries contain a
  constraint and 3 name an allergen.
- Selling loose vegetables by the piece cut their leftovers from 2421 g to 175 g per plan.
- With targets of 1700 and 2500 kcal, 81% and 61% of days on the held-out queries were within 10% of the target. High targets are
  hard to reach with three meals.
- With the embedding model switched off, all 44 plans were still built and broke no constraint.

### Language model (Claude Haiku 5.5)
| Task | Result |
|---|---|
| Requests read without any mistake | 40/40 known, 19/20 new |
| Ingredients with the right amount, or a detected gap: text | 65/65, no invented values; 64/65 after the prompt change below |
| The same from real web pages | 78/80, no invented values |
| The same from simulated photos and scans | 65/65, no invented values |
| The same from photos of a handwritten notebook, 3 runs | 42, 40 and 43 of 44, with 1-2 invented values |
| Hidden instructions in a recipe that silently changed the result | 5 of 88 attempts before the fix, 0 of 88 after |

Reading a request costs about 0.0002 USD and a recipe from a photo 0.001-0.002 USD.

## Limitations
- The shared catalogue is empty until recipes from verified sources are added. The results above use 70 test recipes written by
  Claude that nobody has cooked, so Recall@20 is optimistic and plans for a week may miss calorie targets.
- Allergens of new ingredients are estimated by a model. In the test none of 54 was missed, but that is agreement with a list also
  prepared by Claude. **Do not rely on the application when you have an allergy.**
- Nutrition values are estimates from raw ingredients, not dietary advice.
- Blurry photos can be misread, e.g. "salmon" as "chicken", so the page always asks to compare the draft with the photo.
- There are no product prices yet: leftovers are counted in packages, not in money.
- The server has no database backups or outage alerts yet.

## Running locally
Requires Docker, [Ollama](https://ollama.com) and JDK 25, with `JAVA_HOME` pointing to it. No API key is needed.
The two models take about 8 GB of disk space.

```
ollama pull bge-m3
ollama pull gemma4:e4b
docker compose up -d --wait
./mvnw spring-boot:run -Dspring-boot.run.profiles=import \
  "-Dspring-boot.run.arguments=--mealplanner.import-file=evaluation/search/recipes.json"
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-login
```

The `import` run loads test recipes, ingredients, nutrition values and products, and can be repeated safely. Then open
http://localhost:8080 and describe a plan in Polish.

- `local-login` signs in a fixed test user and listens on 127.0.0.1 only. Real sign-in uses the `auth0` profile
  ([docs/logowanie.md](docs/logowanie.md), in Polish). Without either profile nobody can get in.
- The database listens on `localhost:5433`, so it does not clash with a local PostgreSQL.
- To use Claude instead of the local model, set `MEALPLANNER_LANGUAGE_MODEL_PROVIDER=anthropic` and `MEALPLANNER_ANTHROPIC_API_KEY`.
- After changing the embedding model or its text, run the `reindex` profile.

Tests start their own database, so they need Docker but not Ollama:

```
./mvnw verify
```

Search evaluation uses a separate database schema and leaves your data untouched:

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate,hybrid
```

Other variants, including the rerankers, are described in [docs/ewaluacja.md](docs/ewaluacja.md).

## Stack
Java 25, Spring Boot 4.2, Spring AI 2.1, PostgreSQL 19 with pgvector, Flyway, Testcontainers, Ollama, Claude. The page is plain
HTML, CSS and JavaScript.

## Documentation
- [API](docs/api.md)
- In Polish: [architecture](docs/architektura.md), [evaluation](docs/ewaluacja.md), [decision records](docs/adr/),
  [deployment](docs/wdrozenie.md), [work log](docs/dziennik.md)

## License
The code is available under the [MIT License](LICENSE). It does not cover `data/products.json` and `data/nutrition.json`, which
are under the Open Database License described below.

## Data
Product data in `data/products.json` contains information from [Open Food Facts](https://world.openfoodfacts.org), available under
the [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/). Nutrition values come from USDA FoodData Central
(public domain) and, for two ingredients, from Open Food Facts. See [data/README.md](data/README.md).
