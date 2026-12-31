# Meal Planner RAG

A retrieval-augmented meal planner: it stores recipes and builds a multi-day meal plan
that respects dietary constraints, using only recipes that exist in the database.

> **Status:** early development. Recipes can be saved, read and found by meaning or by words over REST; no meal planning or benchmark results yet.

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
docker compose up -d
./mvnw spring-boot:run
```

Load the sample recipes from `data/recipes.json`, ingredient allergens from `data/ingredients.json` and shop products from `data/products.json` (safe to run again: recipes are updated by `key`, and only unknown allergens are filled in, and the product table is replaced):

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=import
```

After changing the embedding model or the text used for embeddings, update the outdated ones:

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=reindex
```

After starting the application, open http://localhost:8080/actuator/health, which should report `UP`.
The database listens on `localhost:5433`, so it does not clash with a local PostgreSQL on 5432.

Endpoints: `POST /api/recipes`, `GET /api/recipes/{id}`, `GET /api/recipes/search?query=...` (optional filters: `withoutAllergens`, `withoutIngredients`, `maxTimeMinutes`, `mealType`, `withoutGroups`, `diet`), `GET /api/ingredients`, `PUT /api/ingredients/{id}/allergens`, `PUT /api/ingredients/{id}/possible-allergens`, `PUT /api/ingredients/{id}/food-groups`, `PUT /api/ingredients/{id}/aliases/{alias}`, `GET /api/ingredients/recognitions`, `POST /api/ingredients/{id}/recognition` and `PUT /api/ingredients/{id}/recognition/separate`. Ingredient recognition uses a paid Anthropic model and is off by default. There is no authentication yet, so run it locally only.

Tests (`./mvnw verify`) start their own temporary database, so they need Docker, but not Ollama.

## Results
Full-text search with Polish stemming, vector search (`bge-m3`), both merged with RRF, and reranking with a local decision model (`d1:3b`), measured on 2026-12-31 with 60 recipes and 18 held-out queries that have a matching recipe.

| Variant | Recall@20 | nDCG@10 | MRR@10 | p95 latency |
|---|---|---|---|---|
| Full-text only, no filters | 0.672 | 0.595 | 0.601 | 3 ms |
| Vector only, no filters | 0.831 | 0.622 | 0.612 | 32 ms |
| Full-text + SQL filters | 0.728 | 0.708 | 0.722 | 4 ms |
| Vector + SQL filters | 0.855 | 0.798 | 0.846 | 26 ms |
| Hybrid (RRF) + SQL filters | 0.864 | 0.827 | 0.873 | 28 ms |
| Hybrid + SQL filters + reranker `d1:3b` | 0.864 | 0.856 | 0.944 | 1362 ms |

SQL filters reject recipes that break an allergen, ingredient, food group, diet, time or meal constraint. On the development queries the first filters raised nDCG@10 of vector search by 0.131 (95% bootstrap interval 0.065 to 0.208), and food groups and diets by another 0.046 (0.002 to 0.112). The constraints were read from the queries by hand, so these figures assume perfect extraction, which a model will have to do later.

Vector search is the default: hybrid search is ahead on the held-out queries but ties with it on the development queries (nDCG@10 difference 0.000, 95% interval -0.014 to 0.015), and variants are chosen on the development queries only. With filters, full-text search scores lower on the development queries (nDCG@10 -0.118, 95% interval -0.209 to -0.047) and finds nothing for vague requests, but it is faster because it needs no query embedding.

The reranker is off by default for now. On the development queries it raises nDCG@10 from 0.785 to 0.832, but the 95% interval of the difference (-0.010 to 0.110) includes zero, and it makes a search about 50 times slower on an RTX 3060. It helps vague requests most (0.167 to 0.374 over all 8 of them) and slightly hurts negations (0.960 to 0.906).

With filtered vector search, simple queries (nDCG@10 0.973) and negations (0.948, up from 0.414 without filters) work well, but vague requests (0.167) do not. Those figures cover all queries of a given type, not only the held-out ones. The recipe set is small, so Recall@20 is optimistic. Queries and grades were drafted by Claude and approved by the author. Full reports: [full-text](evaluation/reports/full-text.md), [vector](evaluation/reports/vector-bge-m3.md), [hybrid](evaluation/reports/hybrid-bge-m3.md), [hybrid with reranker](evaluation/reports/hybrid-bge-m3-rerank-d1-3b.md), [vector with reranker](evaluation/reports/vector-bge-m3-rerank-d1-3b.md).

Replacing `bge-m3` with `qwen3-embedding:0.6b`, or adding ingredient names to the embedded text, made no difference beyond noise without filters (at most 0.010 nDCG@10 on the development queries), so the simplest variant stays.

Run the evaluation (it uses a separate database schema, so your data stays untouched):

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate,full-text
./mvnw spring-boot:run -Dspring-boot.run.profiles=evaluate,hybrid,rerank
```

The `rerank` profile needs `ollama pull d1:3b` (3.7 GB).

## Data
Product data in `data/products.json` contains information from [Open Food Facts](https://world.openfoodfacts.org), available under the [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/). See [`data/README.md`](data/README.md).

## Documentation
Design notes (in Polish) are in [`docs/`](docs/).
