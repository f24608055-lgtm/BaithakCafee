package com.baithakcafe.app.data.remote

import com.baithakcafe.app.data.models.AttendanceRecord
import com.baithakcafe.app.data.models.Expense
import com.baithakcafe.app.data.models.FinancialSummary
import com.baithakcafe.app.data.models.InventoryItem
import com.baithakcafe.app.data.models.InventoryTransaction
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.NotificationItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.RecipeIngredient
import com.baithakcafe.app.data.models.SalaryRecord
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.models.Vendor
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("unused")
object DashboardRepository {

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    fun seedDefaultDataIfEmpty(onComplete: () -> Unit = {}) {
        db.collection("menu_items").get().addOnSuccessListener { snapshot ->
            if (snapshot.isEmpty) {
                val sampleMenu = listOf(
                    MenuItem(
                        id = "m1",
                        name = "Special Kadak Doodh Patti",
                        category = "Tea and Coffee",
                        price = 140.0,
                        description = "Traditional slow-brewed cardamom tea",
                        ingredients = "Black tea leaves, Whole milk, Green cardamom, Sugar",
                        imageResName = "ic_food_chai",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m2",
                        name = "Desi Halwa Puri Chana",
                        category = "Breakfast",
                        price = 320.0,
                        description = "Crispy puri served with suji halwa and spiced chickpea curry",
                        ingredients = "Semolina, Wheat flour, Chickpeas, Desi ghee, Spices",
                        imageResName = "ic_food_halwa_puri",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m3",
                        name = "Grilled Chicken Club Sandwich",
                        category = "Sandwiches",
                        price = 420.0,
                        description = "Triple decker sandwich with grilled chicken, egg and cheese",
                        ingredients = "Toasted bread, Chicken breast, Fried egg, Cheddar cheese, Mayo",
                        imageResName = "ic_food_club_sandwich",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m4",
                        name = "Crispy Zinger Crunch Burger",
                        category = "Burgers",
                        price = 480.0,
                        description = "Crispy fried chicken fillet topped with chili mayo and lettuce",
                        ingredients = "Sesame bun, Fried chicken thigh, Iceberg lettuce, Spicy mayo",
                        imageResName = "ic_food_burger",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m5",
                        name = "Special Samosa Chaat",
                        category = "Snacks",
                        price = 180.0,
                        description = "Crushed samosas topped with yogurt, tamarind chutney & onions",
                        ingredients = "Potato samosa, Sweet yogurt, Tamarind chutney, Chickpeas",
                        imageResName = "ic_food_samosa",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m6",
                        name = "Molten Chocolate Lava Cake",
                        category = "Desserts",
                        price = 350.0,
                        description = "Warm chocolate sponge with a rich flowing dark chocolate center",
                        ingredients = "Cocoa, Dark chocolate, Butter, Flour, Vanilla bean",
                        imageResName = "ic_food_lava_cake",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m7",
                        name = "Chilled Mint Margarita",
                        category = "Cold Drinks",
                        price = 220.0,
                        description = "Refreshing blended fresh mint leaves, lemon & sparkling soda",
                        ingredients = "Fresh mint, Lemon juice, Black salt, Sprite soda, Ice",
                        imageResName = "ic_food_cold_drink",
                        is3dAvailable = true,
                        isAvailable = true
                    ),
                    MenuItem(
                        id = "m8",
                        name = "Baithak Special Dum Biryani",
                        category = "Special Items",
                        price = 550.0,
                        description = "Authentic aromatic basmati rice cooked with marinated chicken",
                        ingredients = "Basmati rice, Chicken, Saffron, Fried onions, Yogurt, Spices",
                        imageResName = "ic_food_biryani",
                        is3dAvailable = true,
                        isAvailable = true
                    )
                )
                for (item in sampleMenu) {
                    db.collection("menu_items").document(item.id).set(item)
                }
            }

            db.collection("users").get().addOnSuccessListener { userSnap ->
                val users = userSnap.documents.mapNotNull { it.toObject(User::class.java) }
                if (users.none { it.role == "kitchen" }) {
                    val kitchenStaff = listOf(
                        User("k1", "Master Chef 1", "masterchef1@baithakcafe.internal", "kitchen", "Master Chef", System.currentTimeMillis(), "active"),
                        User("k2", "Master Chef 2", "masterchef2@baithakcafe.internal", "kitchen", "Master Chef", System.currentTimeMillis(), "active"),
                        User("k3", "Chef 1", "chef1@baithakcafe.internal", "kitchen", "Line Chef", System.currentTimeMillis(), "active"),
                        User("k4", "Chef 2", "chef2@baithakcafe.internal", "kitchen", "Line Chef", System.currentTimeMillis(), "active"),
                        User("k5", "Helper 1", "helper1@baithakcafe.internal", "kitchen", "Kitchen Helper", System.currentTimeMillis(), "active"),
                        User("k6", "Helper 2", "helper2@baithakcafe.internal", "kitchen", "Kitchen Helper", System.currentTimeMillis(), "active"),
                        User("k7", "Helper 3", "helper3@baithakcafe.internal", "kitchen", "Kitchen Helper", System.currentTimeMillis(), "active")
                    )
                    for (staff in kitchenStaff) {
                        db.collection("users").document(staff.uid).set(staff)
                    }
                }

                db.collection("inventory").get().addOnSuccessListener { invSnapshot ->
                    if (invSnapshot.isEmpty) {
                        val initial16Inventory = listOf(
                            InventoryItem("inv_tea", "Tea", "Beverages", 10.0, "kg", 0.5, false, "National Traders"),
                            InventoryItem("inv_milk", "Milk", "Dairy", 50.0, "litres", 5.0, false, "Lahore Dairy Co."),
                            InventoryItem("inv_sugar", "Sugar", "Dry Goods", 25.0, "kg", 2.0, false, "Metro Cash & Carry"),
                            InventoryItem("inv_bread", "Bread", "Bakery", 30.0, "loaves", 10.0, false, "Dawn Bakery"),
                            InventoryItem("inv_eggs", "Eggs", "Dairy & Eggs", 120.0, "pieces", 12.0, false, "Poultry Farm"),
                            InventoryItem("inv_cheese", "Cheese slices", "Dairy", 100.0, "pieces", 20.0, false, "Happy Cow Dairy"),
                            InventoryItem("inv_butter", "Butter", "Dairy", 15.0, "kg", 0.5, false, "Nurpur Dairy"),
                            InventoryItem("inv_oil", "Cooking oil", "Oils & Spices", 40.0, "litres", 2.0, false, "Dalda Foods"),
                            InventoryItem("inv_flour", "Flour", "Grains", 50.0, "kg", 2.0, false, "Punjab Mills"),
                            InventoryItem("inv_chicken", "Chicken", "Meat", 25.0, "kg", 2.0, false, "K2 Meat Shop"),
                            InventoryItem("inv_potatoes", "Potatoes", "Produce", 40.0, "kg", 3.0, false, "Sabzi Mandi"),
                            InventoryItem("inv_ketchup", "Ketchup", "Condiments", 15.0, "bottles", 1.0, false, "Shangrila Foods"),
                            InventoryItem("inv_mayo", "Mayonnaise", "Condiments", 15.0, "bottles", 1.0, false, "Youngs Foods"),
                            InventoryItem("inv_coffee", "Coffee", "Beverages", 8.0, "kg", 0.5, false, "Nescafé Import"),
                            InventoryItem("inv_cups", "Disposable cups", "Packaging", 500.0, "pieces", 20.0, false, "EcoPack Pakistan"),
                            InventoryItem("inv_pack", "Packaging materials", "Packaging", 300.0, "pieces", 20.0, false, "EcoPack Pakistan")
                        )
                        for (inv in initial16Inventory) {
                            db.collection("inventory").document(inv.id).set(inv)
                        }
                    }

                    db.collection("salaries").get().addOnSuccessListener { salSnap ->
                        if (salSnap.isEmpty) {
                            val currentMonthYear = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
                            val defaultSalaries = listOf(
                                SalaryRecord("sal_mgr", "mgr_uid", "Café Manager", "manager", "Branch Manager", currentMonthYear, 65000.0, 65000.0, 0.0, "Paid"),
                                SalaryRecord("sal_cash", "cash_uid", "Head Cashier", "cashier", "POS Cashier", currentMonthYear, 38000.0, 38000.0, 0.0, "Paid"),
                                SalaryRecord("sal_k1", "k1", "Master Chef 1", "kitchen", "Master Chef", currentMonthYear, 55000.0, 55000.0, 0.0, "Paid"),
                                SalaryRecord("sal_k2", "k2", "Master Chef 2", "kitchen", "Master Chef", currentMonthYear, 55000.0, 55000.0, 0.0, "Paid"),
                                SalaryRecord("sal_k3", "k3", "Chef 1", "kitchen", "Line Chef", currentMonthYear, 42000.0, 21000.0, 21000.0, "Partial"),
                                SalaryRecord("sal_k4", "k4", "Chef 2", "kitchen", "Line Chef", currentMonthYear, 42000.0, 42000.0, 0.0, "Paid"),
                                SalaryRecord("sal_k5", "k5", "Helper 1", "kitchen", "Kitchen Helper", currentMonthYear, 28000.0, 28000.0, 0.0, "Paid"),
                                SalaryRecord("sal_k6", "k6", "Helper 2", "kitchen", "Kitchen Helper", currentMonthYear, 28000.0, 14000.0, 14000.0, "Partial"),
                                SalaryRecord("sal_k7", "k7", "Helper 3", "kitchen", "Kitchen Helper", currentMonthYear, 28000.0, 28000.0, 0.0, "Paid")
                            )
                            for (sal in defaultSalaries) {
                                db.collection("salaries").document(sal.id).set(sal)
                            }
                        }
                        onComplete()
                    }
                }
            }
        }.addOnFailureListener {
            onComplete()
        }
    }

