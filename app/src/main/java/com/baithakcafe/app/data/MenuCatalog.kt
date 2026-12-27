package com.baithakcafe.app.data

import com.baithakcafe.app.data.models.MenuItem

/**
 * The café's standard menu, shipped inside the app so it shows instantly, before
 * login and without a connection. Anything the owner saves in Firestore overrides
 * the entry with the same id (or name); deletions are stored as tombstones.
 */
object MenuCatalog {

    const val ALL = "All"

    val popularIds = listOf("m1", "m8", "m4", "bk_chicken_karahi_half", "m2", "bk_chicken_tikka_pizza", "bk_loaded_fries", "m7")

    /** Label to drawable name, used by the owner's dish editor. */
    val iconOptions: List<Pair<String, String>> = listOf(
        "Chai" to "ic_food_chai",
        "Green tea" to "ic_food_green_tea",
        "Coffee" to "ic_food_coffee",
        "Halwa puri" to "ic_food_halwa_puri",
        "Omelette" to "ic_food_omelette",
        "Paratha" to "ic_food_paratha",
        "Nihari" to "ic_food_nihari",
        "Toast" to "ic_food_toast",
        "Pancakes" to "ic_food_pancakes",
        "Club sandwich" to "ic_food_club_sandwich",
        "Panini" to "ic_food_panini",
        "Burger" to "ic_food_burger",
        "Pizza" to "ic_food_pizza",
        "Karahi" to "ic_food_karahi",
        "Tikka" to "ic_food_tikka",
        "Kebab" to "ic_food_kebab",
        "Naan" to "ic_food_naan",
        "Roll" to "ic_food_roll",
        "Samosa" to "ic_food_samosa",
        "Pakora" to "ic_food_pakora",
        "Fries" to "ic_food_fries",
        "Loaded fries" to "ic_food_loaded_fries",
        "Wings" to "ic_food_wings",
        "Nuggets" to "ic_food_nuggets",
        "Biryani" to "ic_food_biryani",
        "Daal" to "ic_food_daal",
        "Lava cake" to "ic_food_lava_cake",
        "Brownie" to "ic_food_brownie",
        "Gulab jamun" to "ic_food_gulab_jamun",
        "Kheer" to "ic_food_kheer",
        "Ice cream" to "ic_food_ice_cream",
        "Cold drink" to "ic_food_cold_drink",
        "Orange juice" to "ic_food_orange_juice",
        "Shake" to "ic_food_shake",
        "Cold coffee" to "ic_food_cold_coffee",
        "Lassi" to "ic_food_lassi",
        "Water" to "ic_food_water",
    )

