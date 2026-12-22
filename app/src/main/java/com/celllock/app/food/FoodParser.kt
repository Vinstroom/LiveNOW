package com.celllock.app.food

import com.celllock.app.domain.model.MealItem
import com.celllock.app.domain.model.NutritionFacts
import java.text.Normalizer
import kotlin.math.roundToInt

/**
 * One food in the offline table. Nutrition is per 100 g (or 100 ml).
 * [portionGrams] = one "unit" (1 huevo, 1 tostada, 1 vaso de jugo…).
 */
data class FoodInfo(
    val name: String,
    val aliases: List<String>,
    val portionGrams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val sugar: Double = 0.0,
    val fiber: Double = 0.0,
    val tbspGrams: Double = 12.0,
    val isDrink: Boolean = false
) {
    fun factsFor(grams: Double): NutritionFacts =
        NutritionFacts(kcal, protein, carbs, fat, sugar, fiber, FoodMicros.PER_100G[name].orEmpty()) * (grams / 100.0)
}

/**
 * Offline Spanish meal parser: "Sí, desayuné 3 huevos fritos, 2 tostadas, un jugo de naranja
 * y un café con 2 cucharadas de azúcar" → 5 items with grams and nutrition.
 * Used when there's no Mistral key or no internet.
 */
object FoodParser {