    fun sendNotification(notification: NotificationItem) {
        val docId = db.collection("notifications").document().id
        val finalNotif = notification.copy(id = docId)
        db.collection("notifications").document(docId).set(finalNotif)
    }

    fun observeNotifications(role: String, uid: String, onData: (List<NotificationItem>) -> Unit): ListenerRegistration {
        return db.collection("notifications")
            .whereIn("recipientRole", listOf(role, "all"))
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val notifs = snapshot.documents.mapNotNull { it.toObject(NotificationItem::class.java) }
                        .filter { it.recipientUid.isEmpty() || it.recipientUid == uid }
                        .sortedByDescending { it.timestamp }
                    onData(notifs)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun getRecipeIngredientsForMenuItem(itemId: String): List<RecipeIngredient> {
        return when (itemId) {
            "m1" -> listOf(
                RecipeIngredient("inv_tea", "Tea", 0.015, "kg"),
                RecipeIngredient("inv_milk", "Milk", 0.2, "litres"),
                RecipeIngredient("inv_sugar", "Sugar", 0.015, "kg"),
                RecipeIngredient("inv_cups", "Disposable cups", 1.0, "pieces")
            )
            "m2" -> listOf(
                RecipeIngredient("inv_flour", "Flour", 0.2, "kg"),
                RecipeIngredient("inv_oil", "Cooking oil", 0.05, "litres"),
                RecipeIngredient("inv_sugar", "Sugar", 0.05, "kg")
            )
            "m3" -> listOf(
                RecipeIngredient("inv_bread", "Bread", 0.15, "loaves"),
                RecipeIngredient("inv_eggs", "Eggs", 1.0, "pieces"),
                RecipeIngredient("inv_cheese", "Cheese slices", 1.0, "pieces"),
                RecipeIngredient("inv_butter", "Butter", 0.01, "kg"),
                RecipeIngredient("inv_mayo", "Mayonnaise", 0.01, "bottles"),
                RecipeIngredient("inv_chicken", "Chicken", 0.1, "kg"),
                RecipeIngredient("inv_pack", "Packaging materials", 1.0, "pieces")
            )
            "m4" -> listOf(
                RecipeIngredient("inv_bread", "Bread", 0.1, "loaves"),
                RecipeIngredient("inv_chicken", "Chicken", 0.15, "kg"),
                RecipeIngredient("inv_oil", "Cooking oil", 0.05, "litres"),
                RecipeIngredient("inv_mayo", "Mayonnaise", 0.01, "bottles"),
                RecipeIngredient("inv_pack", "Packaging materials", 1.0, "pieces")
            )
            "m5" -> listOf(
                RecipeIngredient("inv_potatoes", "Potatoes", 0.15, "kg"),
                RecipeIngredient("inv_flour", "Flour", 0.05, "kg"),
                RecipeIngredient("inv_oil", "Cooking oil", 0.03, "litres"),
                RecipeIngredient("inv_ketchup", "Ketchup", 0.01, "bottles")
            )
            "m6" -> listOf(
                RecipeIngredient("inv_flour", "Flour", 0.08, "kg"),
                RecipeIngredient("inv_butter", "Butter", 0.05, "kg"),
                RecipeIngredient("inv_sugar", "Sugar", 0.05, "kg"),
                RecipeIngredient("inv_pack", "Packaging materials", 1.0, "pieces")
            )
            "m7" -> listOf(
                RecipeIngredient("inv_cups", "Disposable cups", 1.0, "pieces"),
                RecipeIngredient("inv_sugar", "Sugar", 0.02, "kg")
            )
            "m8" -> listOf(
                RecipeIngredient("inv_chicken", "Chicken", 0.25, "kg"),
                RecipeIngredient("inv_oil", "Cooking oil", 0.05, "litres"),
                RecipeIngredient("inv_pack", "Packaging materials", 1.0, "pieces")
            )
            else -> emptyList()
        }
    }

    fun deductInventoryForOrder(order: Order, actorName: String = "Manager", onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val ingredientTotals = mutableMapOf<String, Pair<String, Double>>()

        for (item in order.items) {
            val recipe = getRecipeIngredientsForMenuItem(item.itemId)
            for (ing in recipe) {
                val current = ingredientTotals[ing.inventoryItemId]
                val addQty = ing.quantityRequiredPerUnit * item.quantity
                if (current != null) {
                    ingredientTotals[ing.inventoryItemId] = Pair(ing.inventoryItemName, current.second + addQty)
                } else {
                    ingredientTotals[ing.inventoryItemId] = Pair(ing.inventoryItemName, addQty)
                }
            }
        }

        if (ingredientTotals.isEmpty()) {
            onSuccess()
            return
        }

        db.runTransaction { transaction ->
            val itemsToUpdate = mutableListOf<Triple<InventoryItem, Double, Boolean>>()

            for ((invId, pair) in ingredientTotals) {
                val requiredQty = pair.second
                val docRef = db.collection("inventory").document(invId)
                val snapshot = transaction.get(docRef)

                if (!snapshot.exists()) {
                    continue
                }

                val invItem = snapshot.toObject(InventoryItem::class.java) ?: continue
                if (invItem.stockQuantity < requiredQty) {
                    throw Exception("Insufficient stock for ${invItem.itemName} (Available: ${invItem.stockQuantity} ${invItem.unit}, Required: $requiredQty ${invItem.unit})")
                }

                val newQty = invItem.stockQuantity - requiredQty
                val isLow = newQty <= invItem.reorderLevel
                itemsToUpdate.add(Triple(invItem, requiredQty, isLow))
            }

            for ((invItem, reqQty, isLow) in itemsToUpdate) {
                val docRef = db.collection("inventory").document(invItem.id)
                val newQty = invItem.stockQuantity - reqQty
                transaction.update(docRef, mapOf(
                    "stockQuantity" to newQty,
                    "isLowStock" to isLow
                ))

                if (isLow) {
                    sendNotification(NotificationItem(recipientRole = "owner", title = "Low Inventory Alert", message = "${invItem.itemName} is low on stock (${newQty} ${invItem.unit})", type = "Inventory"))
                    sendNotification(NotificationItem(recipientRole = "manager", title = "Low Inventory Alert", message = "${invItem.itemName} is low on stock (${newQty} ${invItem.unit})", type = "Inventory"))
                }

                val txId = db.collection("inventory_transactions").document().id
                val invTx = InventoryTransaction(
                    id = txId,
                    itemId = invItem.id,
                    itemName = invItem.itemName,
                    changeAmount = -reqQty,
                    newStockQuantity = newQty,
                    unit = invItem.unit,
                    type = "Deduction",
                    orderId = order.orderId,
                    actorName = actorName,
                    supplierName = invItem.supplierName,
                    timestamp = System.currentTimeMillis()
                )
                transaction.set(db.collection("inventory_transactions").document(txId), invTx)
            }
        }.addOnSuccessListener {
            logActivity("Inventory Deducted", actorName, "manager", "Deducted raw materials for Order #${order.orderId.takeLast(6)}")
            onSuccess()
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Stock deduction failed")
        }
    }

    fun restoreInventoryForOrder(order: Order, actorName: String = "Manager", onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val ingredientTotals = mutableMapOf<String, Pair<String, Double>>()

        for (item in order.items) {
            val recipe = getRecipeIngredientsForMenuItem(item.itemId)
            for (ing in recipe) {
                val current = ingredientTotals[ing.inventoryItemId]
                val addQty = ing.quantityRequiredPerUnit * item.quantity
                if (current != null) {
                    ingredientTotals[ing.inventoryItemId] = Pair(ing.inventoryItemName, current.second + addQty)
                } else {
                    ingredientTotals[ing.inventoryItemId] = Pair(ing.inventoryItemName, addQty)
                }
            }
        }

        if (ingredientTotals.isEmpty()) {
            onSuccess()
            return
        }

        db.runTransaction { transaction ->
            for ((invId, pair) in ingredientTotals) {
                val restoredQty = pair.second
                val docRef = db.collection("inventory").document(invId)
                val snapshot = transaction.get(docRef)
                if (snapshot.exists()) {
                    val invItem = snapshot.toObject(InventoryItem::class.java) ?: continue
                    val newQty = invItem.stockQuantity + restoredQty
                    val isLow = newQty <= invItem.reorderLevel
                    transaction.update(docRef, mapOf(
                        "stockQuantity" to newQty,
                        "isLowStock" to isLow
                    ))

                    val txId = db.collection("inventory_transactions").document().id
                    val invTx = InventoryTransaction(
                        id = txId,
                        itemId = invItem.id,
                        itemName = invItem.itemName,
                        changeAmount = restoredQty,
                        newStockQuantity = newQty,
                        unit = invItem.unit,
                        type = "Restoration",
                        orderId = order.orderId,
                        actorName = actorName,
                        supplierName = invItem.supplierName,
                        timestamp = System.currentTimeMillis()
                    )
                    transaction.set(db.collection("inventory_transactions").document(txId), invTx)
                }
            }
        }.addOnSuccessListener {
            logActivity("Inventory Restored", actorName, "manager", "Restored stock for cancelled Order #${order.orderId.takeLast(6)}")
            onSuccess()
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Stock restoration failed")
        }
    }

    fun restockInventoryItem(itemId: String, addedQuantity: Double, supplierName: String, actorName: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = db.collection("inventory").document(itemId)
        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            if (!snapshot.exists()) throw Exception("Item not found")
            val invItem = snapshot.toObject(InventoryItem::class.java) ?: throw Exception("Invalid item")
            val newQty = invItem.stockQuantity + addedQuantity
            val isLow = newQty <= invItem.reorderLevel

            val updates = mapOf(
                "stockQuantity" to newQty,
                "isLowStock" to isLow,
                "supplierName" to supplierName.ifEmpty { invItem.supplierName },
                "lastRestocked" to System.currentTimeMillis()
            )
            transaction.update(docRef, updates)

            val txId = db.collection("inventory_transactions").document().id
            val invTx = InventoryTransaction(
                id = txId,
                itemId = invItem.id,
                itemName = invItem.itemName,
                changeAmount = addedQuantity,
                newStockQuantity = newQty,
                unit = invItem.unit,
                type = "Restock",
                actorName = actorName,
                supplierName = supplierName.ifEmpty { invItem.supplierName },
                timestamp = System.currentTimeMillis()
            )
            transaction.set(db.collection("inventory_transactions").document(txId), invTx)
        }.addOnSuccessListener {
            logActivity("Stock Purchase / Restock", actorName, "manager", "Restocked $addedQuantity to item $itemId")
            onSuccess()
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Restock failed")
        }
    }

