package com.baithakcafe.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import androidx.collection.LruCache
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.MenuItem
import java.util.concurrent.Executors

/** Dish photos, decoded off the main thread and kept in memory so the menu scrolls smoothly. */
object FoodPhotos {

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<Int, Bitmap>(24 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount / 1024
    }

    fun show(view: ImageView, item: MenuItem) {
        val photo = photoFor(item)
        view.tag = photo
        val ready = photo?.let { cache.get(it) }
        if (photo == null || ready != null) {
            if (ready != null) view.setImageBitmap(ready)
            else view.setImageResource(CafeUiHelper.getFoodDrawableId(item.imageResName))
            return
        }
        view.setImageDrawable(null)
        val app = view.context.applicationContext
        worker.execute {
            val bitmap = decode(app, photo)
            // The row may have been recycled for another dish meanwhile.
            main.post { if (view.tag == photo) view.setImageBitmap(bitmap) }
        }
    }

    /** Gets the first dishes ready while the splash is still playing. */
    fun preload(context: Context, items: List<MenuItem>) {
        val app = context.applicationContext
        items.mapNotNull(::photoFor).distinct().forEach { photo -> worker.execute { decode(app, photo) } }
    }

    private fun decode(context: Context, photo: Int): Bitmap = cache.get(photo) ?: BitmapFactory.decodeResource(
        context.resources, photo, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
    ).also { cache.put(photo, it) }

    private fun photoFor(item: MenuItem): Int? = photos[dishPhotos[item.id] ?: item.imageResName.removePrefix("ic_food_")]

    /** Dishes that look different from the usual photo for their type. */
    private val dishPhotos = mapOf(
        "bk_zafrani_chai" to "zafrani_chai",
        "bk_karak_chai" to "karak_chai",
        "bk_tandoori_chai" to "tandoori_chai",
        "bk_kashmiri_pink_chai" to "kashmiri_chai",
        "bk_cafe_latte" to "latte",
        "bk_classic_beef_burger" to "burger_classic",
        "bk_anda_shami_burger" to "burger_classic",
        "bk_grilled_chicken_burger" to "burger_classic",
        "bk_margherita_pizza" to "pizza_cheese",
        "bk_beef_pepperoni_pizza" to "pizza_cheese",
        "bk_white_karahi_half" to "white_karahi",
        "bk_malai_boti_8_pcs" to "malai_boti",
        "bk_beef_pulao" to "pulao",
        "bk_gajar_halwa" to "gajar_halwa",
        "bk_mango_shake" to "mango_shake",
        "bk_oreo_shake" to "oreo_shake",
    )