    val FOODS: List<FoodInfo> = listOf(
        // Desayuno / panificados
        FoodInfo("Huevo frito", listOf("huevo frito", "huevos fritos", "huevo a la plancha"), 50.0, 196.0, 13.6, 0.8, 15.0, 0.4),
        FoodInfo("Huevos revueltos", listOf("huevo revuelto", "huevos revueltos", "revuelto"), 60.0, 149.0, 10.0, 1.6, 11.0, 1.4),
        FoodInfo("Huevo", listOf("huevo", "huevo duro", "huevo hervido", "huevo poche", "clara"), 50.0, 143.0, 12.6, 0.7, 9.5, 0.4),
        FoodInfo("Omelette", listOf("omelette", "omelet", "tortilla de huevo"), 120.0, 154.0, 11.0, 1.0, 12.0, 0.8),
        FoodInfo("Tostada", listOf("tostada", "pan tostado"), 25.0, 290.0, 9.0, 54.0, 3.5, 5.0, 3.0),
        FoodInfo("Pan integral", listOf("pan integral", "tostada integral"), 35.0, 250.0, 12.0, 43.0, 3.5, 4.0, 7.0),
        FoodInfo("Pan", listOf("pan", "pan blanco", "pan frances", "mignon", "rebanada de pan", "pan lactal"), 40.0, 270.0, 9.0, 55.0, 1.5, 3.0, 2.5),
        FoodInfo("Medialuna", listOf("medialuna", "factura", "croissant", "vigilante", "bola de fraile"), 45.0, 410.0, 8.0, 45.0, 22.0, 12.0, 2.0),
        FoodInfo("Galletitas dulces", listOf("galletita dulce", "galletita", "galleta", "oreo", "pepito", "tita", "rhodesia"), 10.0, 480.0, 6.0, 68.0, 20.0, 30.0, 2.0),
        FoodInfo("Galletitas de agua", listOf("galletita de agua", "criollita", "cracker", "tostadita de arroz", "galleta de arroz"), 7.0, 420.0, 10.0, 70.0, 11.0, 2.0, 3.0),
        FoodInfo("Alfajor", listOf("alfajor"), 50.0, 440.0, 5.0, 63.0, 19.0, 38.0, 2.0),
        FoodInfo("Manteca", listOf("manteca", "mantequilla"), 10.0, 717.0, 0.9, 0.1, 81.0, 0.1, tbspGrams = 14.0),
        FoodInfo("Queso crema", listOf("queso crema", "queso untable", "casancrem", "philadelphia"), 20.0, 250.0, 7.0, 4.0, 23.0, 3.0, tbspGrams = 15.0),
        FoodInfo("Queso", listOf("queso", "queso fresco", "queso cremoso", "muzzarella", "mozzarella", "queso de maquina", "feta de queso", "queso rallado"), 30.0, 300.0, 20.0, 2.0, 24.0, 0.5),
        FoodInfo("Jamón", listOf("jamon", "jamon cocido", "jamon crudo", "feta de jamon", "fiambre", "pavita"), 20.0, 145.0, 20.0, 1.5, 6.5, 1.0),
        FoodInfo("Dulce de leche", listOf("dulce de leche"), 20.0, 315.0, 7.0, 55.0, 7.5, 50.0, tbspGrams = 20.0),
        FoodInfo("Mermelada", listOf("mermelada", "dulce de membrillo", "dulce de batata"), 15.0, 250.0, 0.4, 62.0, 0.1, 50.0, 1.0, tbspGrams = 18.0),
        FoodInfo("Miel", listOf("miel"), 15.0, 304.0, 0.3, 82.0, 0.0, 82.0, tbspGrams = 21.0),
        FoodInfo("Mantequilla de maní", listOf("mantequilla de mani", "pasta de mani"), 16.0, 588.0, 25.0, 20.0, 50.0, 9.0, 6.0, tbspGrams = 16.0),
        FoodInfo("Avena", listOf("avena", "copos de avena", "porridge"), 40.0, 389.0, 17.0, 66.0, 7.0, 1.0, 10.0, tbspGrams = 8.0),
        FoodInfo("Granola", listOf("granola", "cereales", "cereal", "copos de maiz", "corn flakes"), 40.0, 450.0, 9.0, 66.0, 15.0, 20.0, 6.0, tbspGrams = 10.0),
        FoodInfo("Yogur", listOf("yogur", "yogurt", "yogur bebible", "yogur griego"), 190.0, 80.0, 4.0, 11.0, 2.3, 10.0),

        // Bebidas
        FoodInfo("Café con leche", listOf("cafe con leche", "cortado", "lagrima", "capuchino", "cappuccino", "latte"), 250.0, 35.0, 1.8, 2.7, 1.8, 2.7, isDrink = true),
        FoodInfo("Té con leche", listOf("te con leche", "mate cocido con leche"), 250.0, 25.0, 1.3, 2.0, 1.3, 2.0, isDrink = true),
        FoodInfo("Café", listOf("cafe", "espresso", "expreso", "cafe negro", "cafe solo"), 150.0, 2.0, 0.1, 0.0, 0.0, 0.0, isDrink = true),
        FoodInfo("Té", listOf("te", "mate cocido", "infusion", "te verde"), 200.0, 1.0, 0.0, 0.2, 0.0, 0.0, isDrink = true),
        FoodInfo("Mate", listOf("mate", "mates", "terere"), 500.0, 3.0, 0.1, 0.4, 0.0, 0.0, isDrink = true),
        FoodInfo("Leche", listOf("leche", "leche descremada", "leche entera", "vaso de leche"), 250.0, 61.0, 3.2, 4.8, 3.3, 5.0, isDrink = true, tbspGrams = 15.0),
        FoodInfo("Chocolatada", listOf("chocolatada", "leche chocolatada", "nesquik", "toddy", "submarino"), 250.0, 80.0, 3.2, 12.0, 2.5, 11.0, isDrink = true),
        FoodInfo("Jugo de naranja", listOf("jugo de naranja", "juego de naranja", "exprimido", "jugo exprimido", "zumo de naranja"), 250.0, 45.0, 0.7, 10.4, 0.2, 8.4, 0.2, isDrink = true),
        FoodInfo("Jugo", listOf("jugo", "jugo de fruta", "jugo en polvo", "tang", "clight"), 250.0, 40.0, 0.2, 10.0, 0.0, 9.5, isDrink = true),
        FoodInfo("Gaseosa light", listOf("coca light", "coca zero", "gaseosa light", "gaseosa zero", "pepsi black", "sprite zero"), 350.0, 0.4, 0.0, 0.1, 0.0, 0.0, isDrink = true),
        FoodInfo("Gaseosa", listOf("gaseosa", "coca", "coca cola", "pepsi", "sprite", "fanta", "seven up", "7up"), 350.0, 42.0, 0.0, 10.6, 0.0, 10.6, isDrink = true),
        FoodInfo("Bebida energética", listOf("energizante", "speed", "red bull", "monster", "bebida energetica"), 250.0, 45.0, 0.0, 11.0, 0.0, 11.0, isDrink = true),
        FoodInfo("Cerveza", listOf("cerveza", "birra", "pinta"), 473.0, 43.0, 0.5, 3.6, 0.0, 0.0, isDrink = true),
        FoodInfo("Vino", listOf("vino", "copa de vino", "vino tinto", "vino blanco"), 150.0, 85.0, 0.1, 2.6, 0.0, 0.6, isDrink = true),
        FoodInfo("Fernet con coca", listOf("fernet", "fernet con coca"), 300.0, 75.0, 0.0, 8.0, 0.0, 7.5, isDrink = true),
        FoodInfo("Agua", listOf("agua", "agua mineral", "soda"), 250.0, 0.0, 0.0, 0.0, 0.0, 0.0, isDrink = true),
        FoodInfo("Licuado", listOf("licuado", "smoothie", "batido"), 300.0, 70.0, 2.5, 12.0, 1.5, 10.0, 1.0, isDrink = true),
        FoodInfo("Proteína whey", listOf("proteina", "whey", "scoop de proteina", "batido de proteina"), 30.0, 390.0, 78.0, 8.0, 6.0, 5.0),

        // Endulzantes / aderezos
        FoodInfo("Azúcar", listOf("azucar", "azucar mascabo", "sobre de azucar"), 5.0, 387.0, 0.0, 100.0, 0.0, 100.0, tbspGrams = 12.5),
        FoodInfo("Edulcorante", listOf("edulcorante", "stevia", "sacarina", "sucralosa"), 1.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        FoodInfo("Aceite", listOf("aceite", "aceite de oliva", "oliva"), 13.5, 884.0, 0.0, 0.0, 100.0, 0.0, tbspGrams = 13.5),
        FoodInfo("Mayonesa", listOf("mayonesa", "mayo"), 14.0, 680.0, 1.0, 0.6, 75.0, 0.6, tbspGrams = 14.0),
        FoodInfo("Ketchup", listOf("ketchup", "kétchup"), 15.0, 112.0, 1.3, 26.0, 0.2, 22.0, tbspGrams = 17.0),
        FoodInfo("Salsa de tomate", listOf("salsa de tomate", "salsa", "tuco", "fileto"), 100.0, 40.0, 1.5, 7.0, 0.5, 5.0, 1.5),

        // Frutas
        FoodInfo("Banana", listOf("banana", "platano", "banano"), 120.0, 89.0, 1.1, 23.0, 0.3, 12.0, 2.6),
        FoodInfo("Manzana", listOf("manzana"), 180.0, 52.0, 0.3, 14.0, 0.2, 10.0, 2.4),
        FoodInfo("Naranja", listOf("naranja", "mandarina"), 150.0, 47.0, 0.9, 12.0, 0.1, 9.0, 2.4),
        FoodInfo("Frutillas", listOf("frutilla", "fresa", "arandano", "frutos rojos"), 100.0, 32.0, 0.7, 7.7, 0.3, 4.9, 2.0),
        FoodInfo("Pera", listOf("pera", "durazno", "kiwi", "ciruela"), 150.0, 55.0, 0.6, 14.0, 0.2, 10.0, 2.5),
        FoodInfo("Uvas", listOf("uva", "uvas"), 100.0, 69.0, 0.7, 18.0, 0.2, 15.0, 0.9),
        FoodInfo("Ensalada de frutas", listOf("ensalada de frutas", "fruta", "frutas"), 150.0, 55.0, 0.6, 14.0, 0.2, 11.0, 1.8),
        FoodInfo("Palta", listOf("palta", "aguacate", "guacamole"), 140.0, 160.0, 2.0, 8.5, 14.7, 0.7, 6.7),

        // Platos
        FoodInfo("Arroz con pollo", listOf("arroz con pollo"), 300.0, 150.0, 9.0, 18.0, 4.5, 0.5, 0.8),
        FoodInfo("Arroz", listOf("arroz", "arroz blanco", "arroz integral", "risotto"), 200.0, 130.0, 2.7, 28.0, 0.3, 0.1, 0.4, tbspGrams = 15.0),
        FoodInfo("Fideos", listOf("fideo", "fideos", "pasta", "tallarines", "spaghetti", "espagueti", "mostachol", "tirabuzon", "penne"), 250.0, 158.0, 5.8, 31.0, 0.9, 0.6, 1.8),
        FoodInfo("Ravioles", listOf("raviol", "ravioles", "sorrentinos", "canelones", "lasagna", "lasana"), 250.0, 210.0, 9.0, 28.0, 7.0, 1.5, 2.0),
        FoodInfo("Ñoquis", listOf("noqui", "noquis", "gnocchi"), 250.0, 133.0, 3.5, 28.0, 0.5, 1.0, 2.0),
        FoodInfo("Pechuga de pollo", listOf("pechuga", "pollo", "pollo a la plancha", "pollo al horno", "muslo de pollo", "suprema"), 150.0, 165.0, 31.0, 0.0, 3.6),
        FoodInfo("Milanesa", listOf("milanesa", "milanesa de carne", "milanesa de pollo", "suprema napolitana", "milanesa napolitana"), 150.0, 250.0, 19.0, 14.0, 13.0, 1.0, 1.0),
        FoodInfo("Carne", listOf("carne", "bife", "asado", "vacio", "entrana", "lomo", "nalga", "churrasco", "carne picada", "matambre", "colita de cuadril"), 200.0, 250.0, 26.0, 0.0, 16.0),
        FoodInfo("Hamburguesa", listOf("hamburguesa", "medallon"), 110.0, 270.0, 17.0, 2.0, 21.0),
        FoodInfo("Pan de hamburguesa", listOf("pan de hamburguesa", "pan de pancho"), 60.0, 270.0, 9.0, 49.0, 4.0, 6.0, 2.0),
        FoodInfo("Pancho", listOf("pancho", "salchicha", "hot dog"), 50.0, 290.0, 11.0, 3.0, 26.0, 1.0),
        FoodInfo("Chorizo", listOf("chorizo", "choripan", "morcilla"), 120.0, 330.0, 15.0, 2.0, 29.0, 0.5),
        FoodInfo("Pescado", listOf("pescado", "merluza", "filet de merluza", "salmon", "tilapia", "filet"), 150.0, 110.0, 20.0, 0.0, 3.0),
        FoodInfo("Atún", listOf("atun", "lata de atun", "caballa", "sardina"), 120.0, 130.0, 28.0, 0.0, 1.5),
        FoodInfo("Ensalada", listOf("ensalada", "ensalada mixta", "lechuga", "rucula", "verdura", "verduras", "vegetales"), 150.0, 22.0, 1.2, 3.8, 0.3, 2.0, 1.8),
        FoodInfo("Tomate", listOf("tomate", "tomates"), 120.0, 18.0, 0.9, 3.9, 0.2, 2.6, 1.2),
        FoodInfo("Papas fritas", listOf("papas fritas", "papa frita", "papitas", "papas pay"), 150.0, 312.0, 3.4, 41.0, 15.0, 0.3, 3.8),
        FoodInfo("Puré", listOf("pure", "pure de papa", "pure de calabaza"), 200.0, 105.0, 2.0, 15.0, 4.5, 1.5, 1.5),
        FoodInfo("Papa", listOf("papa", "papas", "batata", "papa al horno", "papa hervida"), 150.0, 87.0, 1.9, 20.0, 0.1, 0.9, 1.8),
        FoodInfo("Calabaza", listOf("calabaza", "zapallo", "zanahoria", "brocoli", "zapallito"), 150.0, 30.0, 1.2, 6.5, 0.2, 3.0, 2.0),
        FoodInfo("Lentejas", listOf("lenteja", "lentejas", "garbanzo", "garbanzos", "porotos", "legumbres", "guiso de lentejas"), 200.0, 116.0, 9.0, 20.0, 0.4, 1.8, 8.0),
        FoodInfo("Guiso", listOf("guiso", "estofado", "locro", "puchero"), 350.0, 110.0, 7.0, 11.0, 4.0, 2.0, 2.0),
        FoodInfo("Sopa", listOf("sopa", "caldo"), 300.0, 35.0, 1.8, 5.0, 1.0, 1.5, 1.0),
        FoodInfo("Tarta", listOf("tarta", "tarta de verdura", "tarta de jamon y queso", "quiche", "pascualina"), 150.0, 230.0, 8.0, 20.0, 13.0, 2.0, 1.5),
        FoodInfo("Tortilla de papa", listOf("tortilla de papa", "tortilla", "tortilla espanola"), 150.0, 160.0, 6.0, 13.0, 9.0, 1.0, 1.3),
        FoodInfo("Empanada", listOf("empanada"), 90.0, 290.0, 10.0, 28.0, 15.0, 2.0, 1.5),
        FoodInfo("Pizza", listOf("pizza", "porcion de pizza", "fugazzeta", "muzza"), 120.0, 266.0, 11.0, 33.0, 10.0, 3.6, 2.3),
        FoodInfo("Sándwich de jamón y queso", listOf("sandwich de jamon y queso", "tostado", "jamon y queso", "sanguche de jamon y queso"), 150.0, 260.0, 13.0, 27.0, 11.0, 3.0, 1.5),
        FoodInfo("Sándwich", listOf("sandwich", "sanguche", "sanguchito", "wrap", "lomito"), 180.0, 240.0, 12.0, 25.0, 10.0, 3.0, 1.5),
        FoodInfo("Sushi", listOf("sushi", "roll", "pieza de sushi", "nigiri"), 30.0, 150.0, 6.0, 22.0, 4.0, 4.0, 0.5),
        FoodInfo("Tacos", listOf("taco", "burrito", "fajita", "quesadilla"), 120.0, 220.0, 10.0, 22.0, 10.0, 2.0, 2.5),

        // Snacks / postres
        FoodInfo("Chocolate", listOf("chocolate", "barra de chocolate", "bombon", "chocolatin"), 25.0, 540.0, 7.0, 58.0, 31.0, 50.0, 5.0),
        FoodInfo("Helado", listOf("helado", "cucurucho"), 150.0, 210.0, 3.5, 25.0, 11.0, 21.0, 0.5),
        FoodInfo("Torta", listOf("torta", "budin", "bizcochuelo", "brownie", "muffin", "chocotorta", "lemon pie", "cheesecake"), 80.0, 380.0, 5.0, 50.0, 18.0, 32.0, 1.0),
        FoodInfo("Frutos secos", listOf("frutos secos", "almendra", "almendras", "nuez", "nueces", "castanas", "mix de frutos secos"), 30.0, 600.0, 20.0, 20.0, 50.0, 4.0, 9.0),
        FoodInfo("Maní", listOf("mani", "manies", "cacahuete"), 30.0, 570.0, 26.0, 16.0, 49.0, 4.0, 8.5),
        FoodInfo("Barrita de cereal", listOf("barrita", "barra de cereal", "barrita de cereal", "barrita de proteina"), 25.0, 400.0, 6.0, 70.0, 10.0, 28.0, 4.0),
        FoodInfo("Snacks", listOf("chizitos", "palitos", "doritos", "papas de paquete", "snack", "nachos"), 30.0, 530.0, 6.0, 55.0, 32.0, 3.0, 3.0),
        FoodInfo("Pochoclo", listOf("pochoclo", "pochoclos", "palomitas"), 30.0, 480.0, 8.0, 60.0, 22.0, 25.0, 8.0)
    )

    private val NUMBER_WORDS = mapOf(
        "un" to 1.0, "una" to 1.0, "uno" to 1.0, "dos" to 2.0, "tres" to 3.0, "cuatro" to 4.0,
        "cinco" to 5.0, "seis" to 6.0, "siete" to 7.0, "ocho" to 8.0, "nueve" to 9.0, "diez" to 10.0,
        "once" to 11.0, "doce" to 12.0, "medio" to 0.5, "media" to 0.5, "unos" to 2.0, "unas" to 2.0,
        "par" to 2.0, "algunos" to 2.0, "algunas" to 2.0, "varios" to 3.0, "varias" to 3.0
    )

    /** Unit word (singular, accent-free) → (display label, grams for one, or null = food portion). */
    private val UNITS: List<Triple<Regex, String, (FoodInfo) -> Double>> = listOf(
        Triple(Regex("^(kilos?|kg)\\b"), "kg") { _ -> 1000.0 },
        Triple(Regex("^(gramos?|grs?|g)\\b"), "g") { _ -> 1.0 },
        Triple(Regex("^(litros?|lts?|l)\\b"), "L") { _ -> 1000.0 },
        Triple(Regex("^(mililitros?|ml|cc)\\b"), "ml") { _ -> 1.0 },
        Triple(Regex("^(cucharaditas?|cditas?)\\b"), "cdita") { f -> f.tbspGrams / 3.0 },
        Triple(Regex("^(cucharadas?|cdas?|cucharas?)\\b"), "cda") { f -> f.tbspGrams },
        Triple(Regex("^(tazas?|tazones?|jarros?)\\b"), "taza") { f -> if (f.isDrink) 240.0 else maxOf(f.portionGrams, 160.0) },
        Triple(Regex("^(vasos?)\\b"), "vaso") { _ -> 250.0 },
        Triple(Regex("^(botellas?|botellitas?)\\b"), "botella") { _ -> 500.0 },
        Triple(Regex("^(latas?)\\b"), "lata") { f -> if (f.isDrink) 354.0 else f.portionGrams },
        Triple(Regex("^(copas?)\\b"), "copa") { f -> if (f.isDrink) 150.0 else f.portionGrams },
        Triple(Regex("^(platos?|platitos?)\\b"), "plato") { f -> maxOf(f.portionGrams, 300.0) },
        Triple(Regex("^(bowls?|tazones?)\\b"), "bowl") { f -> maxOf(f.portionGrams, 250.0) },
        Triple(Regex("^(punados?|punaditos?)\\b"), "puñado") { _ -> 30.0 },
        Triple(Regex("^(porcion(es)?|porciones|pedazos?|trozos?|feta(s)?|rebanadas?|rodajas?|unidad(es)?|piezas?|filetes?|sobres?|scoops?|barras?|bochas?)\\b"), "u.") { f -> f.portionGrams }
    )

    private val SPLITTERS = Regex("\\s*(?:,|;|\\.(?!\\d)|\\+|\\by\\b|\\be\\b|\\bcon\\b|\\bmas\\b|\\bademas\\b|\\btambien\\b)\\s*")

    private val LEADING_FILLERS = Regex(
        "^(?:(?:si|bueno|dale|che|eh|ok|okay|hoy|recien|ya|meek|y|tambien|ademas|despues|" +
            "para el desayuno|para el almuerzo|para la cena|para la merienda|de desayuno|de almuerzo|de cena|de postre|de merienda|de extra|" +
            "desayune|almorce|cene|merende|comi|me comi|me tome|tome|me hice|comimos|picotee|me prepare|prepare|" +
            "como|tomo|algo de|un poco de|un poquito de|poco de)\\b\\s*)+"
    )

    fun normalize(text: String): String {
        val lower = text.lowercase().replace('ñ', 'n')
        val noAccents = Normalizer.normalize(lower, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return noAccents
            .replace(Regex("(\\d),(\\d)"), "$1.$2")
            .replace(Regex("[¡!¿?\"()]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private val sortedAliases: List<Pair<String, FoodInfo>> by lazy {
        FOODS.flatMap { food -> food.aliases.map { normalize(it) to food } }
            .sortedByDescending { it.first.length }
    }

    private val aliasRegexes: List<Pair<Regex, FoodInfo>> by lazy {
        sortedAliases.map { (alias, food) ->
            val pattern = alias.split(" ").joinToString("\\s+") { word ->
                Regex.escape(word) + "(?:es|s)?"
            }
            Regex("\\b$pattern\\b") to food
        }
    }

    /** Compound foods that contain a splitter ("café con leche", "jamón y queso"). */
    private val protectedPhrases: List<String> by lazy {
        sortedAliases.map { it.first }.filter { Regex("\\b(con|y|e|mas)\\b").containsMatchIn(it) }
    }

    fun findFood(chunk: String): FoodInfo? {
        val n = normalize(chunk).replace('_', ' ')
        return aliasRegexes.firstOrNull { it.first.containsMatchIn(n) }?.second
    }

    fun parse(text: String): List<MealItem> {
        var normalized = normalize(text)
        protectedPhrases.forEach { phrase ->
            normalized = normalized.replace(Regex("\\b${Regex.escape(phrase)}\\b"), phrase.replace(' ', '_'))
        }
        return normalized.split(SPLITTERS)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .flatMap { splitOnQuantities(it) }
            .mapNotNull { parseChunk(it.replace('_', ' ')) }
    }

    private val QUANTITY_START = Regex(
        "\\s+(?=(?:\\d+(?:\\.\\d+)?|un|una|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|medio|media)\\s)"
    )

    /**
     * "2 tostadas un jugo de naranja" (no comma) → ["2 tostadas", "un jugo de naranja"].
     * Pieces without any known food are glued back to the previous one ("jugo de un limón").
     */
    internal fun splitOnQuantities(chunk: String): List<String> {
        val pieces = chunk.split(QUANTITY_START).map { it.trim() }.filter { it.isNotBlank() }
        if (pieces.size <= 1) return pieces
        val result = mutableListOf<String>()
        for (piece in pieces) {
            if (result.isNotEmpty() && (findFood(piece) == null || findFood(result.last()) == null)) {
                result[result.lastIndex] = result.last() + " " + piece
            } else {
                result += piece
            }
        }
        return result
    }

    /** "2 cucharadas de azucar" → Azúcar 25 g. */
    internal fun parseChunk(rawChunk: String): MealItem? {
        var chunk = LEADING_FILLERS.replace(rawChunk.trim(), "").trim()
        var quantity: Double? = null

        // Leading quantity: digits, fractions, "medio", "un par de"…
        val numberMatch = Regex("^(\\d+(?:\\.\\d+)?)(?:\\s*/\\s*(\\d+))?\\s*").find(chunk)
        if (numberMatch != null) {
            val whole = numberMatch.groupValues[1].toDouble()
            val den = numberMatch.groupValues[2].toDoubleOrNull()
            quantity = if (den != null && den > 0) whole / den else whole
            chunk = chunk.substring(numberMatch.range.last + 1).trim()
        } else {
            val first = chunk.substringBefore(' ')
            val word = NUMBER_WORDS[first]
            if (word != null) {
                quantity = word
                chunk = chunk.substringAfter(' ', "").trim()
                if (first == "un" || first == "una") {
                    // "un par de", "una docena de"
                    if (chunk.startsWith("par ")) {
                        quantity = 2.0
                        chunk = chunk.removePrefix("par ").trim()
                    } else if (chunk.startsWith("docena ")) {
                        quantity = 12.0
                        chunk = chunk.removePrefix("docena ").trim()
                    }
                }
                if (chunk.startsWith("y medio ") || chunk.startsWith("y media ")) {
                    quantity += 0.5
                    chunk = chunk.substring(8).trim()
                }
            }
        }
        chunk = chunk.removePrefix("de ").trim()

        // Optional unit ("cucharadas de", "vaso de", "200 g de")
        var unitLabel = ""
        var unitGrams: ((FoodInfo) -> Double)? = null
        for ((regex, label, grams) in UNITS) {
            val m = regex.find(chunk) ?: continue
            unitLabel = label
            unitGrams = grams
            chunk = chunk.substring(m.range.last + 1).trim().removePrefix("de ").trim()
            break
        }

        val cleaned = LEADING_FILLERS.replace(chunk, "").replace(Regex("\\s+"), " ").trim()
        if (cleaned.isBlank()) return null
        val food = findFood(cleaned)
        val qty = quantity ?: 1.0

        if (food == null) {
            return MealItem(
                name = cleaned.replaceFirstChar { it.uppercase() },
                quantity = qty,
                unit = unitLabel,
                grams = 0.0,
                facts = NutritionFacts.ZERO,
                recognized = false
            )
        }
        val gramsEach = unitGrams?.invoke(food) ?: food.portionGrams
        val grams = qty * gramsEach
        return MealItem(
            name = food.name,
            quantity = qty,
            unit = unitLabel,
            grams = (grams * 10).roundToInt() / 10.0,
            facts = food.factsFor(grams),
            recognized = true
        )
    }
}