    fun saveInventoryItem(item: InventoryItem, actorName: String = "Manager", onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = if (item.id.isEmpty()) db.collection("inventory").document() else db.collection("inventory").document(item.id)
        val isLow = item.stockQuantity <= item.reorderLevel
        val finalItem = item.copy(id = docRef.id, isLowStock = isLow)

        docRef.set(finalItem)
            .addOnSuccessListener {
                logActivity("Inventory Item Saved", actorName, "manager", "Saved inventory item: ${finalItem.itemName} (${finalItem.stockQuantity} ${finalItem.unit})")
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Save failed") }
    }

    fun observeInventoryTransactions(onData: (List<InventoryTransaction>) -> Unit): ListenerRegistration {
        return db.collection("inventory_transactions")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val txs = snapshot.documents.mapNotNull { it.toObject(InventoryTransaction::class.java) }
                        .sortedByDescending { it.timestamp }
                    onData(txs)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun observeExpenses(onData: (List<Expense>) -> Unit): ListenerRegistration {
        return db.collection("expenses").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                val expenses = snapshot.documents.mapNotNull { it.toObject(Expense::class.java) }
                    .sortedByDescending { it.dateRecorded }
                onData(expenses)
            } else {
                onData(emptyList())
            }
        }
    }

    fun addExpense(expense: Expense, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = if (expense.id.isEmpty()) db.collection("expenses").document() else db.collection("expenses").document(expense.id)
        val finalExpense = expense.copy(id = docRef.id)
        docRef.set(finalExpense)
            .addOnSuccessListener {
                logActivity("Expense Recorded", expense.recordedBy, "owner", "Recorded ${expense.category} expense of PKR ${expense.amount}")
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Failed to add expense") }
    }

    fun observeVendors(onData: (List<Vendor>) -> Unit): ListenerRegistration {
        return db.collection("vendors").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                val vendors = snapshot.documents.mapNotNull { it.toObject(Vendor::class.java) }
                    .sortedBy { it.vendorName }
                onData(vendors)
            } else {
                onData(emptyList())
            }
        }
    }

    fun saveVendor(vendor: Vendor, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = if (vendor.id.isEmpty()) db.collection("vendors").document() else db.collection("vendors").document(vendor.id)
        val remaining = (vendor.totalPayable - vendor.amountPaid).coerceAtLeast(0.0)
        val finalVendor = vendor.copy(id = docRef.id, remainingBalance = remaining)

        docRef.set(finalVendor)
            .addOnSuccessListener {
                logActivity("Vendor Profile Saved", "Owner", "owner", "Saved vendor profile: ${finalVendor.vendorName} (Remaining: PKR $remaining)")
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Failed to save vendor") }
    }

    fun recordVendorPayment(vendorId: String, paymentAmount: Double, note: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = db.collection("vendors").document(vendorId)
        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            if (!snapshot.exists()) throw Exception("Vendor profile not found")
            val v = snapshot.toObject(Vendor::class.java) ?: throw Exception("Invalid vendor data")

            val newAmountPaid = v.amountPaid + paymentAmount
            val newRemaining = (v.totalPayable - newAmountPaid).coerceAtLeast(0.0)

            val newHistoryItem = mapOf<String, Any>(
                "amount" to paymentAmount,
                "date" to System.currentTimeMillis(),
                "note" to note.ifEmpty { "Vendor payment" }
            )

            val updatedHistory = v.paymentHistory.toMutableList().apply { add(newHistoryItem) }

            val updates = mapOf(
                "amountPaid" to newAmountPaid,
                "remainingBalance" to newRemaining,
                "paymentHistory" to updatedHistory,
                "lastPaymentDate" to System.currentTimeMillis()
            )
            transaction.update(docRef, updates)
        }.addOnSuccessListener {
            logActivity("Vendor Payment Recorded", "Owner", "owner", "Paid PKR $paymentAmount to Vendor $vendorId")
            onSuccess()
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Vendor payment failed")
        }
    }

    fun observeSalaries(monthYear: String, onData: (List<SalaryRecord>) -> Unit): ListenerRegistration {
        return db.collection("salaries")
            .whereEqualTo("monthYear", monthYear)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val salaries = snapshot.documents.mapNotNull { it.toObject(SalaryRecord::class.java) }
                        .sortedBy { it.employeeName }
                    onData(salaries)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun saveSalaryRecord(salary: SalaryRecord, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = if (salary.id.isEmpty()) db.collection("salaries").document() else db.collection("salaries").document(salary.id)
        val remaining = (salary.monthlySalary - salary.amountPaid).coerceAtLeast(0.0)
        val status = if (remaining <= 0.0) "Paid" else if (salary.amountPaid > 0.0) "Partial" else "Unpaid"
        val finalSalary = salary.copy(id = docRef.id, remainingBalance = remaining, status = status)

        docRef.set(finalSalary)
            .addOnSuccessListener {
                logActivity("Salary Record Saved", "Owner", "owner", "Saved salary for ${finalSalary.employeeName}: PKR ${finalSalary.monthlySalary} ($status)")
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Failed to save salary") }
    }

    fun recordSalaryPayment(salaryId: String, paymentAmount: Double, note: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = db.collection("salaries").document(salaryId)
        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            if (!snapshot.exists()) throw Exception("Salary record not found")
            val sal = snapshot.toObject(SalaryRecord::class.java) ?: throw Exception("Invalid salary data")

            val newPaid = sal.amountPaid + paymentAmount
            val newRemaining = (sal.monthlySalary - newPaid).coerceAtLeast(0.0)
            val newStatus = if (newRemaining <= 0.0) "Paid" else if (newPaid > 0.0) "Partial" else "Unpaid"

            val newHistoryItem = mapOf<String, Any>(
                "amount" to paymentAmount,
                "date" to System.currentTimeMillis(),
                "note" to note.ifEmpty { "Salary payment" }
            )
            val updatedHistory = sal.paymentHistory.toMutableList().apply { add(newHistoryItem) }

            val updates = mapOf(
                "amountPaid" to newPaid,
                "remainingBalance" to newRemaining,
                "status" to newStatus,
                "paymentHistory" to updatedHistory,
                "lastPaymentDate" to System.currentTimeMillis()
            )
            transaction.update(docRef, updates)
        }.addOnSuccessListener {
            logActivity("Salary Payment Recorded", "Owner", "owner", "Paid PKR $paymentAmount towards salary $salaryId")
            onSuccess()
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Salary payment failed")
        }
    }

    fun recordAttendance(userUid: String, userName: String, role: String, status: String = "Present", onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val timeNow = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val docId = "${userUid}_$todayDate"

        val record = AttendanceRecord(
            id = docId,
            userUid = userUid,
            userName = userName,
            role = role,
            date = todayDate,
            timeIn = timeNow,
            status = status
        )

        db.collection("attendance").document(docId).set(record)
            .addOnSuccessListener {
                logActivity("Attendance Marked", userName, role, "$userName ($role) marked as $status at $timeNow")
                sendNotification(NotificationItem(recipientRole = "owner", title = "Employee Attendance", message = "$userName marked attendance as $status", type = "Attendance"))
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Attendance recording failed") }
    }

    fun observeAttendanceForDate(date: String, onData: (List<AttendanceRecord>) -> Unit): ListenerRegistration {
        return db.collection("attendance").whereEqualTo("date", date)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val records = snapshot.documents.mapNotNull { it.toObject(AttendanceRecord::class.java) }
                    onData(records)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun observeAllAttendance(onData: (List<AttendanceRecord>) -> Unit): ListenerRegistration {
        return db.collection("attendance")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val records = snapshot.documents.mapNotNull { it.toObject(AttendanceRecord::class.java) }
                        .sortedByDescending { it.date }
                    onData(records)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun observeMenuItems(category: String = "All", searchQuery: String = "", onData: (List<MenuItem>) -> Unit): ListenerRegistration {
        seedDefaultDataIfEmpty()
        val collection = db.collection("menu_items")
        return collection.addSnapshotListener { snapshot, _ ->
            var items = snapshot?.documents?.mapNotNull { it.toObject(MenuItem::class.java) } ?: emptyList()

            if (items.isEmpty()) {
                items = listOf(
                    MenuItem(id = "m1", name = "Milk Tea", category = "Tea and Coffee", price = 140.0, description = "Traditional brewed tea with whole milk and cardamom", ingredients = "Tea, Milk, Cardamom", imageResName = "ic_food_chai", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m2", name = "Green Tea", category = "Tea and Coffee", price = 120.0, description = "Soothing green tea infusion", ingredients = "Green tea leaves, Water", imageResName = "ic_food_chai", model3dUrl = "", is3dAvailable = false, isAvailable = true),
                    MenuItem(id = "m3", name = "Black Coffee", category = "Tea and Coffee", price = 200.0, description = "Rich freshly brewed black coffee", ingredients = "Coffee beans, Water", imageResName = "ic_food_coffee", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m4", name = "White Coffee", category = "Tea and Coffee", price = 250.0, description = "Smooth coffee with steamed milk", ingredients = "Coffee, Milk", imageResName = "ic_food_coffee", model3dUrl = "", is3dAvailable = true, isAvailable = true),

                    MenuItem(id = "m5", name = "Simple Fries", category = "Snacks", price = 200.0, description = "Crispy golden French fries with salt", ingredients = "Potatoes, Oil, Salt", imageResName = "ic_food_samosa", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m6", name = "Loaded Fries", category = "Snacks", price = 350.0, description = "Fries topped with cheese, jalapenos and special sauce", ingredients = "Potatoes, Cheese, Jalapenos, Sauce", imageResName = "ic_food_samosa", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m7", name = "Mushroom Fries", category = "Snacks", price = 400.0, description = "Crispy fries tossed in creamy mushroom sauce", ingredients = "Potatoes, Mushrooms, Cream, Spices", imageResName = "ic_food_samosa", model3dUrl = "", is3dAvailable = true, isAvailable = true),

                    MenuItem(id = "m8", name = "Zinger Crunch Burger", category = "Burgers", price = 480.0, description = "Crispy fried chicken fillet with spicy mayo and lettuce", ingredients = "Bun, Chicken thigh, Lettuce, Mayo", imageResName = "ic_food_burger", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m9", name = "Classic Beef Burger", category = "Burgers", price = 520.0, description = "Juicy beef patty with cheese and signature sauce", ingredients = "Bun, Beef patty, Cheese, Sauce", imageResName = "ic_food_burger", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m10", name = "Jalapeno Cheese Burger", category = "Burgers", price = 550.0, description = "Spicy burger packed with melted cheese and jalapenos", ingredients = "Bun, Patty, Jalapenos, Cheese", imageResName = "ic_food_burger", model3dUrl = "", is3dAvailable = true, isAvailable = true),

                    MenuItem(id = "m11", name = "Grilled Chicken Club Sandwich", category = "Sandwiches", price = 420.0, description = "Triple decker sandwich with chicken, egg and cheese", ingredients = "Bread, Chicken, Egg, Cheese", imageResName = "ic_food_club_sandwich", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m12", name = "Toasted Panini Sandwich", category = "Sandwiches", price = 380.0, description = "Pressed panini with smoked chicken and cheese", ingredients = "Panini bread, Smoked chicken, Cheese", imageResName = "ic_food_club_sandwich", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m13", name = "Cheese Veggie Sandwich", category = "Sandwiches", price = 320.0, description = "Grilled sandwich with fresh vegetables and melted cheese", ingredients = "Bread, Vegetables, Cheese", imageResName = "ic_food_club_sandwich", model3dUrl = "", is3dAvailable = true, isAvailable = true),

                    MenuItem(id = "m14", name = "Molten Chocolate Lava Cake", category = "Desserts", price = 350.0, description = "Warm chocolate sponge with flowing dark chocolate center", ingredients = "Cocoa, Chocolate, Butter, Flour", imageResName = "ic_food_lava_cake", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m15", name = "Vanilla Ice Cream Scoop", category = "Desserts", price = 180.0, description = "Classic creamy vanilla ice cream", ingredients = "Milk, Cream, Vanilla bean", imageResName = "ic_food_lava_cake", model3dUrl = "", is3dAvailable = false, isAvailable = true),
                    MenuItem(id = "m16", name = "Fudge Brownie", category = "Desserts", price = 250.0, description = "Rich and gooey chocolate fudge brownie", ingredients = "Chocolate, Butter, Sugar, Eggs", imageResName = "ic_food_lava_cake", model3dUrl = "", is3dAvailable = true, isAvailable = true),

                    MenuItem(id = "m17", name = "Chilled Mint Margarita", category = "Cold Drinks", price = 220.0, description = "Refreshing blended fresh mint leaves, lemon & soda", ingredients = "Mint, Lemon, Salt, Soda", imageResName = "ic_food_cold_drink", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m18", name = "Fresh Lime Soda", category = "Cold Drinks", price = 180.0, description = "Refreshing sparkling soda with fresh lime juice", ingredients = "Lime, Soda, Sugar/Salt", imageResName = "ic_food_cold_drink", model3dUrl = "", is3dAvailable = false, isAvailable = true),
                    MenuItem(id = "m19", name = "Mineral Water", category = "Cold Drinks", price = 80.0, description = "Pure bottled mineral water", ingredients = "Filtered water", imageResName = "ic_food_cold_drink", model3dUrl = "", is3dAvailable = false, isAvailable = true),

                    MenuItem(id = "m20", name = "Desi Halwa Puri Chana", category = "Breakfast", price = 320.0, description = "Crispy puri served with suji halwa and spiced chickpea curry", ingredients = "Semolina, Flour, Chickpeas, Ghee", imageResName = "ic_food_halwa_puri", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m21", name = "Omelette with Paratha", category = "Breakfast", price = 220.0, description = "Flaky crispy paratha served with desi style omelette", ingredients = "Flour, Ghee, Eggs, Onion, Tomato", imageResName = "ic_food_halwa_puri", model3dUrl = "", is3dAvailable = true, isAvailable = true),
                    MenuItem(id = "m22", name = "Halwai Chai & Bun Maska", category = "Breakfast", price = 160.0, description = "Traditional sweet bun slathered with butter & strong tea", ingredients = "Bun, Butter, Tea, Milk", imageResName = "ic_food_chai", model3dUrl = "", is3dAvailable = true, isAvailable = true)
                )
            }

            if (category != "All") {
                items = items.filter { it.category.equals(category, ignoreCase = true) }
            }
            if (searchQuery.isNotEmpty()) {
                val q = searchQuery.lowercase()
                items = items.filter {
                    it.name.lowercase().contains(q) ||
                    it.description.lowercase().contains(q) ||
                    it.ingredients.lowercase().contains(q)
                }
            }
            onData(items)
        }
    }

    fun saveMenuItem(item: MenuItem, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val docRef = if (item.id.isEmpty()) db.collection("menu_items").document() else db.collection("menu_items").document(item.id)
        val finalItem = item.copy(id = docRef.id)
        docRef.set(finalItem)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Save failed") }
    }

    fun deleteMenuItem(itemId: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        db.collection("menu_items").document(itemId).delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Delete failed") }
    }

    fun observeOrders(onData: (List<Order>) -> Unit): ListenerRegistration {
        return db.collection("orders").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                val orders = snapshot.documents.mapNotNull { it.toObject(Order::class.java) }
                    .sortedByDescending { it.createdAt }
                onData(orders)
            } else {
                onData(emptyList())
            }
        }
    }

    fun placeOrder(order: Order, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
        val docRef = if (order.orderId.isEmpty()) db.collection("orders").document() else db.collection("orders").document(order.orderId)
        val finalOrder = order.copy(orderId = docRef.id)
        docRef.set(finalOrder)
            .addOnSuccessListener {
                logActivity("Order Placed", finalOrder.customerName, "customer", "Placed order #${finalOrder.orderId.takeLast(6)} for ${finalOrder.tableNumber}")
                sendNotification(NotificationItem(recipientRole = "cashier", title = "New Order Requiring Billing", message = "Order #${finalOrder.orderId.takeLast(6)} placed for ${finalOrder.tableNumber}", type = "Billing"))
                sendNotification(NotificationItem(recipientRole = "manager", title = "New Customer Order", message = "Order #${finalOrder.orderId.takeLast(6)} for ${finalOrder.tableNumber}", type = "Order"))
                sendNotification(NotificationItem(recipientRole = "owner", title = "Payment & Order Activity", message = "New order #${finalOrder.orderId.takeLast(6)} placed", type = "Finance"))
                onSuccess(docRef.id)
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Failed to place order") }
    }

    fun updateOrderStatus(orderId: String, newStatus: String, actorName: String = "Staff", role: String = "staff", onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val dbRef = db.collection("orders").document(orderId)
        dbRef.get().addOnSuccessListener { doc ->
            val order = doc.toObject(Order::class.java)
            if (order == null) {
                onFailure("Order not found")
                return@addOnSuccessListener
            }

            val currentTimestamps = order.statusTimestamps
            val updatedTimestamps = currentTimestamps.toMutableMap().apply {
                this[newStatus] = System.currentTimeMillis()
            }

            if (newStatus.equals("Confirmed", ignoreCase = true) && !order.orderStatus.equals("Confirmed", ignoreCase = true)) {
                deductInventoryForOrder(order, actorName, onSuccess = {
                    performOrderStatusUpdate(dbRef, newStatus, updatedTimestamps, orderId, actorName, role, onSuccess, onFailure)
                }, onFailure = { errorMsg ->
                    onFailure("Inventory deduction failed: $errorMsg")
                })
            } else if (newStatus.equals("Cancelled", ignoreCase = true) && (order.orderStatus.equals("Confirmed", ignoreCase = true) || order.orderStatus.equals("Preparing", ignoreCase = true))) {
                restoreInventoryForOrder(order, actorName, onSuccess = {
                    performOrderStatusUpdate(dbRef, newStatus, updatedTimestamps, orderId, actorName, role, onSuccess, onFailure)
                }, onFailure = { errorMsg ->
                    onFailure("Inventory restoration failed: $errorMsg")
                })
            } else {
                performOrderStatusUpdate(dbRef, newStatus, updatedTimestamps, orderId, actorName, role, onSuccess, onFailure)
            }
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Order not found")
        }
    }

    private fun performOrderStatusUpdate(
        dbRef: DocumentReference,
        newStatus: String,
        updatedTimestamps: Map<String, Long>,
        orderId: String,
        actorName: String,
        role: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val updates = mapOf(
            "orderStatus" to newStatus,
            "statusTimestamps" to updatedTimestamps
        )

        dbRef.update(updates)
            .addOnSuccessListener {
                logActivity("Status Update ($newStatus)", actorName, role, "Order #${orderId.takeLast(6)} transitioned to $newStatus")
                sendNotification(NotificationItem(recipientRole = "customer", title = "Order Status: $newStatus", message = "Your order #${orderId.takeLast(6)} is now $newStatus", type = "Order"))
                if (newStatus.equals("Confirmed", ignoreCase = true)) {
                    sendNotification(NotificationItem(recipientRole = "kitchen", title = "New Confirmed Order", message = "Order #${orderId.takeLast(6)} ready in kitchen queue", type = "Kitchen"))
                }
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Status update failed") }
    }

    fun assignOrderToStaff(orderId: String, staffName: String, managerName: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        db.collection("orders").document(orderId).update("preparedBy", staffName)
            .addOnSuccessListener {
                logActivity("Staff Assigned", managerName, "manager", "Assigned Order #${orderId.takeLast(6)} to kitchen staff: $staffName")
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Assignment failed") }
    }

    fun updatePaymentStatus(orderId: String, paymentStatus: String, paymentRef: String = "", cashierName: String = "Cashier", onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val updates = mutableMapOf<String, Any>(
            "paymentStatus" to paymentStatus
        )
        if (paymentRef.isNotEmpty()) {
            updates["paymentScreenshotRef"] = paymentRef
        }

        db.collection("orders").document(orderId).update(updates)
            .addOnSuccessListener {
                logActivity("Payment Verification", cashierName, "cashier", "Payment status updated to $paymentStatus (Ref: $paymentRef) for Order #${orderId.takeLast(6)}")
                sendNotification(NotificationItem(recipientRole = "customer", title = "Payment Status Updated", message = "Your payment for Order #${orderId.takeLast(6)} is now $paymentStatus", type = "Payment"))
                sendNotification(NotificationItem(recipientRole = "owner", title = "Payment Activity", message = "Payment verified as $paymentStatus for Order #${orderId.takeLast(6)}", type = "Finance"))
                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Payment update failed") }
    }

    fun logActivity(action: String, actorName: String, role: String, details: String) {
        val logId = db.collection("activity_logs").document().id
        val logMap = mapOf(
            "id" to logId,
            "action" to action,
            "actorName" to actorName,
            "role" to role,
            "details" to details,
            "timestamp" to System.currentTimeMillis()
        )
        db.collection("activity_logs").document(logId).set(logMap)
    }

    fun observeActivityLogs(onData: (List<Map<String, Any>>) -> Unit): ListenerRegistration {
        return db.collection("activity_logs")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val logs = snapshot.documents.mapNotNull { it.data }
                        .sortedByDescending { (it["timestamp"] as? Long) ?: 0L }
                    onData(logs)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun observeInventory(onData: (List<InventoryItem>) -> Unit): ListenerRegistration {
        return db.collection("inventory").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                val items = snapshot.documents.mapNotNull { it.toObject(InventoryItem::class.java) }
                    .sortedBy { it.itemName }
                onData(items)
            } else {
                onData(emptyList())
            }
        }
    }

    fun getOwnerFinancials(onData: (FinancialSummary) -> Unit) {
        db.collection("financials").document("summary").get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val summary = doc.toObject(FinancialSummary::class.java) ?: FinancialSummary()
                    onData(summary)
                } else {
                    onData(FinancialSummary())
                }
            }
            .addOnFailureListener {
                onData(FinancialSummary())
            }
    }
}