    val items: List<MenuItem> = listOf(
        // Tea and Coffee
        dish("m1", "Special Kadak Doodh Patti", "Tea and Coffee", 140.0, "chai", "Slow-brewed milk tea, strong and full of cardamom", "Black tea, Whole milk, Green cardamom, Sugar"),
        dish("bk_karak_chai", "Karak Chai", "Tea and Coffee", 120.0, "chai", "Bold black tea boiled down with milk", "Black tea, Milk, Sugar"),
        dish("bk_zafrani_chai", "Zafrani Chai", "Tea and Coffee", 190.0, "chai", "Milk tea steeped with saffron strands", "Black tea, Milk, Saffron, Cardamom"),
        dish("bk_tandoori_chai", "Tandoori Chai", "Tea and Coffee", 220.0, "chai", "Tea poured into a smoking-hot clay cup", "Black tea, Milk, Clay-cup smoke, Spices"),
        dish("bk_kashmiri_pink_chai", "Kashmiri Pink Chai", "Tea and Coffee", 240.0, "chai", "Rose-pink tea topped with crushed nuts", "Kashmiri tea, Milk, Pistachio, Almond"),
        dish("bk_kahwa_green_tea", "Kahwa Green Tea", "Tea and Coffee", 150.0, "green_tea", "Light green tea with cinnamon and almonds", "Green tea, Cinnamon, Almond, Honey"),
        dish("bk_lemon_mint_green_tea", "Lemon Mint Green Tea", "Tea and Coffee", 130.0, "green_tea", "Green tea with fresh mint and lemon", "Green tea, Mint, Lemon"),
        dish("bk_cappuccino", "Cappuccino", "Tea and Coffee", 380.0, "coffee", "Double espresso under thick milk foam", "Espresso, Milk"),
        dish("bk_cafe_latte", "Cafe Latte", "Tea and Coffee", 400.0, "coffee", "Espresso with silky steamed milk", "Espresso, Milk"),
        dish("bk_desi_beaten_coffee", "Desi Beaten Coffee", "Tea and Coffee", 280.0, "coffee", "Hand-whipped coffee the way home makes it", "Instant coffee, Milk, Sugar"),
        // Breakfast
        dish("m2", "Desi Halwa Puri Chana", "Breakfast", 320.0, "halwa_puri", "Crisp puri, sooji halwa and spiced chickpeas", "Semolina, Wheat flour, Chickpeas, Desi ghee"),
        dish("bk_omelette_with_paratha", "Omelette with Paratha", "Breakfast", 260.0, "omelette", "Desi omelette with a flaky paratha", "Eggs, Onion, Tomato, Green chilli, Paratha"),
        dish("bk_aloo_paratha", "Aloo Paratha", "Breakfast", 220.0, "paratha", "Stuffed with spiced potato, served with butter", "Flour, Potato, Coriander, Butter"),
        dish("bk_lacha_paratha", "Lacha Paratha", "Breakfast", 120.0, "paratha", "Layered, crisp and pan-fried in ghee", "Flour, Desi ghee"),
        dish("bk_nihari_nashta", "Nihari Nashta", "Breakfast", 580.0, "nihari", "Overnight beef stew with ginger and lemon", "Beef shank, Wheat flour, Ginger, Spices"),
        dish("bk_bun_maska", "Bun Maska", "Breakfast", 130.0, "toast", "Soft bun, thick butter, made for dunking", "Milk bun, Butter"),
        dish("bk_french_toast", "French Toast", "Breakfast", 290.0, "toast", "Egg-dipped toast with honey", "Bread, Egg, Milk, Honey"),
        dish("bk_chocolate_pancakes", "Chocolate Pancakes", "Breakfast", 420.0, "pancakes", "A tall stack with warm chocolate sauce", "Flour, Egg, Milk, Chocolate"),
        // Sandwiches
        dish("m3", "Grilled Chicken Club Sandwich", "Sandwiches", 420.0, "club_sandwich", "Triple decker with chicken, egg and cheese", "Bread, Chicken breast, Egg, Cheddar, Mayo"),
        dish("bk_bbq_chicken_sandwich", "BBQ Chicken Sandwich", "Sandwiches", 440.0, "club_sandwich", "Smoky pulled chicken with slaw", "Bread, Chicken, BBQ sauce, Cabbage"),
        dish("bk_chicken_tikka_panini", "Chicken Tikka Panini", "Sandwiches", 460.0, "panini", "Pressed panini with tikka and mozzarella", "Panini bread, Chicken tikka, Mozzarella"),
        dish("bk_cheese_veggie_panini", "Cheese Veggie Panini", "Sandwiches", 360.0, "panini", "Grilled peppers, tomato and melted cheese", "Panini bread, Capsicum, Tomato, Cheese"),
        dish("bk_egg_mayo_sandwich", "Egg Mayo Sandwich", "Sandwiches", 280.0, "club_sandwich", "Creamy egg filling on soft bread", "Bread, Egg, Mayo, Black pepper"),
        // Burgers
        dish("m4", "Crispy Zinger Crunch Burger", "Burgers", 480.0, "burger", "Crunchy chicken thigh, chilli mayo, lettuce", "Sesame bun, Chicken thigh, Lettuce, Chilli mayo"),
        dish("bk_classic_beef_burger", "Classic Beef Burger", "Burgers", 560.0, "burger", "Grilled beef patty with house sauce", "Bun, Beef patty, Cheese, House sauce"),
        dish("bk_double_smash_burger", "Double Smash Burger", "Burgers", 760.0, "burger", "Two thin beef patties with crisp edges", "Bun, Beef patties, Cheese, Pickles"),
        dish("bk_jalapeno_cheese_burger", "Jalapeno Cheese Burger", "Burgers", 590.0, "burger", "Beef, melted cheese and plenty of heat", "Bun, Beef patty, Jalapeno, Cheese"),
        dish("bk_anda_shami_burger", "Anda Shami Burger", "Burgers", 260.0, "burger", "Street-style shami kebab with a fried egg", "Bun, Shami kebab, Egg, Chutney"),
        dish("bk_grilled_chicken_burger", "Grilled Chicken Burger", "Burgers", 470.0, "burger", "Marinated chicken breast, off the grill", "Bun, Chicken breast, Lettuce, Garlic mayo"),
        // Pizza
        dish("bk_chicken_tikka_pizza", "Chicken Tikka Pizza", "Pizza", 980.0, "pizza", "Tikka chicken, onion and green chilli", "Pizza dough, Chicken tikka, Onion, Mozzarella"),
        dish("bk_chicken_fajita_pizza", "Chicken Fajita Pizza", "Pizza", 980.0, "pizza", "Fajita chicken with peppers and olives", "Pizza dough, Chicken, Capsicum, Olives, Mozzarella"),
        dish("bk_beef_pepperoni_pizza", "Beef Pepperoni Pizza", "Pizza", 1150.0, "pizza", "Beef pepperoni, edge to edge", "Pizza dough, Beef pepperoni, Mozzarella"),
        dish("bk_margherita_pizza", "Margherita Pizza", "Pizza", 820.0, "pizza", "Tomato, mozzarella and basil", "Pizza dough, Tomato, Mozzarella, Basil"),
        dish("bk_baithak_special_pizza", "Baithak Special Pizza", "Pizza", 1290.0, "pizza", "Tikka, kebab, olives and extra cheese", "Pizza dough, Chicken, Seekh kebab, Olives, Cheese"),
        // BBQ and Karahi
        dish("bk_chicken_karahi_half", "Chicken Karahi (Half)", "BBQ and Karahi", 1250.0, "karahi", "Cooked to order with tomato and ginger", "Chicken, Tomato, Ginger, Green chilli"),
        dish("bk_white_karahi_half", "White Karahi (Half)", "BBQ and Karahi", 1390.0, "karahi", "Creamy, peppery and mild", "Chicken, Cream, Yogurt, White pepper"),
        dish("bk_mutton_karahi_half", "Mutton Karahi (Half)", "BBQ and Karahi", 2290.0, "karahi", "Tender mutton in a thick tomato masala", "Mutton, Tomato, Ginger, Spices"),
        dish("bk_chicken_tikka_piece", "Chicken Tikka Piece", "BBQ and Karahi", 420.0, "tikka", "Charcoal-grilled leg piece", "Chicken leg, Yogurt, Red chilli, Lemon"),
        dish("bk_seekh_kebab_4_pcs", "Seekh Kebab (4 pcs)", "BBQ and Karahi", 620.0, "kebab", "Minced beef skewers off the coals", "Beef mince, Onion, Coriander, Spices"),
        dish("bk_malai_boti_8_pcs", "Malai Boti (8 pcs)", "BBQ and Karahi", 690.0, "kebab", "Chicken in cream and green cardamom", "Chicken, Cream, Cardamom, Lemon"),
        dish("bk_garlic_naan", "Garlic Naan", "BBQ and Karahi", 110.0, "naan", "Tandoor naan brushed with garlic butter", "Flour, Garlic, Butter, Coriander"),
        dish("bk_roghni_naan", "Roghni Naan", "BBQ and Karahi", 100.0, "naan", "Soft sesame naan", "Flour, Milk, Sesame"),
        // Rolls and Wraps
        dish("bk_chicken_paratha_roll", "Chicken Paratha Roll", "Rolls and Wraps", 320.0, "roll", "Tikka chicken and chutney in a crisp paratha", "Paratha, Chicken, Onion, Mint chutney"),
        dish("bk_beef_kebab_roll", "Beef Kebab Roll", "Rolls and Wraps", 360.0, "roll", "Seekh kebab with onion and imli", "Paratha, Beef kebab, Onion, Tamarind"),
        dish("bk_zinger_wrap", "Zinger Wrap", "Rolls and Wraps", 390.0, "roll", "Crispy chicken with garlic mayo", "Tortilla, Fried chicken, Lettuce, Garlic mayo"),
        dish("bk_malai_boti_roll", "Malai Boti Roll", "Rolls and Wraps", 380.0, "roll", "Creamy boti with mint mayo", "Paratha, Chicken, Cream, Mint mayo"),
        // Snacks
        dish("m5", "Special Samosa Chaat", "Snacks", 180.0, "samosa", "Crushed samosa, yogurt and tamarind", "Potato samosa, Yogurt, Tamarind, Chickpeas"),
        dish("bk_aloo_samosa_2_pcs", "Aloo Samosa (2 pcs)", "Snacks", 90.0, "samosa", "Hot, crisp and full of spiced potato", "Flour, Potato, Cumin, Coriander"),
        dish("bk_mix_pakora", "Mix Pakora", "Snacks", 200.0, "pakora", "Onion, potato and chilli fritters", "Gram flour, Onion, Potato, Green chilli"),
        dish("bk_masala_fries", "Masala Fries", "Snacks", 220.0, "fries", "Tossed in chaat masala", "Potato, Chaat masala, Salt"),
        dish("bk_loaded_fries", "Loaded Fries", "Snacks", 420.0, "loaded_fries", "Cheese sauce, chicken and jalapeno", "Potato, Cheese, Chicken, Jalapeno"),
        dish("bk_hot_wings_6_pcs", "Hot Wings (6 pcs)", "Snacks", 460.0, "wings", "Fried crisp, tossed in hot sauce", "Chicken wings, Hot sauce, Butter"),
        dish("bk_chicken_nuggets_8_pcs", "Chicken Nuggets (8 pcs)", "Snacks", 390.0, "nuggets", "Golden, with garlic dip", "Chicken, Breadcrumbs, Garlic dip"),
        // Special Items
        dish("m8", "Baithak Special Dum Biryani", "Special Items", 550.0, "biryani", "Fragrant basmati layered with chicken", "Basmati rice, Chicken, Saffron, Yogurt, Spices"),
        dish("bk_beef_pulao", "Beef Pulao", "Special Items", 620.0, "biryani", "Rice cooked in slow-simmered yakhni", "Basmati rice, Beef, Yakhni, Cumin"),
        dish("bk_beef_nihari", "Beef Nihari", "Special Items", 690.0, "nihari", "Slow-cooked overnight, served with naan", "Beef shank, Ginger, Lemon, Spices"),
        dish("bk_daal_makhani", "Daal Makhani", "Special Items", 390.0, "daal", "Black lentils simmered with butter", "Black lentils, Butter, Cream, Garlic"),
        dish("bk_daal_chawal", "Daal Chawal", "Special Items", 320.0, "daal", "Yellow daal with tarka over rice", "Lentils, Basmati rice, Garlic, Cumin"),
        // Desserts
        dish("m6", "Molten Chocolate Lava Cake", "Desserts", 350.0, "lava_cake", "Warm cake with a flowing dark centre", "Cocoa, Dark chocolate, Butter, Flour"),
        dish("bk_fudge_brownie_with_ice_cream", "Fudge Brownie with Ice Cream", "Desserts", 390.0, "brownie", "Gooey brownie under vanilla ice cream", "Chocolate, Butter, Egg, Vanilla ice cream"),
        dish("bk_gulab_jamun_3_pcs", "Gulab Jamun (3 pcs)", "Desserts", 180.0, "gulab_jamun", "Warm, soaked in cardamom syrup", "Khoya, Sugar, Cardamom, Rose water"),
        dish("bk_shahi_kheer", "Shahi Kheer", "Desserts", 220.0, "kheer", "Slow-cooked rice pudding in a clay bowl", "Rice, Milk, Almond, Pistachio"),
        dish("bk_three_scoop_ice_cream", "Three-Scoop Ice Cream", "Desserts", 290.0, "ice_cream", "Chocolate, strawberry and vanilla", "Milk, Cream, Cocoa, Strawberry"),
        dish("bk_gajar_halwa", "Gajar Halwa", "Desserts", 260.0, "kheer", "Carrots cooked in milk and ghee", "Carrot, Milk, Desi ghee, Almond"),
        // Cold Drinks
        dish("m7", "Chilled Mint Margarita", "Cold Drinks", 220.0, "cold_drink", "Mint, lemon and soda over crushed ice", "Mint, Lemon, Black salt, Soda, Ice"),
        dish("bk_fresh_lime_soda", "Fresh Lime Soda", "Cold Drinks", 170.0, "cold_drink", "Sweet, salty or both", "Lime, Soda, Sugar, Salt"),
        dish("bk_fresh_orange_juice", "Fresh Orange Juice", "Cold Drinks", 290.0, "orange_juice", "Pressed when you order", "Orange"),
        dish("bk_mango_shake", "Mango Shake", "Cold Drinks", 320.0, "orange_juice", "Thick and made with real mango", "Mango, Milk, Sugar"),
        dish("bk_strawberry_shake", "Strawberry Shake", "Cold Drinks", 340.0, "shake", "Strawberries blended with ice cream", "Strawberry, Milk, Ice cream"),
        dish("bk_oreo_shake", "Oreo Shake", "Cold Drinks", 380.0, "cold_coffee", "Cookies and cream, extra thick", "Oreo, Milk, Ice cream"),
        dish("bk_iced_coffee", "Iced Coffee", "Cold Drinks", 390.0, "cold_coffee", "Cold espresso, milk and cream", "Espresso, Milk, Cream, Ice"),
        dish("bk_sweet_lassi", "Sweet Lassi", "Cold Drinks", 200.0, "lassi", "Yogurt lassi with a malai top", "Yogurt, Milk, Sugar, Malai"),
        dish("bk_mineral_water", "Mineral Water", "Cold Drinks", 80.0, "water", "Chilled 500 ml bottle", "Water"),
    )