    private val photos = mapOf(
        "zafrani_chai" to R.drawable.photo_zafrani_chai,
        "karak_chai" to R.drawable.photo_karak_chai,
        "tandoori_chai" to R.drawable.photo_tandoori_chai,
        "kashmiri_chai" to R.drawable.photo_kashmiri_chai,
        "biryani" to R.drawable.photo_biryani,
        "brownie" to R.drawable.photo_brownie,
        "burger" to R.drawable.photo_burger,
        "burger_classic" to R.drawable.photo_burger_classic,
        "chai" to R.drawable.photo_chai,
        "club_sandwich" to R.drawable.photo_club_sandwich,
        "coffee" to R.drawable.photo_coffee,
        "cold_coffee" to R.drawable.photo_cold_coffee,
        "cold_drink" to R.drawable.photo_cold_drink,
        "daal" to R.drawable.photo_daal,
        "fries" to R.drawable.photo_fries,
        "gajar_halwa" to R.drawable.photo_gajar_halwa,
        "green_tea" to R.drawable.photo_green_tea,
        "gulab_jamun" to R.drawable.photo_gulab_jamun,
        "halwa_puri" to R.drawable.photo_halwa_puri,
        "ice_cream" to R.drawable.photo_ice_cream,
        "karahi" to R.drawable.photo_karahi,
        "kebab" to R.drawable.photo_kebab,
        "kheer" to R.drawable.photo_kheer,
        "lassi" to R.drawable.photo_lassi,
        "latte" to R.drawable.photo_latte,
        "lava_cake" to R.drawable.photo_lava_cake,
        "loaded_fries" to R.drawable.photo_loaded_fries,
        "malai_boti" to R.drawable.photo_malai_boti,
        "mango_shake" to R.drawable.photo_mango_shake,
        "naan" to R.drawable.photo_naan,
        "nihari" to R.drawable.photo_nihari,
        "nuggets" to R.drawable.photo_nuggets,
        "omelette" to R.drawable.photo_omelette,
        "orange_juice" to R.drawable.photo_orange_juice,
        "oreo_shake" to R.drawable.photo_oreo_shake,
        "pakora" to R.drawable.photo_pakora,
        "pancakes" to R.drawable.photo_pancakes,
        "panini" to R.drawable.photo_panini,
        "paratha" to R.drawable.photo_paratha,
        "pizza" to R.drawable.photo_pizza,
        "pizza_cheese" to R.drawable.photo_pizza_cheese,
        "pulao" to R.drawable.photo_pulao,
        "roll" to R.drawable.photo_roll,
        "samosa" to R.drawable.photo_samosa,
        "shake" to R.drawable.photo_shake,
        "tikka" to R.drawable.photo_tikka,
        "toast" to R.drawable.photo_toast,
        "water" to R.drawable.photo_water,
        "white_karahi" to R.drawable.photo_white_karahi,
        "wings" to R.drawable.photo_wings,
    )

    /** The licences of these photos require naming the photographer; the rest come from Unsplash. */
    val credits = listOf(
        "Zafrani chai: uteart, CC BY 2.0\nhttps://www.flickr.com/photos/47346831@N00/3206781456",
        "Karak chai: thevelvetbird, CC BY 2.0\nhttps://www.flickr.com/photos/48887460@N08/5040698116",
        "Tandoori chai: Dadhichbittu007, CC BY-SA 4.0\nhttps://commons.wikimedia.org/wiki/File:Chai_In_Sakora.jpg",
        "Kashmiri chai: Miansari66, CC0\nhttps://commons.wikimedia.org/wiki/File:Kashmiri_Chai.JPG",
        "Mango shake: joo0ey, CC BY 2.0\nhttps://www.flickr.com/photos/37238219@N00/4142353694",
        "Gulab jamun: Sapra5379, CC BY-SA 4.0\nhttps://commons.wikimedia.org/wiki/File:Gulab-jamun-wallpaper-1.jpg",
        "Halwa puri: Vidyascooking, CC BY-SA 4.0\nhttps://commons.wikimedia.org/wiki/File:Fluffy_Poori_(cropped).JPG",
        "Paratha: User Paulscf on en.wikipedia, CC BY-SA 3.0\nhttps://commons.wikimedia.org/wiki/File:Afghan_bread.jpg",
        "Naan: snowpea&bokchoi, CC BY 2.0\nhttps://commons.wikimedia.org/wiki/File:Annapurna_Naan.jpg",
        "Pakora: Sumit Surai, CC BY-SA 3.0\nhttps://commons.wikimedia.org/wiki/File:Food-Chicken-Pakoda.jpg",
        "Kheer: stu spivack, CC BY-SA 2.0\nhttps://commons.wikimedia.org/wiki/File:Kheer.jpg",
        "Lassi: Swami Stream, CC BY 2.0\nhttps://commons.wikimedia.org/wiki/File:Fatfreelassi.jpg",
        "Lava cake: FotoosVanRobin from Netherlands, CC BY-SA 2.0\nhttps://commons.wikimedia.org/wiki/File:Chocolate_Fondant.jpg",
        "Gajar halwa: AmanAgrahari01, CC BY-SA 4.0\nhttps://commons.wikimedia.org/wiki/File:Cuisine_(268)_44.jpg",
        "All other photos: Unsplash\nhttps://unsplash.com/license",
    ).joinToString("\n\n") + "\n\nPhotos were cropped and resized."
}
