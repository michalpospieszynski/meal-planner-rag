package pl.mpospieszynski.mealplanner.planning;

/** Układany plan: pamięta zużycie i powtórzenia, więc szybko liczy, ile kosztuje dodanie przepisu. */
class PlanDraft {

    // Każda kara jest większa niż suma mniejszych w całym planie, więc rozstrzyga ważniejsza zasada.

    /** Za każdy produkt z drugiego sklepu. */
    static final double SECOND_STORE = 1000;

    /** Za przepis z ostrzeżeniem o alergenie. */
    static final double WARNING = 100_000;

    /** Za złamanie reguły różnorodności. Plan z taką karą jest odrzucany. */
    static final double VIOLATION = 10_000_000;

    /** Chroni przed kupnem opakowania z powodu błędu zaokrąglenia, np. przy 3 razy 1/3. */
    private static final double EPSILON = 1e-9;

    /** Zapasy z domu, w opakowaniach. */
    private final double[] stock;
    private final int maxPerPlan;
    private final double[] used;
    private final int[] mealsWithProduct;
    private final int[][] mealsWithProductOnDay;
    private final int[] timesUsed;

    PlanDraft(int days, double[] stock, int recipes, int maxPerPlan) {
        this.stock = stock;
        this.maxPerPlan = maxPerPlan;
        this.used = new double[stock.length];
        this.mealsWithProduct = new int[stock.length];
        this.mealsWithProductOnDay = new int[days][stock.length];
        this.timesUsed = new int[recipes];
    }

    /** Ile opakowań trzeba kupić, gdy najpierw zużywamy zapasy. */
    static int packagesFor(double used, double stock) {
        return Math.max(0, (int) Math.ceil(used - stock - EPSILON));
    }

    /** Co zostaje z zapasów i zakupów, w opakowaniach. */
    static double leftover(double used, double stock) {
        return stock + packagesFor(used, stock) - used;
    }

    /** O ile wzrosną resztki, niedopasowanie do zapytania i kary. Wynik jest ujemny, gdy przepis zużywa resztki innych. */
    double costOfAdding(PlannedRecipe recipe, int day) {
        double cost = recipe.mismatchCost() + VIOLATION * timesUsed[recipe.index()];
        cost += recipe.match().warnings().isEmpty() ? 0 : WARNING;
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
                cost += mealsWithProductOnDay[day][product] >= 1 ? VIOLATION : 0;
                cost += mealsWithProduct[product] >= maxPerPlan ? VIOLATION : 0;
            }
        }
        return cost;
    }

    void add(PlannedRecipe recipe, int day) {
        change(recipe, day, 1);
    }

    void remove(PlannedRecipe recipe, int day) {
        change(recipe, day, -1);
    }

    private void change(PlannedRecipe recipe, int day, int sign) {
        timesUsed[recipe.index()] += sign;
        for (PlannedRecipe.Usage usage : recipe.priced()) {
            used[usage.product()] += sign * usage.packages();
            mealsWithProduct[usage.product()] += sign;
            mealsWithProductOnDay[day][usage.product()] += sign;
        }
    }
}