    val categories: List<String> = items.map { it.category }.distinct()

    private val ids: Set<String> = items.mapTo(HashSet()) { it.id }

    fun isBundled(id: String): Boolean = id in ids

    /** Combines the standard menu with the owner's saved changes. */
    fun merge(remote: List<MenuItem>): List<MenuItem> {
        val remoteIds = remote.mapTo(HashSet()) { it.id }
        val live = remote.filter { !it.isDeleted && it.name.isNotBlank() }
        val liveNames = live.mapTo(HashSet()) { it.name.trim().lowercase() }
        return items.filter { it.id !in remoteIds && it.name.lowercase() !in liveNames } + live
    }

    fun search(source: List<MenuItem>, category: String, query: String): List<MenuItem> {
        val q = query.trim().lowercase()
        return source.filter {
            (category == ALL || it.category.equals(category, ignoreCase = true)) &&
                (q.isEmpty() || listOf(it.name, it.description, it.ingredients, it.category).any { f -> f.lowercase().contains(q) })
        }
    }

    private fun dish(id: String, name: String, category: String, price: Double, image: String, description: String, ingredients: String) =
        MenuItem(
            id = id,
            name = name,
            category = category,
            price = price,
            description = description,
            ingredients = ingredients,
            imageResName = "ic_food_$image",
            is3dAvailable = false
        )
}
