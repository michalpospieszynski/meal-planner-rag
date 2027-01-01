package pl.mpospieszynski.mealplanner.planning;

import pl.mpospieszynski.mealplanner.catalog.Nutrition;

/** Układany plan: pamięta zużycie i powtórzenia, więc szybko liczy, ile kosztuje dodanie przepisu. */
class PlanDraft {

    // Każda kara jest większa niż suma mniejszych w zwykłym planie, więc rozstrzyga ważniejsza zasada.

    /** Za danie ocenione na minus. */
    static final double DISLIKED = 100;

    /** Za każdy produkt z drugiego sklepu. */
    static final double SECOND_STORE = 10_000;

    /** Za przepis z ostrzeżeniem o alergenie. */
    static final double WARNING = 1_000_000;

    /** Za każde użycie składnika ponad regułę różnorodności. */
    static final double REPEATED_INGREDIENT = 100_000_000;

    /** Za powtórzony przepis. Plan z taką karą jest odrzucany. */
    static final double REPEATED_RECIPE = 10_000_000_000.0;

    /** W ilu posiłkach dziennie może być nietrwały składnik, który nie jest podstawowy. */
    static final int MAX_PER_DAY = 1;

    /** Chroni przed kupnem opakowania z powodu błędu zaokrąglenia, np. przy 3 razy 1/3. */
    private static final double EPSILON = 1e-9;

    /** Zapasy z domu, w opakowaniach. */
    private final double[] stock;
    private final int maxPerPlan;
    private final double[] used;
    private final int[] mealsWithProduct;
    private final int[][] mealsWithProductOnDay;
    private final int[] timesUsed;

    /** Cele osób, które je podały. Ich kolejność jest taka jak w {@link PlannedRecipe#eaten()}. */
    private final NutritionGoal.DayGoal[] goals;
    private final double nutritionCost;
    private final double[][] energyOnDay;
    private final double[][] proteinOnDay;
    private final double[][] fibreOnDay;

    /** {@code nutritionCost}: ile opakowań resztek jest wart dzień, w którym jedna z wartości mija się z celem o 100% u każdej osoby. */
    PlanDraft(PlanRequest request, double[] stock, int recipes, int maxPerPlan, double nutritionCost) {
        this.stock = stock;
        this.maxPerPlan = maxPerPlan;
        this.used = new double[stock.length];
        this.mealsWithProduct = new int[stock.length];
        this.mealsWithProductOnDay = new int[request.days()][stock.length];
        this.timesUsed = new int[recipes];
        this.goals = request.goal() == null
                ? new NutritionGoal.DayGoal[0]
                : request.goal().dayGoals().toArray(NutritionGoal.DayGoal[]::new);
        this.nutritionCost = nutritionCost;
        this.energyOnDay = new double[request.days()][goals.length];
        this.proteinOnDay = new double[request.days()][goals.length];
        this.fibreOnDay = new double[request.days()][goals.length];
    }

    /** Ile opakowań trzeba kupić, gdy najpierw zużywamy zapasy. */
    static int packagesFor(double used, double stock) {
        return Math.max(0, (int) Math.ceil(used - stock - EPSILON));
    }

    /** Co zostaje z zapasów i zakupów, w opakowaniach. */
    static double leftover(double used, double stock) {
        return stock + packagesFor(used, stock) - used;
    }

    /** O ile wzrosną resztki, niedopasowanie do zapytania i ocen, odchylenie od celu dziennego i kary. Wynik jest ujemny, gdy przepis zużywa resztki innych. */
    double costOfAdding(PlannedRecipe recipe, int day) {
        double cost = recipe.ownCost();
        // Największe kary dochodzą na końcu, żeby zaokrąglenia przy nich nie zgubiły małych różnic w resztkach.
        int repeatedIngredients = 0;
        cost += recipe.match().warnings().isEmpty() ? 0 : WARNING;
        for (int person = 0; person < goals.length; person++) {
            NutritionGoal.DayGoal goal = goals[person];
            Nutrition eaten = recipe.eaten().get(person);
            double energy = energyOnDay[day][person];
            double protein = proteinOnDay[day][person];
            double fibre = fibreOnDay[day][person];
            // Średnia po osobach, żeby waga celu względem resztek nie zależała od ich liczby.
            cost += nutritionCost / goals.length
                    * (goal.deviation(energy + eaten.energyKcal(), protein + eaten.protein(), fibre + eaten.fibre())
                            - goal.deviation(energy, protein, fibre));
        }
        for (PlannedRecipe.Usage usage : recipe.priced()) {
            int product = usage.product();
            double before = used[product];
            double after = before + usage.packages();
            if (!usage.durable()) {
                cost += leftover(after, stock[product]) - leftover(before, stock[product]);
            }
            if (usage.fromSecondStore()
                    && packagesFor(before, stock[product]) == 0 && packagesFor(after, stock[product]) > 0) {
                cost += SECOND_STORE;
            }
            if (usage.limited()) {
                repeatedIngredients += mealsWithProductOnDay[day][product] >= MAX_PER_DAY ? 1 : 0;
                repeatedIngredients += mealsWithProduct[product] >= maxPerPlan ? 1 : 0;
            }
        }
        return cost + REPEATED_INGREDIENT * repeatedIngredients + REPEATED_RECIPE * timesUsed[recipe.index()];
    }

    void add(PlannedRecipe recipe, int day) {
        change(recipe, day, 1);
    }

    void remove(PlannedRecipe recipe, int day) {
        change(recipe, day, -1);
    }

    private void change(PlannedRecipe recipe, int day, int sign) {
        timesUsed[recipe.index()] += sign;
        for (int person = 0; person < goals.length; person++) {
            Nutrition eaten = recipe.eaten().get(person);
            energyOnDay[day][person] += sign * eaten.energyKcal();
            proteinOnDay[day][person] += sign * eaten.protein();
            fibreOnDay[day][person] += sign * eaten.fibre();
        }
        for (PlannedRecipe.Usage usage : recipe.priced()) {
            used[usage.product()] += sign * usage.packages();
            mealsWithProduct[usage.product()] += sign;
            mealsWithProductOnDay[day][usage.product()] += sign;
        }
    }
}
