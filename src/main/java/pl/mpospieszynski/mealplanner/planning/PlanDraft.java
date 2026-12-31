package pl.mpospieszynski.mealplanner.planning;

/** Układany plan: pamięta zużycie i powtórzenia, więc szybko liczy, ile kosztuje dodanie przepisu. */
class PlanDraft {

    /** Kara za przepis z ostrzeżeniem. Większa niż resztki i niedopasowanie w całym planie, więc taki przepis wchodzi z konieczności. */
    static final double WARNING = 1000;

    /** Większa niż pozostałe koszty całego planu, więc plan bez naruszeń zawsze wygrywa. */
    static final double VIOLATION = 100_000;

    /** Chroni przed kupnem opakowania z powodu błędu zaokrąglenia, np. przy 3 razy 1/3. */
    private static final double EPSILON = 1e-9;

    private final int maxPerPlan;
    private final double[] used;
    private final int[] mealsWithProduct;
    private final int[][] mealsWithProductOnDay;
    private final int[] timesUsed;

    PlanDraft(int days, int products, int recipes, int maxPerPlan) {
        this.maxPerPlan = maxPerPlan;
        this.used = new double[products];
        this.mealsWithProduct = new int[products];
        this.mealsWithProductOnDay = new int[days][products];
        this.timesUsed = new int[recipes];
    }

    static int packagesFor(double used) {
        return (int) Math.ceil(used - EPSILON);
    }

    static double waste(double used) {
        return packagesFor(used) - used;
    }

    /** O ile wzrosną resztki, niedopasowanie do zapytania oraz kary za ostrzeżenia i powtórzenia. Wynik jest ujemny, gdy przepis zużywa resztki innych. */
    double costOfAdding(PlannedRecipe recipe, int day) {
        double cost = recipe.mismatchCost() + VIOLATION * timesUsed[recipe.index()];
        cost += recipe.match().warnings().isEmpty() ? 0 : WARNING;
        for (PlannedRecipe.Usage usage : recipe.perishables()) {
            int product = usage.product();
            cost += waste(used[product] + usage.packages()) - waste(used[product]);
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
        for (PlannedRecipe.Usage usage : recipe.perishables()) {
            used[usage.product()] += sign * usage.packages();
            mealsWithProduct[usage.product()] += sign;
            mealsWithProductOnDay[day][usage.product()] += sign;
        }
    }
}
